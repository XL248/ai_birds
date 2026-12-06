package com.eco.bird.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eco.bird.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    @Select("""
            SELECT COUNT(*) FROM users
            WHERE id = #{userId}
              AND status NOT IN ('DISABLED', 'DELETED')
            """)
    int countActiveById(@Param("userId") Integer userId);
}
