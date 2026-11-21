<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  Check,
  KeyRound,
  LoaderCircle,
  LockKeyhole,
  Pencil,
  Plus,
  Save,
  Search,
  ShieldCheck,
  Trash2,
  UserCog,
  UsersRound
} from 'lucide-vue-next'
import { api } from '../api.js'

const overview = ref(null)
const selectedRoleId = ref(null)
const selectedUserId = ref(null)
const draftPermissionIds = ref([])
const draftRoleIds = ref([])
const roleSearch = ref('')
const userSearch = ref('')
const loading = ref(true)
const saving = ref('')
const error = ref('')
const notice = ref('')
const roleEditorOpen = ref(false)
const roleForm = ref({ id: null, code: '', name: '', description: '' })
const permissionEditorOpen = ref(false)
const permissionForm = ref({
  id: null,
  code: '',
  name: '',
  module: '',
  description: '',
  builtIn: false
})

const allPermissions = computed(() => overview.value?.permissionGroups
  .flatMap((group) => group.permissions) || [])
const selectedRole = computed(() => overview.value?.roles
  .find((role) => role.id === selectedRoleId.value) || null)
const selectedUser = computed(() => overview.value?.users
  .find((user) => user.id === selectedUserId.value) || null)
const isRootRole = computed(() => Boolean(selectedRole.value?.rootRole))
const filteredRoles = computed(() => filterByKeyword(
  overview.value?.roles || [],
  roleSearch.value,
  (role) => `${role.name} ${role.code}`
))
const filteredUsers = computed(() => filterByKeyword(
  overview.value?.users || [],
  userSearch.value,
  (user) => `${user.username} ${user.nickname || ''}`
))
const selectedPermissionCount = computed(() => draftPermissionIds.value.length)
const roleDirty = computed(() => selectedRole.value
  && !sameIds(draftPermissionIds.value, selectedRole.value.permissionIds))
const userDirty = computed(() => selectedUser.value
  && !sameIds(draftRoleIds.value, selectedUser.value.roleIds))
const rootRole = computed(() => overview.value?.roles.find((role) => role.rootRole) || null)
const adminConsoleId = computed(() => allPermissions.value
  .find((permission) => permission.code === 'admin.console.access')?.id)
const adminUserCount = computed(() => overview.value?.users.filter((user) =>
  user.roleIds.some((roleId) => {
    const role = overview.value?.roles.find((item) => item.id === roleId)
    return role?.rootRole || role?.permissionIds.includes(adminConsoleId.value)
  })
).length || 0)
const rootAdminCount = computed(() => overview.value?.users.filter((user) =>
  user.roleIds.includes(rootRole.value?.id)
).length || 0)
const selectedUserIsLastRootAdmin = computed(() =>
  selectedUser.value?.roleIds.includes(rootRole.value?.id) && rootAdminCount.value <= 1)

onMounted(loadOverview)

async function loadOverview() {
  loading.value = true
  clearMessages()
  try {
    const result = await api.get('/api/admin/rbac/overview')
    overview.value = {
      roles: result.roles || [],
      permissionGroups: result.permissionGroups || [],
      users: result.users || []
    }
    const role = overview.value.roles.find((item) => item.id === selectedRoleId.value)
      || overview.value.roles.find((item) => item.code === 'USER')
      || overview.value.roles[0]
    const user = overview.value.users.find((item) => item.id === selectedUserId.value)
      || overview.value.users[0]
    if (role) selectRole(role)
    if (user) selectUser(user)
  } catch (loadError) {
    error.value = loadError.message || '权限数据加载失败。'
  } finally {
    loading.value = false
  }
}

function selectRole(role) {
  selectedRoleId.value = role.id
  draftPermissionIds.value = [...role.permissionIds].sort((a, b) => a - b)
  clearMessages()
}

function selectUser(user) {
  selectedUserId.value = user.id
  draftRoleIds.value = [...user.roleIds].sort((a, b) => a - b)
  clearMessages()
}

