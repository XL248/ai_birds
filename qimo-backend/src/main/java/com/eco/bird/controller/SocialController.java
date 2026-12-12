package com.eco.bird.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eco.bird.dto.DiaryCommentDTO;
import com.eco.bird.dto.DiaryListDTO;
import com.eco.bird.dto.ObservationDTO;
import com.eco.bird.dto.ObservationSessionDTO;
import com.eco.bird.entity.Diary;
import com.eco.bird.entity.Favorite;
import com.eco.bird.media.MediaStorageService;
import com.eco.bird.media.StoredImage;
import com.eco.bird.security.CurrentUserProvider;
import com.eco.bird.service.ObservationService;
import com.eco.bird.service.SocialService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/social")
@RequiredArgsConstructor
public class SocialController {

    private final SocialService socialService;
    private final ObservationService observationService;
    private final CurrentUserProvider currentUserProvider;
    private final MediaStorageService mediaStorageService;

    private Integer userId(Authentication authentication) {
        return authentication == null ? null : currentUserProvider.requireUserId(authentication);
    }

    /**
     * 评论配图：只接受本站上传目录下的相对地址，避免被塞进外链。
     */
    private String normalizeImageUrl(Object raw) {
        if (raw == null) {
            return null;
        }
        String url = raw.toString().trim();
        if (url.isEmpty()) {
            return null;
        }
        if (url.length() > 255 || !url.startsWith("/uploads/")) {
            throw new IllegalArgumentException("图片地址不正确");
        }
        return url;
    }

