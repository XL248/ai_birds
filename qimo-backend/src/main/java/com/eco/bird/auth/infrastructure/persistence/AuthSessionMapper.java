package com.eco.bird.auth.infrastructure.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AuthSessionMapper {
    @Insert("""
            INSERT INTO auth_session (
              session_id, user_id, client_ip, user_agent, expires_at
            ) VALUES (
              #{sessionId}, #{userId}, #{clientIp}, #{userAgent}, #{expiresAt}
            )
            """)
    int insert(
            @Param("sessionId") String sessionId,
            @Param("userId") Integer userId,
            @Param("clientIp") String clientIp,
            @Param("userAgent") String userAgent,
            @Param("expiresAt") LocalDateTime expiresAt);

    @Update("""
            UPDATE auth_session
            SET last_seen_at = CURRENT_TIMESTAMP,
                expires_at = #{expiresAt}
            WHERE session_id = #{sessionId}
              AND user_id = #{userId}
              AND revoked_at IS NULL
            """)
    int touch(
            @Param("sessionId") String sessionId,
            @Param("userId") Integer userId,
            @Param("expiresAt") LocalDateTime expiresAt);

    @Select("""
            SELECT COUNT(*) FROM auth_session
            WHERE session_id = #{sessionId}
              AND user_id = #{userId}
              AND revoked_at IS NULL
              AND expires_at > CURRENT_TIMESTAMP
            """)
    int isActive(
            @Param("sessionId") String sessionId,
            @Param("userId") Integer userId);

    @Update("""
            UPDATE auth_session
            SET revoked_at = CURRENT_TIMESTAMP
            WHERE session_id = #{sessionId}
              AND user_id = #{userId}
              AND revoked_at IS NULL
            """)
    int revoke(
            @Param("sessionId") String sessionId,
            @Param("userId") Integer userId);

    @Update("""
            UPDATE auth_session
            SET revoked_at = CURRENT_TIMESTAMP
            WHERE user_id = #{userId}
              AND revoked_at IS NULL
            """)
    int revokeAll(@Param("userId") Integer userId);
}
