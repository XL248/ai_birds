package com.eco.bird.config;

import com.eco.bird.auth.config.AuthProperties;
import com.eco.bird.security.RbacAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(AuthProperties.class)
@RequiredArgsConstructor
public class SecurityConfig {
    private final RbacAuthenticationFilter rbacAuthenticationFilter;
    private final ObjectMapper objectMapper;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/health", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/ai/reference-images/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/ai/avatar/img").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/ai/avatar").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/api/auth/email-code",
                                "/api/auth/captcha/challenge")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/birds", "/api/birds/**",
                                "/api/social/bird-status",
                                "/api/social/comments",
                                "/api/social/diaries",
                                "/api/social/local-activity",
                                "/api/social/diary/*",
                                "/api/social/diary/*/comments",
                                "/api/social/leaderboard",
                                "/api/social/achievements")
                        .permitAll()
                        .requestMatchers("/api/admin/**").hasAuthority("admin.console.access")
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(response, 401, "请先登录"))
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(response, 403, "没有访问该功能的权限")))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .addFilterBefore(rbacAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * RbacAuthenticationFilter 是 @Component，Spring Boot 会把它同时注册成 Servlet 容器过滤器。
     * 那个实例在 Spring Security 过滤器链之前执行，设置好的 SecurityContext 随后会被
     * SecurityContextHolderFilter 用「无状态」的空上下文覆盖掉，导致所有带 Bearer Token 的
     * 请求最后都被判定成「请先登录」。
     *
     * 这里关掉容器级自动注册，只保留 SecurityFilterChain 里的那一个实例。
     */
    @Bean
    public FilterRegistrationBean<RbacAuthenticationFilter> rbacAuthenticationFilterRegistration(
            RbacAuthenticationFilter filter) {
        FilterRegistrationBean<RbacAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    private void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(
                response.getWriter(),
                Map.of("success", false, "message", message));
    }
}
