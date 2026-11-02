import request from '@/utils/request'

// 认证
export const login = (data) => request.post('/auth/login', data)
export const register = (data) => request.post('/auth/register', data)
export const getRegistrationStatus = () => request.get('/auth/registration')
export const getMe = () => request.get('/auth/me')
export const logout = () => request.post('/auth/logout')

// 知情同意
export const getConsent = () => request.get('/consent/latest')
export const agreeConsent = () => request.post('/consent/agree')
export const withdrawConsent = () => request.post('/consent/withdraw')

// 量表
export const getScaleQuestions = (type) => request.get(`/scale/questions/${type}`)
export const submitScale = (data) => request.post('/scale/submit', data)
export const getScreeningBatch = (batchId) => request.get(`/scale/batch/${batchId}`)

// 教师发布任务；学生只能读取发布名单内自己的固定轮次。
export const getTeacherTasks = (params) => request.get('/teacher/tasks', { params })
export const getTeacherTaskResults = (id, params) => request.get(`/teacher/tasks/${id}/results`, { params })
export const getTeacherTaskStatistics = (id) => request.get(`/teacher/tasks/${id}/statistics`)
export const publishScreeningTask = (data) => request.post('/teacher/tasks', data)
export const getStudentTasks = (params) => request.get('/student/tasks', { params })
export const getStudentTask = (id) => request.get(`/student/tasks/${id}`)
export const getScreeningIntake = (id) => request.get(`/student/tasks/${id}/intake`)
export const saveScreeningIntake = (id, data) => request.put(`/student/tasks/${id}/intake`, data)
export const setScreeningSharing = (id, shareSummary) => request.put(`/student/tasks/${id}/sharing`, { shareSummary })

// 报告
export const getAssessments = (page = 1, size = 10) => request.get('/assessment/list', { params: { page, size } })
export const getLatestAssessment = () => request.get('/assessment/latest')
export const getAssessment = (id) => request.get(`/assessment/${id}`)

// 共情对话
export const sendChat = (data) => request.post('/chat/send', data)
export const getChatHistory = (page, size, beforeId) => request.get('/chat/history', { params: { page, size, beforeId } })
export const clearChatHistory = () => request.delete('/chat/history')

// 学生知识查询（S05）
export const searchKnowledge = (keyword, limit = 10) => request.get('/knowledge/search', { params: { keyword, limit } })
export const askKnowledge = (content) => request.post('/knowledge/ask', { content })

// 教师历史记录统计（仅 /teacher/dashboard）
export const getDashboard = () => request.get('/dashboard/overview')

// 教师预警与复核（仅 /teacher/risks）
export const getRiskList = (status) => request.get('/risk/list', { params: { status } })
export const getRiskPage = (params) => request.get('/risk/page', { params })
export const getRiskEvidence = (id) => request.get(`/risk/${id}/evidence`)
export const reviewRisk = (id, data) => request.post(`/risk/${id}/review`, data)

// 账号管理（仅管理员）
export const getAdminUsers = (params) => request.get('/admin/users', { params })
export const createAdminUser = (data) => request.post('/admin/users', data)
export const setAdminUserStatus = (id, enabled) => request.put(`/admin/users/${id}/status`, { enabled })
export const setAdminUserRole = (id, data) => request.put(`/admin/users/${id}/role`, data)
export const resetAdminUserPassword = (id, password) => request.post(`/admin/users/${id}/password`, { password })

// 班级与师生关系（仅管理员）
export const getAdminClasses = (params) => request.get('/admin/classes', { params })
export const createAdminClass = (data) => request.post('/admin/classes', data)
export const updateAdminClass = (id, data) => request.put(`/admin/classes/${id}`, data)
export const deleteAdminClass = (id) => request.delete(`/admin/classes/${id}`)
export const getClassStudents = (id, params) => request.get(`/admin/classes/${id}/students`, { params })
export const getClassCandidates = (params) => request.get('/admin/classes/students', { params })
export const assignClassStudent = (id, studentId, expectedClassId) => request.put(`/admin/classes/${id}/students/${studentId}`, { expectedClassId })
export const removeClassStudent = (id, studentId) => request.delete(`/admin/classes/${id}/students/${studentId}`)

// 教师当前负责的班级与最小学生名单
export const getTeacherClasses = (params) => request.get('/teacher/classes', { params })
export const getTeacherStudents = (id, params) => request.get(`/teacher/classes/${id}/students`, { params })

// 心理知识内容（A03，仅管理员；学生知识查询留待 S05）
export const getAdminKnowledge = (params) => request.get('/admin/knowledge', { params })
export const getAdminKnowledgeDetail = (id) => request.get(`/admin/knowledge/${id}`)
export const createAdminKnowledge = (data) => request.post('/admin/knowledge', data)
export const updateAdminKnowledge = (id, data) => request.put(`/admin/knowledge/${id}`, data)
export const recordKnowledgeReview = (id, data) => request.post(`/admin/knowledge/${id}/review`, data)
export const setKnowledgeStatus = (id, data) => request.put(`/admin/knowledge/${id}/status`, data)
export const getKnowledgeVersions = (id, params) => request.get(`/admin/knowledge/${id}/versions`, { params })

// 求助资源：学生只读入口不依赖筛查同意。
export const getAdminResources = (params) => request.get('/admin/resources', { params })
export const getAdminResource = (id) => request.get(`/admin/resources/${id}`)
export const createAdminResource = (data) => request.post('/admin/resources', data)
export const updateAdminResource = (id, data) => request.put(`/admin/resources/${id}`, data)
export const setResourceStatus = (id, data) => request.put(`/admin/resources/${id}/status`, data)
export const getStudentResources = (params) => request.get('/student/resources', { params })

// 管理员只读日志，不开放原始详情、教师筛查日志或 IP。
export const getAdminAuditLogs = (params) => request.get('/admin/audit-logs', { params })
export const getAdminAuditActions = () => request.get('/admin/audit-logs/actions')
