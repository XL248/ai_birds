package com.eco.bird.ai.avatar;

/**
 * 前端与后端交换的完整头像状态：AI 侧 + 用户侧。
 *
 * @param ai AI（恋恋）头像槽位
 * @param me 用户自己的头像槽位
 */
public record AvatarState(AvatarSlot ai, AvatarSlot me) {

    /** 默认状态，与 birdAI 的 _AV_DEFAULT 一致。 */
    public static AvatarState defaults() {
        return new AvatarState(AvatarSlot.defaultAi(), AvatarSlot.defaultMe());
    }
}
