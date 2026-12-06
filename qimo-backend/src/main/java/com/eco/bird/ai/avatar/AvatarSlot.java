package com.eco.bird.ai.avatar;

/**
 * 单个头像槽位的可调参数，字段含义与 birdAI 的 avatar.json 保持一致。
 *
 * @param kind 头像类型：{@code emoji} 或 {@code image}
 * @param ch   使用 emoji 类型时显示的字符
 * @param x    水平偏移百分比（50 = 居中）
 * @param y    垂直偏移百分比（50 = 居中）
 * @param s    缩放百分比（100 = 原尺寸）
 * @param v    图片版本号，换图时自增用于刷新缓存
 */
public record AvatarSlot(String kind, String ch, int x, int y, int s, int v) {

    /** 默认 AI 侧头像：鹦鹉 emoji。 */
    public static AvatarSlot defaultAi() {
        return new AvatarSlot("emoji", "\uD83E\uDD9C", 50, 50, 100, 0);
    }

    /** 默认用户侧头像：我 字。 */
    public static AvatarSlot defaultMe() {
        return new AvatarSlot("emoji", "我", 50, 50, 100, 0);
    }

    /** 归一到合法范围，避免前端传来越界值。 */
    public AvatarSlot normalized() {
        String k = "image".equals(kind) ? "image" : "emoji";
        String c = ch == null ? "" : ch;
        return new AvatarSlot(k, c,
                Math.max(0, Math.min(100, x)),
                Math.max(0, Math.min(100, y)),
                Math.max(50, Math.min(200, s)),
                Math.max(0, v));
    }
}
