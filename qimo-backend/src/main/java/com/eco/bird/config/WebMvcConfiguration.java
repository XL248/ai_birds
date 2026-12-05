package com.eco.bird.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 后端自身的 Web 行为。
 *
 * <p>分离后后端不再提供任何页面，所以这里只保留一件小事：把根路径 {@code /}
 * 重定向到 {@code /api/health}。以前访问 {@code http://localhost:8080/} 会看到
 * 静态首页，现在那必须变成一个明确的"这里只有 API，首页在别处"的提示，否则
 * 别人打开根路径只会拿到一个没有解释的 404。
 *
 * <p>注意：这里**没有**开启静态资源映射，也不要把前端产物拷进
 * {@code src/main/resources/static}——那等于把两边又粘回去，就白分离了。
 * 如果你确实需要单机部署，请按照 README 的"方式三：Nginx 同域部署"做反向代理。
 */
@Configuration
public class WebMvcConfiguration implements WebMvcConfigurer {
    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    @Value("${app.ai.reference-image-dir:}")
    private String aiReferenceImageDir;

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // 根路径指向健康检查，让"后端是否活着"有一个一眼可看的入口
        registry.addRedirectViewController("/", "/api/health");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Path.of(uploadDir).toAbsolutePath().normalize().toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);

        // 参考图目录由 APP_AI_REFERENCE_IMAGE_DIR 指定（相对路径或绝对路径都可以）；
        // 没配置或目录不存在时跳过映射，避免换机器必须改代码里的盘符。
        if (aiReferenceImageDir != null && !aiReferenceImageDir.isBlank()) {
            Path aiDir = Path.of(aiReferenceImageDir).toAbsolutePath().normalize();
            if (Files.isDirectory(aiDir)) {
                String aiLocation = aiDir.toUri().toString();
                if (!aiLocation.endsWith("/")) {
                    aiLocation += "/";
                }
                registry.addResourceHandler("/api/ai/reference-images/**")
                        .addResourceLocations(aiLocation);
            }
        }
    }
}