function togglePermission(permission, event) {
  const next = new Set(draftPermissionIds.value)
  if (event.target.checked) next.add(permission.id)
  else next.delete(permission.id)
  draftPermissionIds.value = [...next].sort((a, b) => a - b)
}

function toggleRole(role, event) {
  const next = new Set(draftRoleIds.value)
  if (event.target.checked) next.add(role.id)
  else next.delete(role.id)
  draftRoleIds.value = [...next].sort((a, b) => a - b)
}

function permissionLocked(permission) {
  return isRootRole.value
}

function editableGroupPermissions(permissions) {
  return permissions.filter((permission) => !permissionLocked(permission))
}

function groupChecked(permissions) {
  const editable = editableGroupPermissions(permissions)
  return editable.length > 0
    && editable.every((permission) => draftPermissionIds.value.includes(permission.id))
}

function groupDisabled(permissions) {
  return isRootRole.value || editableGroupPermissions(permissions).length === 0
}

function toggleGroup(permissions, event) {
  const next = new Set(draftPermissionIds.value)
  editableGroupPermissions(permissions).forEach((permission) => {
    if (event.target.checked) next.add(permission.id)
    else next.delete(permission.id)
  })
  draftPermissionIds.value = [...next].sort((a, b) => a - b)
}

function roleSelectionLocked(role) {
  return selectedUserIsLastRootAdmin.value && role.rootRole
}

async function saveRolePermissions() {
  if (!selectedRole.value || !roleDirty.value) return
  saving.value = 'role'
  clearMessages()
  try {
    const result = await api.put(
      `/api/admin/rbac/roles/${selectedRole.value.id}/permissions`,
      { permissionIds: draftPermissionIds.value }
    )
    await loadOverview()
    notice.value = result.message || '角色权限已保存。'
  } catch (saveError) {
    error.value = saveError.message || '角色权限保存失败。'
  } finally {
    saving.value = ''
  }
}

async function saveUserRoles() {
  if (!selectedUser.value || !userDirty.value) return
  saving.value = 'user'
  clearMessages()
  try {
    const result = await api.put(
      `/api/admin/rbac/users/${selectedUser.value.id}/roles`,
      { roleIds: draftRoleIds.value }
    )
    await loadOverview()
    notice.value = result.message || '用户角色已保存。'
  } catch (saveError) {
    error.value = saveError.message || '用户角色保存失败。'
  } finally {
    saving.value = ''
  }
}

function openCreateRole() {
  roleForm.value = { id: null, code: '', name: '', description: '' }
  roleEditorOpen.value = true
  clearMessages()
}

function openEditRole() {
  if (!selectedRole.value) return
  roleForm.value = {
    id: selectedRole.value.id,
    code: selectedRole.value.code,
    name: selectedRole.value.name,
    description: selectedRole.value.description
  }
  roleEditorOpen.value = true
  clearMessages()
}

async function saveRoleEditor() {
  saving.value = 'role-editor'
  clearMessages()
  try {
    if (roleForm.value.id) {
      await api.put(`/api/admin/rbac/roles/${roleForm.value.id}`, {
        name: roleForm.value.name,
        description: roleForm.value.description
      })
      notice.value = '角色信息已更新。'
    } else {
      await api.post('/api/admin/rbac/roles', roleForm.value)
      notice.value = '角色已创建。'
    }
    roleEditorOpen.value = false
    await loadOverview()
  } catch (saveError) {
    error.value = saveError.message || '角色保存失败。'
  } finally {
    saving.value = ''
  }
}

async function deleteSelectedRole() {
  if (!selectedRole.value || !window.confirm(`确认删除角色“${selectedRole.value.name}”？`)) return
  saving.value = 'role-delete'
  clearMessages()
  try {
    await api.delete(`/api/admin/rbac/roles/${selectedRole.value.id}`)
    selectedRoleId.value = null
    await loadOverview()
    notice.value = '角色已删除。'
  } catch (deleteError) {
    error.value = deleteError.message || '角色删除失败。'
  } finally {
    saving.value = ''
  }
}

