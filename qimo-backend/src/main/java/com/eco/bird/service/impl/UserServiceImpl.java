package com.eco.bird.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eco.bird.dto.UserProfileDTO;
import com.eco.bird.entity.User;
import com.eco.bird.mapper.UserMapper;
import com.eco.bird.rbac.application.RbacService;
import com.eco.bird.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final PasswordEncoder passwordEncoder;
    private final RbacService rbacService;

    @Override
    @Transactional
    public boolean register(String username, String email, String password) {
        if (findByUsername(username) != null || findByEmail(email) != null) {
            return false;
        }
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setStatus("ACTIVE");
        user.setNickname(username);
        user.setPassword(passwordEncoder.encode(password));
        if (baseMapper.insert(user) <= 0) {
            return false;
        }
        rbacService.assignDefaultRole(user.getId());
        return true;
    }

    @Override
    public User findByUsername(String username) {
        return baseMapper.selectOne(new QueryWrapper<User>().eq("username", username));
    }

    @Override
    public User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return baseMapper.selectOne(new QueryWrapper<User>().eq("email", email));
    }

    @Override
    public void markLogin(Integer userId) {
        User user = baseMapper.selectById(userId);
        if (user == null) {
            return;
        }
        user.setLastLoginTime(LocalDateTime.now());
        baseMapper.updateById(user);
    }

    @Override
    public UserProfileDTO getProfile(Integer userId) {
        User user = baseMapper.selectById(userId);
        if (user == null) return null;
        UserProfileDTO dto = new UserProfileDTO();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setBio(user.getBio());
        dto.setAvatar(user.getAvatar());
        dto.setCreatedAt(user.getCreatedAt());
        return dto;
    }

    @Override
    public boolean updateProfile(Integer userId, String nickname, String bio) {
        User user = baseMapper.selectById(userId);
        if (user == null) return false;
        if (nickname != null) user.setNickname(nickname);
        if (bio != null) user.setBio(bio);
        return baseMapper.updateById(user) > 0;
    }

    @Override
    public boolean updateAvatar(Integer userId, String avatarUrl) {
        User user = baseMapper.selectById(userId);
        if (user == null) return false;
        user.setAvatar(avatarUrl == null || avatarUrl.isBlank() ? null : avatarUrl.trim());
        return baseMapper.updateById(user) > 0;
    }

    @Override
    public boolean changePassword(Integer userId, String oldPassword, String newPassword) {
        User user = baseMapper.selectById(userId);
        if (user == null) return false;
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            return false;
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setPasswordChangedAt(LocalDateTime.now());
        return baseMapper.updateById(user) > 0;
    }
}
