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
