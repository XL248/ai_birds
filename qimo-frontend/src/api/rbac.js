import { api } from '../api.js'

export class RbacApiError extends Error {
  constructor(status, message) {
    super(message)
    this.name = 'RbacApiError'
    this.status = status
  }
}

export async function fetchRbacOverview() {
  return request('/api/admin/rbac/overview')
}

export async function fetchRbacAuditLogs(limit = 50) {
  const result = await request(`/api/admin/rbac/audit?limit=${limit}`)
  return (result.auditLogs || []).map((log) => ({
    ...log,
    createTime: log.createdAt
  }))
}

export async function createRole(payload) {
  await request('/api/admin/rbac/roles', {
    method: 'POST',
    body: payload
  })
  return findRoleByCode(payload.code)
}

export async function copyRole(roleId, payload) {
  await request(`/api/admin/rbac/roles/${roleId}/copy`, {
    method: 'POST',
    body: payload
  })
  return findRoleByCode(payload.code)
}

export async function updateRole(roleId, payload) {
  await request(`/api/admin/rbac/roles/${roleId}`, {
    method: 'PUT',
    body: payload
  })
  return findRoleById(roleId)
}

export async function updateRoleStatus(roleId, status) {
  await request(`/api/admin/rbac/roles/${roleId}/status`, {
    method: 'PUT',
    body: { status }
  })
  return findRoleById(roleId)
}

export async function deleteRole(roleId) {
  await request(`/api/admin/rbac/roles/${roleId}`, { method: 'DELETE' })
}

export async function updateRolePermissions(roleId, permissionIds, confirmHighRisk = false) {
  await request(`/api/admin/rbac/roles/${roleId}/permissions`, {
    method: 'PUT',
    body: { permissionIds, confirmHighRisk }
  })
}

export async function updateRoleDataScope(roleId, dataScope, departmentIds) {
  await request(`/api/admin/rbac/roles/${roleId}/data-scope`, {
    method: 'PUT',
    body: { dataScope, departmentIds }
  })
}

export async function updateUserRoles(userId, roleIds) {
  await request(`/api/admin/rbac/users/${userId}/roles`, {
    method: 'PUT',
    body: { roleIds }
  })
}

export async function updateUserDepartments(userId, departmentIds) {
  await request(`/api/admin/rbac/users/${userId}/departments`, {
    method: 'PUT',
    body: { departmentIds }
  })
}

export async function createPermission(payload) {
  await request('/api/admin/rbac/permissions', {
    method: 'POST',
    body: payload
  })
  const overview = await fetchRbacOverview()
  return overview.permissionGroups
    .flatMap((group) => group.permissions)
    .find((permission) => permission.code === payload.code)
}

export async function updatePermission(permissionId, payload) {
  await request(`/api/admin/rbac/permissions/${permissionId}`, {
    method: 'PUT',
    body: payload
  })
  const overview = await fetchRbacOverview()
  return overview.permissionGroups
    .flatMap((group) => group.permissions)
    .find((permission) => permission.id === permissionId)
}

export async function deletePermission(permissionId) {
  await request(`/api/admin/rbac/permissions/${permissionId}`, { method: 'DELETE' })
}

export async function createDepartment(payload) {
  await request('/api/admin/rbac/departments', {
    method: 'POST',
    body: payload
  })
  return findDepartmentByCode(payload.code)
}

export async function updateDepartment(departmentId, payload) {
  await request(`/api/admin/rbac/departments/${departmentId}`, {
    method: 'PUT',
    body: payload
  })
  return findDepartmentById(departmentId)
}

export async function deleteDepartment(departmentId) {
  await request(`/api/admin/rbac/departments/${departmentId}`, { method: 'DELETE' })
}

export async function updateDepartmentMembers(departmentId, userIds) {
  await request(`/api/admin/rbac/departments/${departmentId}/members`, {
    method: 'PUT',
    body: { userIds }
  })
}

async function findRoleByCode(code) {
  const overview = await fetchRbacOverview()
  return overview.roles.find((role) => role.code === code)
}

async function findRoleById(roleId) {
  const overview = await fetchRbacOverview()
  return overview.roles.find((role) => role.id === roleId)
}

async function findDepartmentByCode(code) {
  const overview = await fetchRbacOverview()
  return overview.departments.find((department) => department.code === code)
}

async function findDepartmentById(departmentId) {
  const overview = await fetchRbacOverview()
  return overview.departments.find((department) => department.id === departmentId)
}

async function request(path, options = {}) {
  try {
    return await apiRequest(path, options)
  } catch (error) {
    throw new RbacApiError(
      error.status,
      error.payload?.message || error.message || 'RBAC 请求失败'
    )
  }
}

async function apiRequest(path, options) {
  if (options.method === 'POST') return api.post(path, options.body)
  if (options.method === 'PUT') return api.put(path, options.body)
  if (options.method === 'DELETE') return api.delete(path, options.body)
  return api.get(path)
}
