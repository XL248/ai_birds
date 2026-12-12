package com.eco.bird.media;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

@Service
public class MediaStorageService {
    private static final int FULL_MAX_SIZE = 1600;
    private static final int THUMBNAIL_MAX_SIZE = 480;

    private final Path uploadRoot;

    public MediaStorageService(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.uploadRoot = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public String store(String category, MultipartFile file) {
        return storeGalleryImage(category, file).imageUrl();
    }

    public StoredImage storeGalleryImage(String category, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择图片");
        }
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("图片不能超过 10 MB");
        }
        if (!Set.of("image/jpeg", "image/png")
                .contains(file.getContentType())) {
            throw new IllegalArgumentException("仅支持 JPEG 或 PNG 图片");
        }
        String safeCategory = category.replaceAll("[^a-z0-9-]", "");
        if (safeCategory.isBlank()) {
            throw new IllegalArgumentException("图片分类不正确");
        }
        try (InputStream input = file.getInputStream()) {
            BufferedImage source = ImageIO.read(input);
            if (source == null) {
                throw new IllegalArgumentException("无法解析图片");
            }
            Path directory = uploadRoot.resolve(safeCategory).normalize();
            if (!directory.startsWith(uploadRoot)) {
                throw new IllegalArgumentException("图片分类不正确");
            }
            Files.createDirectories(directory);
            String token = UUID.randomUUID().toString();
            String filename = token + ".jpg";
            String thumbnailFilename = token + "_thumb.jpg";
            Path target = directory.resolve(filename);
            Path thumbnailTarget = directory.resolve(thumbnailFilename);
            BufferedImage full = resize(source, FULL_MAX_SIZE);
            BufferedImage thumbnail = resize(source, THUMBNAIL_MAX_SIZE);
            writeJpeg(full, target);
            writeJpeg(thumbnail, thumbnailTarget);
            return new StoredImage(
                    "/uploads/" + safeCategory + "/" + filename,
                    "/uploads/" + safeCategory + "/" + thumbnailFilename,
                    full.getWidth(),
                    full.getHeight(),
                    Files.size(target));
        } catch (IOException exception) {
            throw new IllegalArgumentException("图片保存失败");
        }
    }

    /**
     * 评论配图：保留原始格式与帧（GIF / 动态 WebP / APNG 都不许重新编码，否则动图就没了）。
     * 只做「是不是真图片 + 体积/尺寸」校验，落盘用原字节。
     */
    public StoredImage storeOriginal(String category, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择图片");
        }
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("图片不能超过 10 MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new IllegalArgumentException("图片读取失败");
        }
        String extension = sniffImageExtension(bytes);
        if (extension == null) {
            throw new IllegalArgumentException("仅支持 JPG / PNG / GIF / WebP 图片");
        }
        String safeCategory = category.replaceAll("[^a-z0-9-]", "");
        if (safeCategory.isBlank()) {
            throw new IllegalArgumentException("图片分类不正确");
        }
        Path directory = uploadRoot.resolve(safeCategory).normalize();
        if (!directory.startsWith(uploadRoot)) {
            throw new IllegalArgumentException("图片分类不正确");
        }
        try {
            Files.createDirectories(directory);
            String filename = UUID.randomUUID() + "." + extension;
            Path target = directory.resolve(filename);
            Files.write(target, bytes);
            int[] size = readImageSize(bytes);
            String url = "/uploads/" + safeCategory + "/" + filename;
            return new StoredImage(url, url, size[0], size[1], bytes.length);
        } catch (IOException exception) {
            throw new IllegalArgumentException("图片保存失败");
        }
    }

    /** 用文件头判断真实格式，避免只信 Content-Type。 */
    private String sniffImageExtension(byte[] bytes) {
        if (bytes.length < 12) {
            return null;
        }
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
            return "jpg";
        }
        if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return "png";
        }
        if (bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F') {
            return "gif";
        }
        if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "webp";
        }
        return null;
    }

    /** WebP 交给前端自己撑开，尺寸拿不到就返回 0。 */
    private int[] readImageSize(byte[] bytes) {
        try (InputStream input = new java.io.ByteArrayInputStream(bytes)) {
            BufferedImage image = ImageIO.read(input);
            if (image != null) {
                return new int[]{image.getWidth(), image.getHeight()};
            }
        } catch (IOException ignored) {
            // 尺寸不是硬需求
        }
        return new int[]{0, 0};
    }

    public String thumbnailUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return "";
        }
        int query = imageUrl.indexOf('?');
        String path = query >= 0 ? imageUrl.substring(0, query) : imageUrl;
        if (!path.endsWith(".jpg")) {
            return imageUrl;
        }
        String thumbnailUrl = path.substring(0, path.length() - 4) + "_thumb.jpg";
        if (!thumbnailUrl.startsWith("/uploads/")) {
            return imageUrl;
        }
        Path target = uploadRoot.resolve(
                thumbnailUrl.substring("/uploads/".length())).normalize();
        return target.startsWith(uploadRoot) && Files.exists(target)
                ? thumbnailUrl
                : imageUrl;
    }

    public void deleteByUrl(String imageUrl) {
        if (imageUrl == null || !imageUrl.startsWith("/uploads/")) {
            return;
        }
        String path = imageUrl.substring("/uploads/".length());
        Path target = uploadRoot.resolve(path).normalize();
        if (!target.startsWith(uploadRoot)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
            if (path.endsWith(".jpg")) {
                Path thumbnail = uploadRoot.resolve(
                        path.substring(0, path.length() - 4) + "_thumb.jpg").normalize();
                if (thumbnail.startsWith(uploadRoot)) {
                    Files.deleteIfExists(thumbnail);
                }
            }
        } catch (IOException ignored) {
            // The database record is authoritative; orphaned files can be cleaned separately.
        }
    }

    private BufferedImage resize(BufferedImage source, int maxSize) {
        int width = source.getWidth();
        int height = source.getHeight();
        double scale = Math.min(1.0, maxSize / (double) Math.max(width, height));
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));
        BufferedImage output = new BufferedImage(
                targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = output.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, targetWidth, targetHeight);
        graphics.setRenderingHint(
                java.awt.RenderingHints.KEY_INTERPOLATION,
                java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(
                java.awt.RenderingHints.KEY_RENDERING,
                java.awt.RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
        graphics.dispose();
        return output;
    }

    private void writeJpeg(BufferedImage image, Path target) throws IOException {
        if (!ImageIO.write(image, "jpg", target.toFile())) {
            throw new IOException("JPEG encoder unavailable");
        }
    }
}
