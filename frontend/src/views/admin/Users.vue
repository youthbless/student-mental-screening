<template>
  <div class="users-page">
    <div class="heading">
      <div><h2>账号管理</h2><p>维护学生、教师和管理员账号及登录权限。</p></div>
      <el-button type="primary" :disabled="busy" @click="openCreate">创建账号</el-button>
    </div>
    <el-card shadow="never">
      <el-form class="filters" :inline="true" @submit.prevent="loadUsers(1)">
        <el-form-item label="搜索">
          <el-input v-model="filters.keyword" placeholder="用户名、姓名或学号" maxlength="50" clearable />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="filters.role" placeholder="全部角色" style="width: 130px">
            <el-option label="全部角色" value="" />
            <el-option v-for="role in roles" :key="role.value" :label="role.label" :value="role.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.enabled" placeholder="全部状态" style="width: 120px">
            <el-option label="全部状态" value="" />
            <el-option label="启用" :value="true" /><el-option label="停用" :value="false" />
          </el-select>
        </el-form-item>
        <el-form-item><el-button native-type="submit" :loading="loading">查询</el-button></el-form-item>
      </el-form>
      <el-alert v-if="loadError" title="列表加载失败，请重新查询。下方可能仍是上次加载的结果。" type="error" :closable="false" show-icon />
      <el-table v-loading="loading" :data="users" row-key="id" empty-text="暂无符合条件的账号">
        <el-table-column prop="username" label="用户名" min-width="130" />
        <el-table-column prop="realName" label="姓名" min-width="130" />
        <el-table-column prop="studentNo" label="学号" min-width="120" />
        <el-table-column label="角色" width="90"><template #default="{ row }">{{ roleLabel(row.role) }}</template></el-table-column>
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag></template></el-table-column>
        <el-table-column prop="createdAt" label="创建时间" min-width="170" />
        <el-table-column label="操作" min-width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="busy" @click="openRole(row)">分配角色</el-button>
            <el-button link type="primary" :disabled="busy" @click="openReset(row)">重置密码</el-button>
            <el-button link :type="row.enabled ? 'danger' : 'success'" :disabled="busy" @click="toggleStatus(row)">{{ row.enabled ? '停用' : '启用' }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page" @current-change="loadUsers" />
    </el-card>

    <el-dialog v-model="createVisible" title="创建账号" width="480px" :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving" @closed="createForm.password = ''">
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-position="top" @submit.prevent="submitCreate">
        <el-form-item label="用户名" prop="username"><el-input v-model.trim="createForm.username" maxlength="50" autocomplete="off" /></el-form-item>
        <el-form-item label="姓名" prop="realName"><el-input v-model.trim="createForm.realName" maxlength="50" /></el-form-item>
        <el-form-item label="角色" prop="role"><el-select v-model="createForm.role"><el-option v-for="role in roles" :key="role.value" :label="role.label" :value="role.value" /></el-select></el-form-item>
        <el-form-item v-if="createForm.role === 'STUDENT'" label="学号" prop="studentNo"><el-input v-model.trim="createForm.studentNo" maxlength="50" /></el-form-item>
        <el-form-item label="联系方式（选填）"><el-input v-model.trim="createForm.phone" maxlength="20" /></el-form-item>
        <el-form-item label="初始密码" prop="password"><el-input v-model="createForm.password" type="password" show-password maxlength="64" autocomplete="new-password" placeholder="8–64 个字符" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="createVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="submitCreate">创建</el-button></template>
    </el-dialog>

    <el-dialog v-model="roleVisible" title="分配角色" width="440px" :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
      <p>账号：{{ selectedUser?.username }}</p>
      <el-alert title="角色变更后，该账号已有登录将失效，需重新登录。" type="warning" :closable="false" />
      <el-form ref="roleRef" :model="roleForm" :rules="roleRules" label-position="top" class="dialog-form">
        <el-form-item label="角色" prop="role"><el-select v-model="roleForm.role"><el-option v-for="role in roles" :key="role.value" :label="role.label" :value="role.value" /></el-select></el-form-item>
        <el-form-item v-if="roleForm.role === 'STUDENT'" label="学号" prop="studentNo"><el-input v-model.trim="roleForm.studentNo" :disabled="!!selectedUser?.studentNo" maxlength="50" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="roleVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="submitRole">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="resetVisible" title="重置密码" width="440px" :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving" @closed="clearReset">
      <p>账号：{{ selectedUser?.username }}</p>
      <el-alert title="重置后，已有登录将失效，需使用新密码登录。" type="warning" :closable="false" />
      <el-form ref="resetRef" :model="resetForm" :rules="resetRules" label-position="top" class="dialog-form" @submit.prevent="submitReset">
        <el-form-item label="新密码" prop="password"><el-input v-model="resetForm.password" type="password" show-password maxlength="64" autocomplete="new-password" /></el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword"><el-input v-model="resetForm.confirmPassword" type="password" show-password maxlength="64" autocomplete="new-password" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="resetVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="submitReset">确认重置</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminUsers, createAdminUser, setAdminUserRole, setAdminUserStatus, resetAdminUserPassword } from '@/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()
