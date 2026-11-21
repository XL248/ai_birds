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
    private final Path uploadRoot;

    public MediaStorageService(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.uploadRoot = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public String store(String category, MultipartFile file) {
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
            String filename = UUID.randomUUID() + ".jpg";
            Path target = directory.resolve(filename);

            BufferedImage output = new BufferedImage(
                    source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = output.createGraphics();
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, output.getWidth(), output.getHeight());
            graphics.drawImage(source, 0, 0, null);
            graphics.dispose();
            ImageIO.write(output, "jpg", target.toFile());
            return "/uploads/" + safeCategory + "/" + filename;
        } catch (IOException exception) {
            throw new IllegalArgumentException("图片保存失败");
        }
    }
}
