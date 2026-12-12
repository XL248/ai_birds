package com.eco.bird.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class DiaryCommentDTO {
    private Integer id;
    private Integer diaryId;
    private Integer parentId;
    private String content;
    private String imageUrl;
    private LocalDateTime createdAt;
    private Integer userId;
    private String username;
    private String nickname;
    /** 被回复者昵称（楼中楼展示用） */
    private String replyToName;
    /** 是否本人可删除 */
    private Boolean mine = false;
    private List<DiaryCommentDTO> children = new ArrayList<>();
}
