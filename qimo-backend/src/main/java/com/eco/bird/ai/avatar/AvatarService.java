package com.eco.bird.ai.avatar;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * 头像读写：把 birdAI 的 {@code /api/avatar} 逻辑搬到本仓库。
 *
 * <p>目录结构：{@code <upload-dir>/avatars/avatar.json} 存参数，{@code ai.jpg}/{@code me.jpg} 存图片。
 * 槽位没有图片时前端退回 emoji 显示，因此换机器只拷贝 json 也不会白屏。</p>
 */
@Slf4j
@Service
public class AvatarService {
    private static final Map<String, String> FILE_NAMES = Map.of("ai", "ai.jpg", "me", "me.jpg");
    private static final int AVATAR_EDGE = 512;
    private static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;

    private final ObjectMapper objectMapper;
    private final Path avatarDir;

    /**
     * @param objectMapper Jackson 实例
     * @param uploadDir    上传根目录，来自 {@code app.upload-dir}
     */
    public AvatarService(ObjectMapper objectMapper,
                         @Value("${app.upload-dir:uploads}") String uploadDir) {
        this.objectMapper = objectMapper;
        this.avatarDir = Path.of(uploadDir).toAbsolutePath().normalize().resolve("avatars");
    }

    /** 读取当前头像状态，缺失文件时用默认值补齐。 */
    public AvatarState load() {
        AvatarState base = readJson();
        AvatarSlot ai = withImageFlag(base.ai() == null ? AvatarSlot.defaultAi() : base.ai(), "ai");
        AvatarSlot me = withImageFlag(base.me() == null ? AvatarSlot.defaultMe() : base.me(), "me");
        return new AvatarState(ai, me);
    }

    /**
     * 保存头像参数。
     *
     * @param state 前端提交的状态
     * @return 归一化后的状态
     */
    public AvatarState save(AvatarState state) {
        AvatarState current = load();
        AvatarSlot ai = (state.ai() == null ? current.ai() : state.ai()).normalized();
        AvatarSlot me = (state.me() == null ? current.me() : state.me()).normalized();
        writeJson(new AvatarState(ai, me));
        return new AvatarState(withImageFlag(ai, "ai"), withImageFlag(me, "me"));
    }

    /**
     * 读取某个槽位的图片字节。
     *
     * @param side {@code ai} 或 {@code me}
     * @return 图片字节；没有图片时返回 null
     */
    public byte[] readImage(String side) {
        Path file = fileOf(side);
        if (file == null || !Files.isRegularFile(file)) {
            return null;
        }
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            log.warn("读取头像失败 {}: {}", file, e.getMessage());
            return null;
        }
    }

    /**
     * 上传并替换某个槽位的头像图片，等比裁切到 512×512。
     *
     * @param side 槽位
     * @param file 上传文件
     * @return 更新后的状态
     */
    public AvatarState upload(String side, MultipartFile file) {
        String key = side == null ? "" : side.toLowerCase(Locale.ROOT);
        Path target = fileOf(key);
        if (target == null) {
            throw new IllegalArgumentException("side 只能是 ai 或 me");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("文件为空");
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new IllegalArgumentException("图片不能超过 5MB");
        }
        try (InputStream in = file.getInputStream()) {
            BufferedImage src = ImageIO.read(in);
            if (src == null) {
                throw new IllegalArgumentException("无法识别的图片格式，请换 JPG / PNG 后重试");
            }
            Files.createDirectories(avatarDir);
            ImageIO.write(squareFit(src), "jpg", target.toFile());
        } catch (IOException e) {
            throw new IllegalStateException("保存头像失败：" + e.getMessage(), e);
        }
        AvatarState current = load();
        boolean isAi = "ai".equals(key);
        AvatarSlot slot = isAi ? current.ai() : current.me();
        // 图片已由前端按取景框裁成 512×512，位置与缩放回落到居中默认值，避免二次偏移
        AvatarSlot bumped = new AvatarSlot("image", slot.ch(), 50, 50, 100, slot.v() + 1);
        AvatarState next = isAi
                ? new AvatarState(bumped, current.me())
                : new AvatarState(current.ai(), bumped);
        return save(next);
    }

    /**
     * 头像图片访问路径（前端拼 URL 用）。
     *
     * @param side 槽位
     * @param version 版本号
     * @return 形如 {@code /api/ai/avatar/img?side=ai&v=3}
     */
    public static String imageUrl(String side, int version) {
        return "/api/ai/avatar/img?side=" + side + "&v=" + version;
    }

    private AvatarSlot withImageFlag(AvatarSlot slot, String side) {
        Path file = fileOf(side);
        boolean has = file != null && Files.isRegularFile(file);
        String kind = has ? "image" : "emoji";
        return new AvatarSlot(kind, slot.ch(), slot.x(), slot.y(), slot.s(), slot.v());
    }

    private Path fileOf(String side) {
        String name = FILE_NAMES.get(side == null ? "" : side.toLowerCase(Locale.ROOT));
        return name == null ? null : avatarDir.resolve(name);
    }

    private AvatarState readJson() {
        Path json = avatarDir.resolve("avatar.json");
        if (!Files.isRegularFile(json)) {
            return AvatarState.defaults();
        }
        try {
            return objectMapper.readValue(json.toFile(), AvatarState.class);
        } catch (IOException e) {
            log.warn("avatar.json 解析失败，使用默认头像: {}", e.getMessage());
            return AvatarState.defaults();
        }
    }

    private void writeJson(AvatarState state) {
        try {
            Files.createDirectories(avatarDir);
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(avatarDir.resolve("avatar.json").toFile(), state);
        } catch (IOException e) {
            throw new IllegalStateException("写入 avatar.json 失败：" + e.getMessage(), e);
        }
    }

    private BufferedImage squareFit(BufferedImage src) {
        BufferedImage out = new BufferedImage(AVATAR_EDGE, AVATAR_EDGE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            int w = src.getWidth();
            int h = src.getHeight();
            int edge = Math.min(w, h);
            int sx = (w - edge) / 2;
            int sy = (h - edge) / 2;
            g.drawImage(src, 0, 0, AVATAR_EDGE, AVATAR_EDGE, sx, sy, sx + edge, sy + edge, null);
        } finally {
            g.dispose();
        }
        return out;
    }
}