function openCreatePermission() {
  permissionForm.value = {
    id: null,
    code: '',
    name: '',
    module: '',
    description: '',
    builtIn: false
  }
  permissionEditorOpen.value = true
  clearMessages()
}

function openEditPermission(permission) {
  permissionForm.value = {
    id: permission.id,
    code: permission.code,
    name: permission.name,
    module: permissionGroup(permission.id),
    description: permission.description,
    builtIn: permission.builtIn
  }
  permissionEditorOpen.value = true
  clearMessages()
}

function selectPermission(event) {
  const id = Number(event.target.value)
  if (!id) {
    openCreatePermission()
    return
  }
  const permission = allPermissions.value.find((item) => item.id === id)
  if (permission) openEditPermission(permission)
}

async function savePermissionEditor() {
  saving.value = 'permission-editor'
  clearMessages()
  try {
    if (permissionForm.value.id) {
      await api.put(`/api/admin/rbac/permissions/${permissionForm.value.id}`, {
        name: permissionForm.value.name,
        module: permissionForm.value.module,
        description: permissionForm.value.description
      })
      notice.value = '权限信息已更新。'
    } else {
      await api.post('/api/admin/rbac/permissions', permissionForm.value)
      notice.value = '权限已创建。'
    }
    permissionEditorOpen.value = false
    await loadOverview()
  } catch (saveError) {
    error.value = saveError.message || '权限保存失败。'
  } finally {
    saving.value = ''
  }
}

async function deletePermissionEditor() {
  if (!permissionForm.value.id
      || !window.confirm(`确认删除权限“${permissionForm.value.name}”？`)) return
  saving.value = 'permission-delete'
  clearMessages()
  try {
    await api.delete(`/api/admin/rbac/permissions/${permissionForm.value.id}`)
    permissionEditorOpen.value = false
    await loadOverview()
    notice.value = '权限已删除。'
  } catch (deleteError) {
    error.value = deleteError.message || '权限删除失败。'
  } finally {
    saving.value = ''
  }
}

function permissionGroup(permissionId) {
  return overview.value?.permissionGroups
    .find((group) => group.permissions.some((permission) => permission.id === permissionId))
    ?.module || ''
}

function roleName(roleId) {
  return overview.value?.roles.find((role) => role.id === roleId)?.name || `角色 ${roleId}`
}

function filterByKeyword(items, keyword, text) {
  const normalized = keyword.trim().toLowerCase()
  return normalized
    ? items.filter((item) => text(item).toLowerCase().includes(normalized))
    : items
}

function sameIds(left, right) {
  if (left.length !== right.length) return false
  const sortedLeft = [...left].sort((a, b) => a - b)
  const sortedRight = [...right].sort((a, b) => a - b)
  return sortedLeft.every((value, index) => value === sortedRight[index])
}

function clearMessages() {
  notice.value = ''
  error.value = ''
}
</script>

