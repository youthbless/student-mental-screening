import request from '@/utils/request'

// 认证
export const login = (data) => request.post('/auth/login', data)
export const register = (data) => request.post('/auth/register', data)
export const getMe = () => request.get('/auth/me')

// 知情同意
export const getConsent = () => request.get('/consent/latest')
export const agreeConsent = () => request.post('/consent/agree')

// 量表
 export const getScaleQuestions = (type) => request.get(`/scale/questions/${type}`)
export const submitScale = (data) => request.post('/scale/submit', data)

// 报告
export const getAssessments = () => request.get('/assessment/list')
export const getLatestAssessment = () => request.get('/assessment/latest')

// 共情对话
export const sendChat = (data) => request.post('/chat/send', data)
export const getChatHistory = (page, size) => request.get('/chat/history', { params: { page, size } })
export const clearChatHistory = () => request.delete('/chat/history')

// 管理看板
export const getDashboard = () => request.get('/dashboard/overview')

// 风险处置
export const getRiskList = (status) => request.get('/risk/list', { params: { status } })
 export const reviewRisk = (id, data) => request.post(`/risk/${id}/review`, data)
