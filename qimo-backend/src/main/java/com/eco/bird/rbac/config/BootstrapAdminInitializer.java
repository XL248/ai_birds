package com.eco.bird.rbac.config;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.eco.bird.entity.User;
import com.eco.bird.mapper.UserMapper;
import com.eco.bird.rbac.application.RbacService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class BootstrapAdminInitializer implements ApplicationRunner {
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final RbacService rbacService;

    @Value("${app.bootstrap-admin.enabled:true}")
    private boolean enabled;

    @Value("${app.bootstrap-admin.username:admin}")
    private String username;

    @Value("${app.bootstrap-admin.password:Admin123456}")
    private String password;

    @Value("${app.bootstrap-admin.nickname:系统管理员}")
    private String nickname;

    @Value("${app.bootstrap-admin.email:}")
    private String email;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (enabled && username != null && !username.isBlank()) {
                User existing = userMapper.selectOne(
                        new QueryWrapper<User>().eq("username", username));
                if (existing == null) {
                    User admin = new User();
                    admin.setUsername(username);
                    admin.setPassword(passwordEncoder.encode(password));
                    admin.setEmail(email == null || email.isBlank() ? null : email.trim());
                    admin.setStatus("ACTIVE");
                    admin.setNickname(nickname);
                    userMapper.insert(admin);
                    log.info("Bootstrap administrator '{}' created", username);
                }
            }
            rbacService.ensureRootRoleAssigned();
        } catch (Exception exception) {
            log.warn("Bootstrap administrator initialization skipped: {}",
                    exception.getMessage());
        }
    }
}