<template>
  <section class="page-banner rbac-banner">
    <div class="page-width banner-content">
      <p class="eyebrow">SECURITY / ROLE-BASED ACCESS CONTROL</p>
      <h1>角色与权限管理</h1>
      <p>按“用户 → 角色 → 权限点”分配访问能力，变更在下一次请求立即生效。</p>
    </div>
  </section>

  <section class="page-width rbac-shell">
    <div class="rbac-summary">
      <div><span><ShieldCheck :size="17" /> 系统角色</span><strong>{{ overview?.roles.length || 0 }}</strong><small>全部角色</small></div>
      <div><span><KeyRound :size="17" /> 功能权限</span><strong>{{ allPermissions.length }}</strong><small>可分配权限点</small></div>
      <div><span><UsersRound :size="17" /> 管理账号</span><strong>{{ adminUserCount }}</strong><small>拥有后台角色</small></div>
      <div><span><UserCog :size="17" /> 根角色用户</span><strong>{{ rootAdminCount }}</strong><small>权限管理的最后保障</small></div>
    </div>

    <p v-if="notice" class="inline-notice" role="status">{{ notice }}</p>
    <p v-if="error" class="form-message is-error rbac-notice" role="alert">{{ error }}</p>
    <div v-if="loading" class="loading-state"><LoaderCircle class="spin" :size="20" /> 正在载入权限配置…</div>

    <div v-else-if="overview" class="rbac-workspace">
      <section class="rbac-panel role-panel">
        <header class="rbac-heading">
          <div><p class="eyebrow">ROLE DIRECTORY</p><h2>选择角色</h2></div>
          <div class="rbac-heading-actions"><span>{{ filteredRoles.length }}</span><button class="icon-button" type="button" title="新建角色" @click="openCreateRole"><Plus :size="16" /></button></div>
        </header>
        <label class="rbac-search"><Search :size="15" /><input v-model="roleSearch" type="search" placeholder="搜索角色名称或编码" /></label>
        <div class="role-list">
          <button
            v-for="role in filteredRoles"
            :key="role.id"
            type="button"
            class="role-row"
            :class="{ selected: role.id === selectedRoleId, root: role.rootRole }"
            @click="selectRole(role)"
          >
            <span class="role-symbol"><ShieldCheck :size="16" /></span>
            <span class="role-copy"><strong>{{ role.name }}<em v-if="role.rootRole">根</em><em v-else-if="role.defaultRole">默认</em></strong><code>{{ role.code }}</code><small>{{ role.description }}</small></span>
            <span class="role-count">{{ role.permissionIds.length }} 权限<br />{{ role.userCount }} 用户</span>
          </button>
        </div>
      </section>

      <section class="rbac-panel permission-panel">
        <header class="rbac-heading">
          <div><p class="eyebrow">PERMISSION MATRIX</p><h2>{{ selectedRole?.name || '选择角色' }}</h2></div>
          <div class="rbac-heading-actions"><span class="permission-total"><strong>{{ selectedPermissionCount }}</strong> / {{ allPermissions.length }}</span><button class="icon-button" type="button" title="维护权限" @click="openCreatePermission"><Pencil :size="15" /></button></div>
        </header>

        <div v-if="selectedRole" class="permission-groups">
          <section v-for="group in overview.permissionGroups" :key="group.module" class="permission-group">
            <header>
              <div><h3>{{ group.module }}</h3><span>{{ group.permissions.filter((item) => draftPermissionIds.includes(item.id)).length }} / {{ group.permissions.length }}</span></div>
              <label :class="{ disabled: groupDisabled(group.permissions) }">
                <input type="checkbox" :checked="groupChecked(group.permissions)" :disabled="groupDisabled(group.permissions)" @change="toggleGroup(group.permissions, $event)" />
                全选
              </label>
            </header>
            <div class="permission-list">
              <label
                v-for="permission in group.permissions"
                :key="permission.id"
                class="permission-row"
                :class="{ checked: draftPermissionIds.includes(permission.id), locked: permissionLocked(permission) }"
              >
                <input type="checkbox" :checked="draftPermissionIds.includes(permission.id)" :disabled="permissionLocked(permission)" @change="togglePermission(permission, $event)" />
                <span class="check-mark"><Check :size="12" /></span>
                <span><strong>{{ permission.name }}</strong><small>{{ permission.code }} · {{ permission.description }}</small></span>
              </label>
            </div>
          </section>
        </div>

        <footer class="rbac-actions">
          <p v-if="isRootRole"><LockKeyhole :size="14" /> 根角色固定拥有全部权限</p>
          <p v-else-if="roleDirty">存在尚未保存的权限变更</p>
          <p v-else>权限配置已同步</p>
          <div class="rbac-action-buttons">
            <button class="button button-outline" type="button" @click="openEditRole"><Pencil :size="14" />编辑角色</button>
            <button v-if="selectedRole && !selectedRole.builtIn && !selectedRole.rootRole" class="button button-outline danger" type="button" :disabled="saving === 'role-delete'" @click="deleteSelectedRole"><Trash2 :size="14" />删除</button>
            <button class="button button-primary" type="button" :disabled="saving === 'role' || !roleDirty || isRootRole" @click="saveRolePermissions">
              <LoaderCircle v-if="saving === 'role'" class="spin" :size="16" /><Save v-else :size="16" /> 保存权限
            </button>
          </div>
        </footer>
      </section>

      <section class="rbac-panel user-panel">
        <header class="rbac-heading">
          <div><p class="eyebrow">MEMBER ACCESS</p><h2>用户角色</h2></div>
          <span>{{ filteredUsers.length }}</span>
        </header>
        <label class="rbac-search"><Search :size="15" /><input v-model="userSearch" type="search" placeholder="搜索账号或昵称" /></label>
        <div class="user-list">
          <button v-for="user in filteredUsers" :key="user.id" type="button" class="user-row" :class="{ selected: user.id === selectedUserId }" @click="selectUser(user)">
            <span class="user-avatar">{{ user.username.slice(0, 1).toUpperCase() }}</span>
            <span><strong>{{ user.nickname || user.username }}</strong><small>@{{ user.username }}</small></span>
            <span class="role-dots" :title="user.roleCodes.join(', ')">{{ user.roleCodes.length }}</span>
          </button>
        </div>

        <div v-if="selectedUser" class="role-assignment">
          <div class="assignment-title"><span>{{ selectedUser.nickname || selectedUser.username }}</span><small>已选 {{ draftRoleIds.length }} 个角色</small></div>
          <label v-for="role in overview.roles" :key="role.id" class="role-option" :class="{ disabled: roleSelectionLocked(role) }">
            <input type="checkbox" :checked="draftRoleIds.includes(role.id)" :disabled="roleSelectionLocked(role)" @change="toggleRole(role, $event)" />
            <span><strong>{{ role.name }}</strong><small>{{ role.code }} · {{ role.description }}</small></span>
          </label>
          <p v-if="selectedUserIsLastRootAdmin" class="last-admin-note"><LockKeyhole :size="13" /> 这是最后一位根角色用户，不能移除根角色。</p>
          <button class="button button-primary assignment-save" type="button" :disabled="saving === 'user' || !userDirty" @click="saveUserRoles">
            <LoaderCircle v-if="saving === 'user'" class="spin" :size="16" /><Save v-else :size="16" /> 保存用户角色
          </button>
        </div>
      </section>
    </div>

    <div v-if="roleEditorOpen" class="rbac-editor-backdrop" @click.self="roleEditorOpen = false">
      <form class="rbac-editor" @submit.prevent="saveRoleEditor">
        <header><div><p class="eyebrow">ROLE EDITOR</p><h2>{{ roleForm.id ? '编辑角色' : '新建角色' }}</h2></div><button type="button" class="icon-button" @click="roleEditorOpen = false">×</button></header>
        <label>角色编码<input v-model="roleForm.code" :disabled="Boolean(roleForm.id)" required maxlength="50" placeholder="例如 AUDITOR" /></label>
        <label>角色名称<input v-model="roleForm.name" required maxlength="100" placeholder="例如 观察审核员" /></label>
        <label>角色说明<textarea v-model="roleForm.description" maxlength="500" rows="3"></textarea></label>
        <footer><button class="button button-outline" type="button" @click="roleEditorOpen = false">取消</button><button class="button button-primary" type="submit" :disabled="saving === 'role-editor'">保存角色</button></footer>
      </form>
    </div>

    <div v-if="permissionEditorOpen" class="rbac-editor-backdrop" @click.self="permissionEditorOpen = false">
      <form class="rbac-editor" @submit.prevent="savePermissionEditor">
        <header><div><p class="eyebrow">PERMISSION EDITOR</p><h2>权限维护</h2></div><button type="button" class="icon-button" @click="permissionEditorOpen = false">×</button></header>
        <label>已有权限
          <select :value="permissionForm.id || ''" @change="selectPermission($event)">
            <option value="">新建权限</option>
            <option v-for="permission in allPermissions" :key="permission.id" :value="permission.id">{{ permission.name }}（{{ permission.code }}）</option>
          </select>
        </label>
        <label>权限编码<input v-model="permissionForm.code" :disabled="Boolean(permissionForm.id)" required maxlength="100" placeholder="例如 report.export" /></label>
        <label>权限名称<input v-model="permissionForm.name" required maxlength="100" /></label>
        <label>权限分组<input v-model="permissionForm.module" required maxlength="100" placeholder="例如 数据管理" /></label>
        <label>权限说明<textarea v-model="permissionForm.description" maxlength="500" rows="3"></textarea></label>
        <footer>
          <button v-if="permissionForm.id && !permissionForm.builtIn" class="button button-outline danger" type="button" :disabled="saving === 'permission-delete'" @click="deletePermissionEditor"><Trash2 :size="14" />删除权限</button>
          <button class="button button-outline" type="button" @click="permissionEditorOpen = false">取消</button>
          <button class="button button-primary" type="submit" :disabled="saving === 'permission-editor'">保存权限</button>
        </footer>
      </form>
    </div>
  </section>