    /** 评论里带一张配图：先上传拿到地址，再随评论提交。 */
    @PostMapping("/comment-image")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> uploadCommentImage(
            @RequestParam("file") MultipartFile file) {
        try {
            StoredImage stored = mediaStorageService.storeOriginal("comments", file);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "url", stored.imageUrl(),
                    "thumbUrl", stored.thumbnailUrl(),
                    "width", stored.width(),
                    "height", stored.height()));
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", error.getMessage()));
        }
    }

    /** 管理员 / 超管 / 带 social.comment.manage 的人可以管理别人的评论。 */
    private boolean canModerate(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        try {
            var principal = currentUserProvider.require(authentication);
            boolean roleOk = principal.roles() != null
                    && principal.roles().stream()
                    .anyMatch(role -> "ADMIN".equals(role) || "SUPER_ADMIN".equals(role));
            return roleOk || (principal.permissions() != null
                    && principal.permissions().contains("social.comment.manage"));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private String cleanComment(String raw) {
        String content = raw == null ? "" : raw.trim();
        if (content.isEmpty()) {
            throw new IllegalArgumentException("说点什么再发吧");
        }
        if (content.length() > 500) {
            throw new IllegalArgumentException("评论不超过 500 字");
        }
        return content;
    }

    /** 个人中心「我的评论」：按模块分组，鸟类图鉴 + 社区日记。 */
    @GetMapping("/my-comments")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> myComments(Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        List<Map<String, Object>> birds = new ArrayList<>();
        for (var row : socialService.listCommentsByUser(userId, 200)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("birdName", row.getBirdName());
            item.put("content", row.getContent());
            item.put("imageUrl", row.getImageUrl());
            item.put("createdAt", row.getCreatedAt());
            birds.add(item);
        }
        List<Map<String, Object>> diaries = new ArrayList<>();
        for (var row : socialService.listDiaryCommentsByUser(userId, 200)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("diaryId", row.getDiaryId());
            item.put("parentId", row.getParentId());
            item.put("content", row.getContent());
            item.put("imageUrl", row.getImageUrl());
            item.put("createdAt", row.getCreatedAt());
            var diary = socialService.getDiaryById(row.getDiaryId());
            item.put("diaryTitle", diary == null ? "已删除的日记" : diary.getTitle());
            diaries.add(item);
        }
        return ResponseEntity.ok(Map.of("success", true, "birds", birds, "diaries", diaries));
    }

    @PutMapping("/comment/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> editComment(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        var row = socialService.getComment(id);
        if (row == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "评论不存在"));
        }
        if (!userId.equals(row.getUserId()) && !canModerate(authentication)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "只能修改自己的评论"));
        }
        String content;
        try {
            content = cleanComment(body.get("content") == null ? null : body.get("content").toString());
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", error.getMessage()));
        }
        socialService.updateComment(id, content);
        return ResponseEntity.ok(Map.of("success", true, "message", "评论已更新"));
    }

    @DeleteMapping("/comment/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> removeComment(
            @PathVariable Integer id, Authentication authentication) {
        Integer userId = userId(authentication);
        var row = socialService.getComment(id);
        if (row == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "评论不存在"));
        }
        if (!userId.equals(row.getUserId()) && !canModerate(authentication)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "只能删除自己的评论"));
        }
        socialService.deleteComment(id);
        return ResponseEntity.ok(Map.of("success", true, "message", "评论已删除"));
    }

    @PutMapping("/diary/comment/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> editDiaryComment(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        var row = socialService.getDiaryComment(id);
        if (row == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "评论不存在"));
        }
        if (!userId.equals(row.getUserId()) && !canModerate(authentication)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "只能修改自己的评论"));
        }
        String content;
        try {
            content = cleanComment(body.get("content") == null ? null : body.get("content").toString());
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", error.getMessage()));
        }
        socialService.updateDiaryComment(id, content);
        return ResponseEntity.ok(Map.of("success", true, "message", "评论已更新"));
    }

    @DeleteMapping("/diary/comment/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> removeDiaryComment(
            @PathVariable Integer id, Authentication authentication) {
        Integer userId = userId(authentication);
        var row = socialService.getDiaryComment(id);
        if (row == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "评论不存在"));
        }
        if (!userId.equals(row.getUserId()) && !canModerate(authentication)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "只能删除自己的评论"));
        }
        socialService.deleteDiaryComment(id);
        return ResponseEntity.ok(Map.of("success", true, "message", "评论已删除"));
    }

    // ========== 观察记录 ==========
    @PostMapping("/observation")
    @PreAuthorize("hasAuthority('social.checkin')")
    public ResponseEntity<Map<String, Object>> addObservation(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        try {
            ObservationDTO observation = observationService.create(
                    userId,
                    longValue(body.get("sessionId")),
                    integerValue(body.get("speciesId")),
                    stringValue(body.get("birdName")),
                    stringValue(body.get("observedAt")),
                    stringValue(body.get("location")),
                    integerValue(body.get("quantity")),
                    stringValue(body.get("note")),
                    stringValue(body.get("photoUrl")),
                    booleanValue(body.get("publishToGallery")));
            socialService.checkAchievements(userId, observation.getBirdName());
            Map<String, Object> observationStatus = observationService.status(
                    userId, observation.getSpeciesId(), observation.getBirdName());
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "观察记录已保存",
                    "observation", observation,
                    "observationCount", observationStatus.get("observationCount"),
                    "speciesCount", observationService.speciesCount(userId)));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", exception.getMessage()));
        }
    }

    @PostMapping("/session")
    @PreAuthorize("hasAuthority('social.checkin')")
    public ResponseEntity<Map<String, Object>> createSession(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        try {
            ObservationSessionDTO created = observationService.createSession(
                    userId,
                    stringValue(body.get("startedAt")),
                    stringValue(body.get("location")),
                    stringValue(body.get("weather")),
                    stringValue(body.get("notes")));
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "观鸟清单已创建",
                    "session", created));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", exception.getMessage()));
        }
    }

    @GetMapping("/sessions")
    @PreAuthorize("hasAuthority('social.checkin.read')")
    public ResponseEntity<Map<String, Object>> sessions(Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        List<ObservationSessionDTO> sessions = observationService.listSessions(userId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "sessions", sessions,
                "total", sessions.size()));
    }

    @GetMapping("/observations")
    @PreAuthorize("hasAuthority('social.checkin.read')")
    public ResponseEntity<Map<String, Object>> observations(Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        List<ObservationDTO> observations = observationService.list(userId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "observations", observations,
                "total", observations.size(),
                "speciesCount", observationService.speciesCount(userId)));
    }

    @GetMapping("/local-activity")
    public ResponseEntity<Map<String, Object>> localActivity(
            @RequestParam(defaultValue = "") String city,
            @RequestParam(defaultValue = "7") int days) {
        Map<String, Object> activity = observationService.localActivity(city, days);
        Map<String, Object> body = new LinkedHashMap<>(activity);
        body.put("success", true);
        body.put("city", city);
        return ResponseEntity.ok(body);
    }

    @DeleteMapping("/observation/{id}")
    @PreAuthorize("hasAuthority('social.checkin')")
    public ResponseEntity<Map<String, Object>> deleteObservation(
            @PathVariable Long id,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        boolean deleted = observationService.delete(userId, id);
        return ResponseEntity.ok(Map.of(
                "success", deleted,
                "message", deleted ? "观察记录已删除" : "观察记录不存在"));
    }

    // Legacy checkin endpoints retained for old static pages.
    @PostMapping("/checkin")
    @PreAuthorize("hasAuthority('social.checkin')")
    public ResponseEntity<Map<String, Object>> checkin(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        String birdName = body.get("birdName");
        if (birdName == null || birdName.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "缺少鸟名"));
        }
        ObservationDTO observation = observationService.create(
                userId, null, null, birdName.trim(), null, null, 1, "", "", false);
        socialService.checkAchievements(userId, observation.getBirdName());
        int total = observationService.speciesCount(userId);
        return ResponseEntity.ok(Map.of(
                "success", true, "message", "观察记录已保存", "total", total));
    }

    @DeleteMapping("/checkin")
    @PreAuthorize("hasAuthority('social.checkin')")
    public ResponseEntity<Map<String, Object>> cancelCheckin(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        String birdName = body.get("birdName");
        observationService.deleteSpeciesObservations(userId, null, birdName);
        int total = observationService.speciesCount(userId);
        return ResponseEntity.ok(Map.of("success", true, "message", "观察记录已删除", "total", total));
    }

    @GetMapping("/checkins")
    @PreAuthorize("hasAuthority('social.checkin.read')")
    public ResponseEntity<Map<String, Object>> checkins(Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        List<ObservationDTO> observations = observationService.list(userId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "birds", observations,
                "observations", observations,
                "total", observations.size(),
                "speciesCount", observationService.speciesCount(userId)));
    }

    @GetMapping("/bird-status")
    public ResponseEntity<Map<String, Object>> birdStatus(
            @RequestParam(required = false) Integer speciesId,
            @RequestParam(required = false) String birdName,
            Authentication authentication) {
        Integer userId = userId(authentication);
        Map<String, Object> observationStatus =
                observationService.status(userId, speciesId, birdName);
        if (userId == null) {
            Map<String, Object> anonymous = new LinkedHashMap<>(observationStatus);
            anonymous.put("checkedIn", false);
            anonymous.put("favorited", false);
            return ResponseEntity.ok(anonymous);
        }
        Map<String, Object> result = new LinkedHashMap<>(observationStatus);
        result.put("checkedIn", observationStatus.get("observed"));
        result.put("favorited", socialService.isFavorited(userId, birdName));
        return ResponseEntity.ok(result);
    }

    // ========== 收藏 ==========
    @PostMapping("/favorite")
    @PreAuthorize("hasAuthority('social.favorite')")
    public ResponseEntity<Map<String, Object>> favorite(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        String birdName = body.get("birdName");
        if (birdName == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false));
        }
        socialService.favorite(userId, birdName.trim());
        return ResponseEntity.ok(Map.of("success", true, "message", "已收藏"));
    }

    @DeleteMapping("/favorite")
    @PreAuthorize("hasAuthority('social.favorite')")
    public ResponseEntity<Map<String, Object>> cancelFavorite(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        String birdName = body.get("birdName");
        socialService.cancelFavorite(userId, birdName);
        return ResponseEntity.ok(Map.of("success", true, "message", "已取消收藏"));
    }

    @GetMapping("/favorites")
    @PreAuthorize("hasAuthority('social.favorite.read')")
    public ResponseEntity<Map<String, Object>> favorites(Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        return ResponseEntity.ok(Map.of("success", true, "birds", socialService.getFavorites(userId)));
    }

    // ========== 评论 ==========
    @GetMapping("/comments")
    public ResponseEntity<Map<String, Object>> comments(@RequestParam String birdName) {
        if (birdName == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false));
        }
        return ResponseEntity.ok(Map.of("success", true, "comments", socialService.getComments(birdName)));
    }

    @PostMapping("/comment")
    @PreAuthorize("hasAuthority('social.comment.create')")
    public ResponseEntity<Map<String, Object>> comment(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        String birdName = body.get("birdName");
        String content = body.get("content");
        String imageUrl;
        try {
            imageUrl = normalizeImageUrl(body.get("imageUrl"));
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", error.getMessage()));
        }
        if (birdName == null || content == null || content.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "内容不能为空"));
        }
        if (content.length() > 500) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "评论不超过500字"));
        }
        socialService.addComment(userId, birdName, content.trim(), imageUrl);
        return ResponseEntity.ok(Map.of("success", true, "message", "评论已发布"));
    }

    // ========== 日记 ==========
    @PostMapping("/diary")
    @PreAuthorize("hasAuthority('social.diary.create')")
    public ResponseEntity<Map<String, Object>> addDiary(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        String title = body.get("title");
        if (title == null || title.trim().isEmpty() || title.length() > 128) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "标题必填且128字以内"));
        }
        socialService.addDiary(userId, title.trim(), body.get("content"), body.get("location"), body.get("birdName"));
        return ResponseEntity.ok(Map.of("success", true, "message", "日记已发布"));
    }

    @GetMapping("/diaries")
    public ResponseEntity<Map<String, Object>> diaries(@RequestParam(defaultValue = "1") int page) {
        Page<DiaryListDTO> diaryPage = socialService.getDiaries(page, 10);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "diaries", diaryPage.getRecords(),
                "total", diaryPage.getTotal(),
                "page", page,
                "totalPages", diaryPage.getPages()
        ));
    }

    @GetMapping("/my-diaries")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> myDiaries(
            @RequestParam(defaultValue = "1") int page,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        Page<DiaryListDTO> diaryPage = socialService.getMyDiaries(userId, page, 10);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "diaries", diaryPage.getRecords(),
                "total", diaryPage.getTotal(),
                "page", page,
                "totalPages", diaryPage.getPages()
        ));
    }

    @GetMapping("/diary/{id}")
    public ResponseEntity<Map<String, Object>> diary(@PathVariable Integer id) {
        Diary d = socialService.getDiaryById(id);
        if (d == null) {
            return ResponseEntity.status(404).body(Map.of("success", false));
        }
        return ResponseEntity.ok(Map.of("success", true, "diary", d));
    }

    // ========== 日记评论（贴吧式讨论） ==========
    @GetMapping("/diary/{id}/comments")
    public ResponseEntity<Map<String, Object>> diaryComments(@PathVariable Integer id, Authentication authentication) {
        if (socialService.getDiaryById(id) == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "日记不存在"));
        }
        Integer viewerId = userId(authentication);
        List<DiaryCommentDTO> comments = socialService.getDiaryComments(id, viewerId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "comments", comments,
                "total", socialService.countDiaryComments(id)
        ));
    }

    @PostMapping("/diary/{id}/comment")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> addDiaryComment(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "请先登录"));
        }
        if (socialService.getDiaryById(id) == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "日记不存在"));
        }
        Object raw = body.get("content");
        String content = raw == null ? "" : raw.toString().trim();
        if (content.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "说点什么再发吧"));
        }
        if (content.length() > 500) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "评论不超过 500 字"));
        }
        Integer parentId = null;
        Object rawParent = body.get("parentId");
        if (rawParent instanceof Number number) {
            parentId = number.intValue();
        } else if (rawParent != null && !rawParent.toString().isBlank()) {
            try {
                parentId = Integer.parseInt(rawParent.toString().trim());
            } catch (NumberFormatException ignored) {
                parentId = null;
            }
        }
        String imageUrl;
        try {
            imageUrl = normalizeImageUrl(body.get("imageUrl"));
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", error.getMessage()));
        }
        socialService.addDiaryComment(userId, id, content, parentId, imageUrl);
        return ResponseEntity.ok(Map.of("success", true, "message", parentId == null ? "已发表评论" : "已回复"));
    }

    // ========== 排行榜 ==========
    @GetMapping("/leaderboard")
    public ResponseEntity<Map<String, Object>> leaderboard() {
        return ResponseEntity.ok(Map.of("success", true, "leaderboard", socialService.getLeaderboard()));
    }

    // ========== 成就 ==========
    @GetMapping("/achievements")
    @PreAuthorize("hasAuthority('social.achievements.read')")
    public ResponseEntity<Map<String, Object>> achievements(Authentication authentication) {
        Integer userId = userId(authentication);
        if (userId == null) {
            return ResponseEntity.ok(Map.of("success", true, "badges", new ArrayList<>()));
        }
        List<Map<String, Object>> badges = socialService.getAchievements(userId);
        return ResponseEntity.ok(Map.of("success", true, "badges", badges));
    }

    private Integer integerValue(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("观察记录数值格式不正确");
        }
    }

    private Long longValue(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("观察记录编号格式不正确");
        }
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean booleanValue(Object value) {
        return Boolean.TRUE.equals(value)
                || "true".equalsIgnoreCase(String.valueOf(value));
    }
}
