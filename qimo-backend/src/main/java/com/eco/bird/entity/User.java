package com.eco.bird.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("users")
public class User {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private String username;
    private String password;
    private String email;
    private String status;
    private String nickname;
    private String bio;
    private String avatar;
    @TableField("quiz_high_score")
    private Integer quizHighScore;
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @TableField("last_login_time")
    private LocalDateTime lastLoginTime;
    @TableField("password_changed_at")
    private LocalDateTime passwordChangedAt;
}