</template>

<style scoped>
.rbac-banner { padding-top: 70px; background: #e6eee9; border-color: #d4e0da; }
.rbac-shell { padding-block: 32px 76px; }
.rbac-summary { display: grid; grid-template-columns: repeat(4, 1fr); margin-bottom: 24px; border: 1px solid var(--line); background: #fff; }
.rbac-summary > div { min-width: 0; display: grid; grid-template-columns: 1fr auto; gap: 4px 12px; padding: 17px 19px; border-right: 1px solid var(--line); }
.rbac-summary > div:last-child { border-right: 0; }
.rbac-summary span { display: flex; align-items: center; gap: 7px; color: #65786d; font-size: 11px; }
.rbac-summary strong { grid-row: span 2; align-self: center; color: var(--forest); font-size: 25px; font-weight: 600; font-variant-numeric: tabular-nums; }
.rbac-summary small { color: #93a097; font-size: 9px; }
.rbac-notice { margin-bottom: 16px; padding: 10px 12px; background: #fff3f0; }
.rbac-workspace { display: grid; grid-template-columns: 225px minmax(0, 1fr) 285px; gap: 16px; align-items: start; }
.rbac-panel { min-width: 0; border: 1px solid var(--line); background: #fff; }
.rbac-heading { min-height: 67px; display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 15px 16px; border-bottom: 1px solid var(--line); }
.rbac-heading .eyebrow { margin-bottom: 4px; font-size: 9px; }
.rbac-heading h2 { margin: 0; font-size: 17px; }
.rbac-heading > span { min-width: 27px; height: 27px; display: grid; place-items: center; border: 1px solid var(--line); color: #65776d; font-size: 10px; }
.rbac-heading-actions { display: flex; align-items: center; gap: 6px; }
.rbac-heading-actions .icon-button { width: 29px; height: 29px; border-color: var(--line); }
.permission-total { min-width: auto !important; width: auto; display: flex !important; gap: 3px; padding-inline: 8px; }
.permission-total strong { color: var(--forest); font-size: 15px; }
.rbac-search { min-height: 38px; display: flex; align-items: center; gap: 7px; margin: 12px; padding: 0 10px; border: 1px solid var(--line); color: #829087; }
.rbac-search input { min-width: 0; min-height: 34px; padding: 0; border: 0; background: transparent; font-size: 11px; }
.rbac-search input:focus-visible { outline: 0; }
.role-list, .user-list { max-height: 430px; overflow-y: auto; padding: 0 8px 8px; }
.role-row { width: 100%; display: grid; grid-template-columns: 30px minmax(0, 1fr) auto; gap: 9px; align-items: start; padding: 12px 8px; border: 1px solid transparent; border-top-color: #edf1ed; background: transparent; text-align: left; cursor: pointer; }
.role-row:first-child { border-top-color: transparent; }
.role-row:hover { background: #f7faf7; }
.role-row.selected { border-color: #b8cfc0; background: #edf5ef; }
.role-row.root .role-symbol { background: #f3ecd9; color: #967128; }
.role-symbol { width: 30px; height: 30px; display: grid; place-items: center; background: #e7f0ea; color: var(--forest); }
.role-copy { min-width: 0; }
.role-copy strong, .role-copy code, .role-copy small { display: block; }
.role-copy strong { display: flex; align-items: center; gap: 5px; font-size: 12px; }
.role-copy strong em { padding: 2px 4px; background: #f1e9d4; color: #8a6b2c; font-size: 7px; font-style: normal; font-weight: 700; }
.role-copy code { margin-top: 3px; color: #587166; font-size: 9px; }
.role-copy small { margin-top: 5px; color: #8b978f; font-size: 9px; line-height: 1.45; }
.role-count { color: #849289; font-size: 8px; line-height: 1.5; text-align: right; white-space: nowrap; }
.permission-groups { max-height: 565px; overflow-y: auto; padding: 0 15px; }
.permission-group { padding: 14px 0; border-bottom: 1px solid #edf1ed; }
.permission-group > header { display: flex; align-items: center; justify-content: space-between; gap: 14px; margin-bottom: 7px; }
.permission-group > header > div { display: flex; align-items: baseline; gap: 8px; }
.permission-group h3 { margin: 0; font-size: 12px; }
.permission-group > header span { color: #8b998f; font-size: 9px; }
.permission-group > header label { display: inline-flex; align-items: center; gap: 5px; color: #64776c; font-size: 10px; cursor: pointer; }
.permission-group > header label.disabled { opacity: .45; cursor: default; }
.permission-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); border-top: 1px solid #edf1ed; border-left: 1px solid #edf1ed; }
.permission-row { min-width: 0; display: grid; grid-template-columns: 17px minmax(0, 1fr); gap: 7px; align-items: start; padding: 10px; border-right: 1px solid #edf1ed; border-bottom: 1px solid #edf1ed; cursor: pointer; }
.permission-row:hover { background: #f8faf8; }
.permission-row.checked { background: #f1f7f3; }
.permission-row.locked { opacity: .62; cursor: default; }
.permission-row input {
  position: absolute;
  width: 1px;
  height: 1px;
  margin: 0;
  padding: 0;
  overflow: hidden;
  opacity: 0;
  clip: rect(0, 0, 0, 0);
  pointer-events: none;
}
.check-mark { width: 16px; height: 16px; display: grid; place-items: center; border: 1px solid #bdcbc2; color: transparent; }
.permission-row.checked .check-mark { border-color: var(--forest); background: var(--forest); color: #fff; }
.permission-row > span:last-child { min-width: 0; }
.permission-row strong, .permission-row small { display: block; }
.permission-row strong { color: #42584b; font-size: 10px; }
.permission-row small { margin-top: 4px; color: #89978e; font-size: 8px; line-height: 1.45; overflow-wrap: anywhere; }
.rbac-actions { min-height: 64px; display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 12px 15px; border-top: 1px solid var(--line); background: #fbfcfb; }
.rbac-actions p { display: flex; align-items: center; gap: 5px; margin: 0; color: #7e8d84; font-size: 9px; }
.rbac-actions .button { min-height: 36px; padding-inline: 12px; font-size: 11px; }
.rbac-action-buttons { display: flex; align-items: center; gap: 6px; }
.rbac-action-buttons .button { min-height: 34px; padding-inline: 9px; font-size: 9px; }
.button.danger { border-color: #d9b5ac; color: #a34d3c; }
.user-list { max-height: 245px; }
.user-row { width: 100%; display: grid; grid-template-columns: 30px minmax(0, 1fr) auto; gap: 9px; align-items: center; padding: 9px 7px; border: 1px solid transparent; background: transparent; text-align: left; cursor: pointer; }
.user-row:hover { background: #f7faf7; }
.user-row.selected { border-color: #bed2c4; background: #eef5f0; }
.user-avatar { width: 30px; height: 30px; display: grid; place-items: center; border-radius: 50%; background: #e6efe8; color: var(--forest); font-size: 11px; font-weight: 700; }
.user-row > span:nth-child(2) { min-width: 0; }
.user-row strong, .user-row small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.user-row strong { font-size: 10px; }
.user-row small { margin-top: 3px; color: #8b998f; font-size: 8px; }
.role-dots { width: 19px; height: 19px; display: grid; place-items: center; border: 1px solid #d8e2da; color: #71857a; font-size: 8px; }
.role-assignment { padding: 14px; border-top: 1px solid var(--line); background: #fbfcfb; }
.assignment-title { display: flex; align-items: center; justify-content: space-between; gap: 9px; margin-bottom: 9px; }
.assignment-title span { overflow: hidden; color: #40554a; font-size: 11px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.assignment-title small { color: #8b998f; font-size: 8px; white-space: nowrap; }
.role-option { display: flex; gap: 8px; align-items: flex-start; padding: 9px 7px; border-top: 1px solid #e7ede8; cursor: pointer; }
.role-option.disabled { opacity: .55; cursor: default; }
.role-option input { margin-top: 2px; accent-color: var(--forest); }
.role-option strong, .role-option small { display: block; }
.role-option strong { font-size: 10px; }
.role-option small { margin-top: 3px; color: #8b998f; font-size: 8px; line-height: 1.45; }
.last-admin-note { display: flex; align-items: flex-start; gap: 5px; margin: 8px 0; color: #987052; font-size: 8px; line-height: 1.5; }
.assignment-save { width: 100%; min-height: 36px; margin-top: 10px; font-size: 11px; }
.rbac-editor-backdrop { position: fixed; z-index: 2200; inset: 0; display: grid; place-items: center; padding: 20px; background: rgba(12,28,21,.58); }
.rbac-editor { width: min(470px, 100%); max-height: calc(100vh - 40px); overflow-y: auto; padding: 20px; border: 1px solid #d5dfd8; background: #fff; box-shadow: 0 24px 60px rgba(0,0,0,.24); }
.rbac-editor header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.rbac-editor h2 { margin: 0; color: var(--ink); font-size: 19px; }
.rbac-editor label { display: flex; flex-direction: column; gap: 6px; margin-top: 10px; color: #5d7065; font-size: 10px; }
.rbac-editor input, .rbac-editor textarea, .rbac-editor select { width: 100%; min-height: 38px; padding: 8px 10px; border: 1px solid #d7e1d9; background: #fbfcfb; font-size: 11px; }
.rbac-editor footer { display: flex; justify-content: end; gap: 7px; margin-top: 16px; }
@media (max-width: 1100px) {
  .rbac-workspace { grid-template-columns: 210px minmax(0, 1fr); }
  .user-panel { grid-column: 1 / -1; }
  .user-list { max-height: 190px; }
}
@media (max-width: 760px) {
  .rbac-summary { grid-template-columns: repeat(2, 1fr); }
  .rbac-summary > div:nth-child(2) { border-right: 0; }
  .rbac-summary > div:nth-child(-n+2) { border-bottom: 1px solid var(--line); }
  .rbac-workspace { grid-template-columns: 1fr; }
  .user-panel { grid-column: auto; }
  .permission-list { grid-template-columns: 1fr; }
  .role-list, .permission-groups { max-height: none; }
  .rbac-actions { align-items: stretch; flex-direction: column; }
  .rbac-actions .button { width: 100%; }
}
</style>
