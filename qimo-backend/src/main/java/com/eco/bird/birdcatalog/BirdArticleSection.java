package com.eco.bird.birdcatalog;

/**
 * 物种图鉴介绍文章的单节内容。
 * <p>九节固定顺序：intro / taxo / morph / habitat / behavior / breeding / protection / trivia / confusion。</p>
 */
public record BirdArticleSection(
        String section,
        String title,
        String content,
        int sortOrder) {
}
