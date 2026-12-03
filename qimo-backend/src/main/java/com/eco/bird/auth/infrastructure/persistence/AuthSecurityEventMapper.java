package com.eco.bird.auth.infrastructure.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AuthSecurityEventMapper {
    @Insert("""
            INSERT INTO auth_security_event (
              user_id, event_type, description, client_ip, user_agent
            ) VALUES (
              #{userId}, #{eventType}, #{description}, #{clientIp}, #{userAgent}
            )
            """)
    int insert(
            @Param("userId") Integer userId,
            @Param("eventType") String eventType,
            @Param("description") String description,
            @Param("clientIp") String clientIp,
            @Param("userAgent") String userAgent);
}