const roles = [{ value: 'STUDENT', label: '学生' }, { value: 'COUNSELOR', label: '教师' }, { value: 'ADMIN', label: '管理员' }]
const roleLabel = (role) => roles.find((item) => item.value === role)?.label || role
const filters = reactive({ keyword: '', role: '', enabled: '' })
const users = ref([]), total = ref(0), page = ref(1), loading = ref(false), loadError = ref(false)
const saving = ref(false), changingStatus = ref(null)
const busy = computed(() => saving.value || changingStatus.value !== null)
const createVisible = ref(false), roleVisible = ref(false), resetVisible = ref(false)
const createRef = ref(), roleRef = ref(), resetRef = ref(), selectedUser = ref(null)
const emptyCreate = () => ({ username: '', realName: '', password: '', role: 'STUDENT', studentNo: '', phone: '' })
const createForm = reactive(emptyCreate())
const roleForm = reactive({ role: '', studentNo: '' })
const resetForm = reactive({ password: '', confirmPassword: '' })
const required = (message) => ({ required: true, message, trigger: 'blur' })
const passwordRule = {
  required: true,
  validator: (_rule, value, callback) => callback(value?.length >= 8 && value.length <= 64 && new TextEncoder().encode(value).length <= 72
    ? undefined : new Error('密码须为 8–64 个字符，UTF-8 编码不超过 72 字节')), trigger: 'blur'
}
const createRules = { username: [required('请输入用户名')], realName: [required('请输入姓名')], role: [required('请选择角色')], studentNo: [required('请输入学号')], password: [passwordRule] }
const roleRules = { role: [required('请选择角色')], studentNo: [required('请输入学号')] }
const resetRules = { password: [passwordRule], confirmPassword: [{ validator: (_rule, value, callback) => callback(value === resetForm.password && value ? undefined : new Error('两次密码不一致')), trigger: 'blur' }] }
let loadSequence = 0

async function loadUsers(nextPage = 1) {
  const sequence = ++loadSequence
  loading.value = true
  loadError.value = false
  try {
    const data = await getAdminUsers({ page: nextPage, size: 10, keyword: filters.keyword || undefined,
      role: filters.role || undefined, enabled: filters.enabled === '' ? undefined : filters.enabled })
    if (sequence !== loadSequence) return
    users.value = data.records || []
    total.value = data.total
    page.value = data.current
  } catch {
    if (sequence === loadSequence) loadError.value = true
  } finally {
    if (sequence === loadSequence) loading.value = false
  }
}

function openCreate() {
  Object.assign(createForm, emptyCreate())
  createRef.value?.clearValidate()
  createVisible.value = true
}
function openRole(user) {
  selectedUser.value = user
  Object.assign(roleForm, { role: user.role, studentNo: user.studentNo || '' })
  roleRef.value?.clearValidate()
  roleVisible.value = true
}
function clearReset() { resetForm.password = ''; resetForm.confirmPassword = '' }
function openReset(user) {
  selectedUser.value = user
  clearReset()
  resetRef.value?.clearValidate()
  resetVisible.value = true
}
async function validate(formRef) {
  try { return formRef ? await formRef.validate() : false } catch { return false }
}
async function beginSave(formRef) {
  if (busy.value || !await validate(formRef) || busy.value) return false
  saving.value = true
  return true
}
async function refreshAfterChange(id) {
  if (id === userStore.user?.id) {
    userStore.clearSession()
    await router.replace('/login')
    return
  }
  await loadUsers(page.value)
  if (users.value.length === 0 && page.value > 1 && !loadError.value) await loadUsers(page.value - 1)
}
async function submitCreate() {
  if (!await beginSave(createRef.value)) return
  try {
    await createAdminUser({ ...createForm, studentNo: createForm.role === 'STUDENT' ? createForm.studentNo : undefined })
    createVisible.value = false
    createForm.password = ''
    ElMessage.success('账号已创建')
    await loadUsers(1)
  } catch { /* API 拦截器提示错误，保留表单以便修正。 */ }
  finally { saving.value = false }
}
async function submitRole() {
  if (!await beginSave(roleRef.value)) return
  const target = selectedUser.value
  const changed = target.role !== roleForm.role || (!target.studentNo && roleForm.role === 'STUDENT')
  try {
    await setAdminUserRole(target.id, { ...roleForm })
    roleVisible.value = false
    ElMessage.success(changed ? '角色已更新，该账号需重新登录' : '角色未变化')
    if (changed) await refreshAfterChange(target.id)
  } catch { /* 保留对话框和输入。 */ }
  finally { saving.value = false }
}
async function submitReset() {
  if (!await beginSave(resetRef.value)) return
  try {
    await resetAdminUserPassword(selectedUser.value.id, resetForm.password)
    resetVisible.value = false
    clearReset()
    ElMessage.success('密码已重置，该账号需重新登录')
    await refreshAfterChange(selectedUser.value.id)
  } catch { /* 保留对话框和输入。 */ }
  finally { saving.value = false }
}
async function toggleStatus(user) {
  if (busy.value) return
  changingStatus.value = user.id
  try {
    await ElMessageBox.confirm(user.enabled ? `停用账号“${user.username}”？该账号将无法登录，已有登录也会失效。` : `启用账号“${user.username}”？`, '确认账号状态', { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' })
    await setAdminUserStatus(user.id, !user.enabled)
    ElMessage.success(user.enabled ? '账号已停用' : '账号已启用')
    await refreshAfterChange(user.id)
  } catch { /* 用户取消或接口失败时保留原状态。 */ }
  finally { changingStatus.value = null }
}
onMounted(() => loadUsers(1))
</script>

<style scoped>
.users-page { max-width: 1440px; margin: 0 auto; }
.heading { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 20px; }
h2 { margin: 0 0 8px; font-size: 22px; color: #303133; }
p { color: #606266; line-height: 1.7; margin: 0 0 16px; }
.heading p { margin-bottom: 0; }
.filters { display: flex; flex-wrap: wrap; gap: 0 12px; }
.filters :deep(.el-form-item) { margin-right: 0; }
.pagination { margin-top: 20px; justify-content: flex-end; }
.dialog-form { margin-top: 20px; }
</style>
