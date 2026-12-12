package com.eco.bird.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eco.bird.entity.User;
import com.eco.bird.dto.UserProfileDTO;

public interface UserService extends IService<User> {
    boolean register(String username, String email, String password);
    User findByUsername(String username);
    User findByEmail(String email);
    void markLogin(Integer userId);
    UserProfileDTO getProfile(Integer userId);
    boolean updateProfile(Integer userId, String nickname, String bio);

    boolean updateAvatar(Integer userId, String avatarUrl);
    boolean changePassword(Integer userId, String oldPassword, String newPassword);
}
