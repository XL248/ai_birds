package com.eco.bird.rbac.infrastructure;

import com.eco.bird.rbac.infrastructure.RbacRows.AssignmentRow;
import com.eco.bird.rbac.infrastructure.RbacRows.PermissionRow;
import com.eco.bird.rbac.infrastructure.RbacRows.RoleRow;
import com.eco.bird.rbac.infrastructure.RbacRows.UserRow;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface RbacMapper {
    @Select("SELECT id, code, name, description, built_in AS builtIn, "
            + "root_role AS rootRole, default_role AS defaultRole FROM sys_role ORDER BY id")
    List<RoleRow> findRoles();

    @Select("SELECT id, code, name, module, description, built_in AS builtIn "
            + "FROM sys_permission ORDER BY sort_order, id")
    List<PermissionRow> findPermissions();

    @Select("SELECT id, username, nickname FROM users ORDER BY id")
    List<UserRow> findUsers();

    @Select("SELECT role_id AS ownerId, permission_id AS targetId FROM sys_role_permission ORDER BY role_id, permission_id")
    List<AssignmentRow> findRolePermissions();

    @Select("SELECT user_id AS ownerId, role_id AS targetId FROM sys_user_role ORDER BY user_id, role_id")
    List<AssignmentRow> findUserRoles();

    @Select("""
            SELECT r.code
            FROM sys_role r
            JOIN sys_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId}
            ORDER BY r.id
            """)
    List<String> findRoleCodesByUser(@Param("userId") Integer userId);

    @Select("""
            SELECT DISTINCT p.code
            FROM sys_permission p
            JOIN sys_role_permission rp ON rp.permission_id = p.id
            JOIN sys_user_role ur ON ur.role_id = rp.role_id
            WHERE ur.user_id = #{userId}
            ORDER BY p.sort_order, p.id
            """)
    List<String> findPermissionCodesByUser(@Param("userId") Integer userId);

    @Select("SELECT id FROM sys_role WHERE code = #{code}")
    Integer findRoleIdByCode(@Param("code") String code);

    @Select("SELECT id FROM sys_role WHERE default_role = 1 ORDER BY id LIMIT 1")
    Integer findDefaultRoleId();

    @Select("SELECT id FROM sys_role WHERE root_role = 1 ORDER BY id LIMIT 1")
    Integer findRootRoleId();

    @Insert("""
            INSERT INTO sys_role (code, name, description, built_in, root_role, default_role)
            VALUES (#{code}, #{name}, #{description}, FALSE, FALSE, FALSE)
            """)
    int insertRole(
            @Param("code") String code,
            @Param("name") String name,
            @Param("description") String description);

    @Update("""
            UPDATE sys_role SET name = #{name}, description = #{description}
            WHERE id = #{id}
            """)
    int updateRole(
            @Param("id") Integer id,
            @Param("name") String name,
            @Param("description") String description);

    @Delete("DELETE FROM sys_role WHERE id = #{id} AND built_in = FALSE AND root_role = FALSE")
    int deleteRole(@Param("id") Integer id);

    @Insert("""
            INSERT INTO sys_permission (code, name, module, description, sort_order, built_in)
            VALUES (#{code}, #{name}, #{module}, #{description}, #{sortOrder}, FALSE)
            """)
    int insertPermission(
            @Param("code") String code,
            @Param("name") String name,
            @Param("module") String module,
            @Param("description") String description,
            @Param("sortOrder") Integer sortOrder);

    @Update("""
            UPDATE sys_permission
            SET name = #{name}, module = #{module}, description = #{description}
            WHERE id = #{id}
            """)
    int updatePermission(
            @Param("id") Integer id,
            @Param("name") String name,
            @Param("module") String module,
            @Param("description") String description);

    @Delete("DELETE FROM sys_permission WHERE id = #{id} AND built_in = FALSE")
    int deletePermission(@Param("id") Integer id);

    @Select("SELECT COUNT(*) FROM sys_user_role WHERE role_id = #{roleId}")
    int countRoleUsers(@Param("roleId") Integer roleId);

    @Select("SELECT COUNT(*) FROM sys_role_permission WHERE permission_id = #{permissionId}")
    int countPermissionRoles(@Param("permissionId") Integer permissionId);

    @Insert("""
            INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
            SELECT r.id, p.id FROM sys_role r CROSS JOIN sys_permission p
            WHERE r.root_role = 1
            """)
    int syncRootPermissions();

    @Delete("DELETE FROM sys_role_permission WHERE role_id = #{roleId}")
    int deleteRolePermissions(@Param("roleId") Integer roleId);

    @Insert("""
            <script>
            INSERT INTO sys_role_permission (role_id, permission_id)
            VALUES
            <foreach collection="permissionIds" item="permissionId" separator=",">
              (#{roleId}, #{permissionId})
            </foreach>
            </script>
            """)
    int insertRolePermissions(
            @Param("roleId") Integer roleId,
            @Param("permissionIds") List<Integer> permissionIds);

    @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    int deleteUserRoles(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO sys_user_role (user_id, role_id)
            VALUES
            <foreach collection="roleIds" item="roleId" separator=",">
              (#{userId}, #{roleId})
            </foreach>
            </script>
            """)
    int insertUserRoles(
            @Param("userId") Integer userId,
            @Param("roleIds") List<Integer> roleIds);
}
