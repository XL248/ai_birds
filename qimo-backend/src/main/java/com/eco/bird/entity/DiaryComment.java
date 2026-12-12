package com.eco.bird.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("diary_comment")
public class DiaryComment {
    @TableId(type = IdType.AUTO)
    private Integer id;
    @TableField("diary_id")
    private Integer diaryId;
    @TableField("user_id")
    private Integer userId;
    @TableField("parent_id")
    private Integer parentId;
    private String content;
    @TableField("image_url")
    private String imageUrl;
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
