package com.eco.bird.rbac.infrastructure;

import com.eco.bird.rbac.infrastructure.RbacRows.AssignmentRow;
import com.eco.bird.rbac.infrastructure.RbacRows.AuditLogRow;
import com.eco.bird.rbac.infrastructure.RbacRows.DepartmentRow;
import com.eco.bird.rbac.infrastructure.RbacRows.PermissionDependencyRow;
import com.eco.bird.rbac.infrastructure.RbacRows.PermissionPackageRow;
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
    @Select("""
            SELECT id, code, name, description, built_in AS builtIn,
                   root_role AS rootRole, default_role AS defaultRole,
                   status, data_scope AS dataScope
            FROM sys_role
            WHERE status <> 'DELETED'
            ORDER BY id
            """)
    List<RoleRow> findRoles();

    @Select("""
            SELECT id, code, name, module, description, built_in AS builtIn,
                   status, risk_level AS riskLevel
            FROM sys_permission
            WHERE status <> 'DELETED'
            ORDER BY sort_order, id
            """)
    List<PermissionRow> findPermissions();

    @Select("""
            SELECT id, username, nickname, email, status
            FROM users
            ORDER BY id
            """)
    List<UserRow> findUsers();

    @Select("""
            SELECT role_id AS ownerId, permission_id AS targetId
            FROM sys_role_permission
            ORDER BY role_id, permission_id
            """)
    List<AssignmentRow> findRolePermissions();

    @Select("""
            SELECT user_id AS ownerId, role_id AS targetId
            FROM sys_user_role
            ORDER BY user_id, role_id
            """)
    List<AssignmentRow> findUserRoles();

    @Select("""
            SELECT package_id AS ownerId, permission_id AS targetId
            FROM sys_permission_package_item
            ORDER BY package_id, permission_id
            """)
    List<AssignmentRow> findPackagePermissions();

    @Select("""
            SELECT user_id AS ownerId, department_id AS targetId
            FROM sys_user_department
            ORDER BY user_id, department_id
            """)
    List<AssignmentRow> findUserDepartments();

    @Select("""
            SELECT role_id AS ownerId, department_id AS targetId
            FROM sys_role_data_scope_dept
            ORDER BY role_id, department_id
            """)
    List<AssignmentRow> findRoleDataScopeDepartments();

    @Select("""
            SELECT id, code, name, description, status
            FROM sys_permission_package
            WHERE status <> 'DELETED'
            ORDER BY sort_order, id
            """)
    List<PermissionPackageRow> findPermissionPackages();

    @Select("""
            SELECT permission_id AS permissionId,
                   required_permission_id AS requiredPermissionId
            FROM sys_permission_dependency
            ORDER BY permission_id, required_permission_id
            """)
    List<PermissionDependencyRow> findPermissionDependencies();

    @Select("""
            SELECT id, parent_id AS parentId, code, name,
                   leader_user_id AS leaderUserId, status,
                   is_default AS defaultDepartment, sort_order AS sortOrder
            FROM sys_department
            WHERE status <> 'DELETED'
            ORDER BY sort_order, id
            """)
    List<DepartmentRow> findDepartments();

    @Select("""
            SELECT DISTINCT r.code
            FROM sys_role r
            JOIN sys_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId}
              AND r.status = 'ACTIVE'
            ORDER BY r.id
            """)
    List<String> findRoleCodesByUser(@Param("userId") Integer userId);

    @Select("""
            SELECT DISTINCT p.code
            FROM sys_permission p
            JOIN sys_role_permission rp ON rp.permission_id = p.id
            JOIN sys_user_role ur ON ur.role_id = rp.role_id
            JOIN sys_role r ON r.id = ur.role_id
            WHERE ur.user_id = #{userId}
              AND r.status = 'ACTIVE'
              AND p.status = 'ACTIVE'
            ORDER BY p.sort_order, p.id
            """)
    List<String> findPermissionCodesByUser(@Param("userId") Integer userId);

    @Select("SELECT id FROM sys_role WHERE code = #{code} AND status <> 'DELETED'")
    Integer findRoleIdByCode(@Param("code") String code);

    @Select("SELECT id FROM sys_role WHERE default_role = 1 AND status = 'ACTIVE' ORDER BY id LIMIT 1")
    Integer findDefaultRoleId();

    @Select("SELECT id FROM sys_role WHERE root_role = 1 AND status = 'ACTIVE' ORDER BY id LIMIT 1")
    Integer findRootRoleId();

    @Select("SELECT id FROM sys_department WHERE is_default = 1 AND status = 'ACTIVE' ORDER BY id LIMIT 1")
    Integer findDefaultDepartmentId();

    @Select("SELECT id FROM sys_department WHERE code = #{code} AND status <> 'DELETED'")
    Integer findDepartmentIdByCode(@Param("code") String code);

    @Select("SELECT id FROM sys_permission WHERE code = #{code} AND status <> 'DELETED'")
    Integer findPermissionIdByCode(@Param("code") String code);

    @Insert("""
            INSERT INTO sys_role (
              code, name, description, built_in, root_role, default_role, status, data_scope
            ) VALUES (
              #{code}, #{name}, #{description}, FALSE, FALSE, FALSE, 'ACTIVE', 'SELF'
            )
            """)
    int insertRole(
            @Param("code") String code,
            @Param("name") String name,
            @Param("description") String description);

    @Update("""
            UPDATE sys_role
            SET name = #{name}, description = #{description}
            WHERE id = #{id} AND status <> 'DELETED'
            """)
    int updateRole(
            @Param("id") Integer id,
            @Param("name") String name,
            @Param("description") String description);

    @Update("""
            UPDATE sys_role SET status = #{status}
            WHERE id = #{id} AND built_in = FALSE AND root_role = FALSE
            """)
    int updateRoleStatus(@Param("id") Integer id, @Param("status") String status);

    @Update("""
            UPDATE sys_role SET status = 'DELETED'
            WHERE id = #{id}
              AND built_in = FALSE
              AND root_role = FALSE
              AND default_role = FALSE
            """)
    int deleteRole(@Param("id") Integer id);

    @Insert("""
            INSERT INTO sys_permission (
              code, name, module, description, sort_order, built_in, status, risk_level
            ) VALUES (
              #{code}, #{name}, #{module}, #{description}, #{sortOrder}, FALSE, 'ACTIVE', #{riskLevel}
            )
            """)
    int insertPermission(
            @Param("code") String code,
            @Param("name") String name,
            @Param("module") String module,
            @Param("description") String description,
            @Param("sortOrder") Integer sortOrder,
            @Param("riskLevel") String riskLevel);

    @Update("""
            UPDATE sys_permission
            SET name = #{name},
                module = #{module},
                description = #{description},
                risk_level = #{riskLevel}
            WHERE id = #{id} AND status <> 'DELETED'
            """)
    int updatePermission(
            @Param("id") Integer id,
            @Param("name") String name,
            @Param("module") String module,
            @Param("description") String description,
            @Param("riskLevel") String riskLevel);

    @Delete("DELETE FROM sys_permission WHERE id = #{id} AND built_in = FALSE")
    int deletePermission(@Param("id") Integer id);

    @Select("SELECT COUNT(*) FROM sys_user_role WHERE role_id = #{roleId}")
    int countRoleUsers(@Param("roleId") Integer roleId);

    @Select("SELECT COUNT(*) FROM sys_role_permission WHERE permission_id = #{permissionId}")
    int countPermissionRoles(@Param("permissionId") Integer permissionId);

    @Insert("""
            INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
            SELECT r.id, p.id FROM sys_role r CROSS JOIN sys_permission p
            WHERE r.root_role = 1 AND r.status = 'ACTIVE' AND p.status = 'ACTIVE'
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

    @Update("""
            UPDATE sys_role SET data_scope = #{dataScope}
            WHERE id = #{roleId} AND status <> 'DELETED'
            """)
    int updateRoleDataScope(
            @Param("roleId") Integer roleId,
            @Param("dataScope") String dataScope);

    @Delete("DELETE FROM sys_role_data_scope_dept WHERE role_id = #{roleId}")
    int deleteRoleDataScopeDepartments(@Param("roleId") Integer roleId);

    @Insert("""
            <script>
            INSERT INTO sys_role_data_scope_dept (role_id, department_id)
            VALUES
            <foreach collection="departmentIds" item="departmentId" separator=",">
              (#{roleId}, #{departmentId})
            </foreach>
            </script>
            """)
    int insertRoleDataScopeDepartments(
            @Param("roleId") Integer roleId,
            @Param("departmentIds") List<Integer> departmentIds);

    @Insert("""
            INSERT INTO sys_department (
              parent_id, code, name, leader_user_id, status, is_default, sort_order
            ) VALUES (
              #{parentId}, #{code}, #{name}, #{leaderUserId}, 'ACTIVE', FALSE, #{sortOrder}
            )
            """)
    int insertDepartment(
            @Param("parentId") Integer parentId,
            @Param("code") String code,
            @Param("name") String name,
            @Param("leaderUserId") Integer leaderUserId,
            @Param("sortOrder") Integer sortOrder);

    @Update("""
            UPDATE sys_department
            SET parent_id = #{parentId},
                name = #{name},
                leader_user_id = #{leaderUserId},
                status = #{status},
                sort_order = #{sortOrder}
            WHERE id = #{id} AND status <> 'DELETED'
            """)
    int updateDepartment(
            @Param("id") Integer id,
            @Param("parentId") Integer parentId,
            @Param("name") String name,
            @Param("leaderUserId") Integer leaderUserId,
            @Param("status") String status,
            @Param("sortOrder") Integer sortOrder);

    @Update("""
            UPDATE sys_department SET status = 'DELETED'
            WHERE id = #{id} AND is_default = FALSE
            """)
    int deleteDepartment(@Param("id") Integer id);

    @Select("""
            SELECT COUNT(*) FROM sys_department
            WHERE parent_id = #{departmentId} AND status = 'ACTIVE'
            """)
    int countActiveDepartmentChildren(@Param("departmentId") Integer departmentId);

    @Delete("DELETE FROM sys_user_department WHERE user_id = #{userId}")
    int deleteUserDepartments(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO sys_user_department (user_id, department_id)
            VALUES
            <foreach collection="departmentIds" item="departmentId" separator=",">
              (#{userId}, #{departmentId})
            </foreach>
            </script>
            """)
    int insertUserDepartments(
            @Param("userId") Integer userId,
            @Param("departmentIds") List<Integer> departmentIds);

    @Select("""
            SELECT user_id FROM sys_user_role
            WHERE role_id = #{roleId}
            ORDER BY user_id
            """)
    List<Integer> findUserIdsByRole(@Param("roleId") Integer roleId);

    @Insert("""
            <script>
            INSERT IGNORE INTO sys_user_role (user_id, role_id)
            VALUES
            <foreach collection="userIds" item="userId" separator=",">
              (#{userId}, #{roleId})
            </foreach>
            </script>
            """)
    int insertUsersForRole(
            @Param("roleId") Integer roleId,
            @Param("userIds") List<Integer> userIds);

    @Update("""
            UPDATE users SET status = #{status}
            WHERE id = #{userId}
            """)
    int updateUserStatus(
            @Param("userId") Integer userId,
            @Param("status") String status);

    @Insert("""
            INSERT INTO sys_auth_audit_log (
              operator_id, operator_name, target_type, target_id,
              action, before_value, after_value, client_ip
            ) VALUES (
              #{operatorId}, #{operatorName}, #{targetType}, #{targetId},
              #{action}, #{beforeValue}, #{afterValue}, #{clientIp}
            )
            """)
    int insertAuditLog(
            @Param("operatorId") Integer operatorId,
            @Param("operatorName") String operatorName,
            @Param("targetType") String targetType,
            @Param("targetId") Integer targetId,
            @Param("action") String action,
            @Param("beforeValue") String beforeValue,
            @Param("afterValue") String afterValue,
            @Param("clientIp") String clientIp);

    @Select("""
            SELECT id, operator_id AS operatorId, operator_name AS operatorName,
                   target_type AS targetType, target_id AS targetId, action,
                   before_value AS beforeValue, after_value AS afterValue,
                   client_ip AS clientIp, created_at AS createdAt
            FROM sys_auth_audit_log
            ORDER BY id DESC
            LIMIT #{limit}
            """)
    List<AuditLogRow> findAuditLogs(@Param("limit") int limit);
}
