import test from 'node:test'
import assert from 'node:assert/strict'
import vm from 'node:vm'
import { readFile } from 'node:fs/promises'
import { webcrypto } from 'node:crypto'
import { parse, compileScript } from '@vue/compiler-sfc'
import * as vue from 'vue'
import * as screening from '../src/utils/screening.js'
import * as sourceUrl from '../src/utils/sourceUrl.js'
import { createPinia, defineStore } from 'pinia'

test('HTTP 错误状态展示后端消息，401 触发会话清理，网络故障仍提示网络异常', async () => {
  const messages = []
  let unauthorized = 0
  let cachedUser = { id: 7 }
  let onRequest
  let onError
  const client = { interceptors: { request: { use(handler) { onRequest = handler } }, response: { use(_ok, error) { onError = error } } } }
  const context = vm.createContext({ sessionStorage: storage() })
  const source = await readFile(new URL('../src/utils/request.js', import.meta.url), 'utf8')
  const module = new vm.SourceTextModule(source, { context })
  await module.link((name) => {
    const exports = name === 'axios' ? { default: { create: () => client } }
      : name === 'element-plus' ? { ElMessage: { error: (message) => messages.push(message) } }
        : name === '@/utils/authSession' ? { getCachedUser: () => cachedUser, handleUnauthorized: () => { unauthorized++ } }
          : {}
    return new vm.SyntheticModule(Object.keys(exports), function () {
      for (const [key, value] of Object.entries(exports)) this.setExport(key, value)
    }, { context })
  })
  await module.evaluate()
  assert.equal((await onRequest({ url: '/chat/send', headers: {} })).headers['X-SMS-User-Id'], '7')
  await assert.rejects(onError({ response: { status: 503 } }))
  await assert.rejects(onError({}))
  assert.deepEqual(messages, ['服务暂不可用，请稍后重试', '网络异常，请稍后重试'])
  await assert.rejects(onError({ response: { status: 401, data: { code: 401, message: '未登录或登录已过期' } } }))
  assert.equal(unauthorized, 1, 'HTTP 401 应触发会话清理')
  assert.equal(messages[2], '未登录或登录已过期', 'HTTP 401 应展示后端消息')
  await assert.rejects(onError({ response: { status: 400, data: { code: 400, message: '页码须大于 0，每页 1–50 条' } } }))
  assert.equal(unauthorized, 1, 'HTTP 400 不应触发登出')
  assert.equal(messages[3], '页码须大于 0，每页 1–50 条', '业务校验消息应原样展示')
  const conflict = { message: 'Request failed with status code 409', response: { status: 409, data: { message: '资源或启用状态已变化，请保留草稿并重新读取核对' } } }
  await assert.rejects(onError(conflict), error => error === conflict && error.message === '资源或启用状态已变化，请保留草稿并重新读取核对')
  assert.equal(messages[4], conflict.message)
  const network = { message: 'Network Error' }
  await assert.rejects(onError(network), error => error === network && error.message === '网络异常，请稍后重试')
  assert.equal(messages[5], network.message)

  cachedUser = null
  await assert.rejects(onRequest({ url: '/chat/send', headers: {} }), /登录状态已变更/)
  assert.equal(unauthorized, 2, '失效页面的业务请求应再次清理会话并跳转登录')
  for (const url of ['/auth/login', '/auth/register', '/auth/registration', '/auth/me']) {
    const config = await onRequest({ url, headers: {} })
    assert.equal(config.headers['X-SMS-User-Id'], undefined)
  }
  assert.equal(unauthorized, 2, '公开接口和身份引导请求不应被会话门拦截')
})

function storage(initial = {}) {
  const items = new Map(Object.entries(initial))
  return {
    getItem: (key) => items.get(key) ?? null,
    setItem: (key, value) => items.set(key, String(value)),
    removeItem: (key) => items.delete(key)
  }
}

function deferred() {
  let resolve, reject
  const promise = new Promise((ok, fail) => { resolve = ok; reject = fail })
  return { promise, resolve, reject }
}

// 执行组件的真实 script setup，只替换 HTTP 和路由边界，不需要浏览器或新增测试依赖。
async function loadScript(path, options = {}) {
  const file = new URL('../src/' + path, import.meta.url)
  const original = await readFile(file, 'utf8')
  const source = path.endsWith('.vue') ? compileScript(parse(original).descriptor, { id: path }).content : original
  const mounted = []
  const unmounted = []
  const navigations = []
  const sessionStorage = options.storage ?? storage()
  const apiNames = ['login', 'register', 'getRegistrationStatus', 'logout', 'getMe', 'getConsent', 'agreeConsent', 'withdrawConsent',
    'getAssessments', 'getLatestAssessment', 'getAssessment', 'getScaleQuestions', 'submitScale',
    'getScreeningBatch', 'getChatHistory', 'sendChat', 'clearChatHistory', 'askKnowledge', 'searchKnowledge',
    'getAdminUsers', 'createAdminUser', 'setAdminUserRole', 'setAdminUserStatus', 'resetAdminUserPassword',
    'getAdminClasses', 'createAdminClass', 'updateAdminClass', 'deleteAdminClass', 'getClassStudents',
    'getClassCandidates', 'assignClassStudent', 'removeClassStudent', 'getTeacherClasses', 'getTeacherStudents',
    'getRiskList', 'getRiskPage', 'getRiskEvidence', 'reviewRisk', 'getDashboard', 'getTeacherTasks', 'getTeacherTaskResults', 'getTeacherTaskStatistics', 'publishScreeningTask', 'getStudentTasks', 'getStudentTask', 'getScreeningIntake', 'saveScreeningIntake', 'setScreeningSharing',
    'getAdminKnowledge', 'getAdminKnowledgeDetail', 'createAdminKnowledge', 'updateAdminKnowledge', 'recordKnowledgeReview', 'setKnowledgeStatus', 'getKnowledgeVersions',
    'getAdminResources', 'getAdminResource', 'createAdminResource', 'updateAdminResource', 'setResourceStatus', 'getStudentResources',
    'getAdminAuditLogs', 'getAdminAuditActions']
  const api = Object.fromEntries(apiNames.map((name) => [name, async () => { throw new Error('未配置的 API: ' + name) }]))
  Object.assign(api, options.api)
  const router = { push: async (path) => navigations.push(path), replace: async (path) => navigations.push(path) }
  router.beforeEach = (callback) => { router.guard = callback }
  let cachedUser = null
  const authSessionStub = {
    getCachedUser: () => cachedUser,
    setCachedUser: (user) => { cachedUser = user },
    clearAuthCache: options.clearAuthCache ?? (() => { cachedUser = null }),
    notifySessionChange: options.notifySessionChange ?? (() => {}),
    setLoginRedirect() {},
    handleUnauthorized: () => { cachedUser = null }
  }
  const modules = {
    vue: { ...vue, onMounted: (callback) => mounted.push(callback), onBeforeUnmount: (callback) => unmounted.push(callback) },
    'vue-router': { useRouter: () => router, useRoute: () => options.route ?? { path: '/student/tasks/42/scale', params: { taskId: '42' } },
      createRouter: (config) => { router.routes = config.routes; return router }, createWebHistory: () => ({}) },
    '@element-plus/icons-vue': { Refresh: {}, User: {}, Lock: {}, UserFilled: {}, Postcard: {} },
    echarts: { init: () => ({ setOption() {}, dispose() {}, resize() {} }) },
    '@/api': api,
    '@/utils/screening': screening,
    '@/utils/sourceUrl': sourceUrl,
    '@/utils/authSession': authSessionStub,
    '@/store/user': { useUserStore: () => options.userStore ?? { role: 'STUDENT', hydrate() {} } },
    pinia: { defineStore },
    'element-plus': {
      ElMessage: { success() {}, warning() {}, error() {} },
      ElMessageBox: { confirm: options.confirm ?? (async () => {}), close: options.closeMessageBox ?? (() => {}) }
    }
  }
  const context = vm.createContext({ console, sessionStorage, crypto: webcrypto, Date, TextEncoder, URL,
    BroadcastChannel: options.BroadcastChannel,
    window: { addEventListener() {}, removeEventListener() {} } })
  const module = new vm.SourceTextModule(source, { context, identifier: file.href })
  const cache = new Map()
  await module.link((name) => {
    if (cache.has(name)) return cache.get(name)
    const values = modules[name]
    if (!values) throw new Error('未配置的模块: ' + name)
    const synthetic = new vm.SyntheticModule(Object.keys(values), function () {
      for (const [key, value] of Object.entries(values)) this.setExport(key, value)
    }, { context })
    cache.set(name, synthetic)
    return synthetic
  })
  await module.evaluate()
  const bindings = path.endsWith('.vue') ? module.namespace.default.setup({}, { expose() {} }) : module.namespace
  return { bindings, navigations, storage: sessionStorage, mount: async () => Promise.all(mounted.map((callback) => callback())),
    unmount: () => unmounted.forEach((callback) => callback()) }
}

test('日志查询清除旧行，失败后不继续显示旧摘要',async()=>{
  const pending=deferred(),{bindings:ui}=await loadScript('views/admin/AuditLogs.vue',{api:{getAdminAuditLogs:()=>pending.promise}})
  ui.logs.value=[{id:1}];ui.total.value=1;const read=ui.loadLogs();assert.equal(ui.logs.value.length,0);assert.equal(ui.total.value,0)
  pending.reject(new Error('测试故障'));await read;assert.equal(ui.queryError.value,'测试故障');assert.equal(ui.logs.value.length,0);assert.equal(ui.loading.value,false)
})

test('日志筛选保留大整数 ID 字符串，拒绝非法 ID 和反向日期',async()=>{
  const sent=[],{bindings:ui}=await loadScript('views/admin/AuditLogs.vue',{api:{getAdminAuditLogs:async p=>{sent.push(p);return {records:[],total:0,current:1}}}})
  ui.filters.operatorId='9223372036854775807';ui.filters.operatorKeyword='  虚构  ';await ui.loadLogs()
  assert.equal(sent[0].operatorId,'9223372036854775807');assert.equal(sent[0].operatorKeyword,'虚构')
  for(const id of ['0','-1','1.5','9223372036854775808','1e3']){ui.filters.operatorId=id;await ui.loadLogs();assert.match(ui.queryError.value,/ID/)}
  ui.filters.operatorId='';ui.filters.startDate='2026-10-24';ui.filters.endDate='2026-10-23';await ui.loadLogs();assert.match(ui.queryError.value,/开始日期/);assert.equal(sent.length,1)
})

test('日志翻页迟到响应及卸载后的响应不能回填',async()=>{
  const first=deferred(),second=deferred(),h=await loadScript('views/admin/AuditLogs.vue',{api:{getAdminAuditLogs:p=>p.page===1?first.promise:second.promise}}),ui=h.bindings
  const a=ui.loadLogs(1),b=ui.loadLogs(2);second.resolve({records:[{id:2}],total:15,current:2});await b;first.resolve({records:[{id:1}],total:15,current:1});await a
  assert.equal(ui.logs.value[0].id,2);assert.equal(ui.page.value,2)
  const late=deferred(),other=await loadScript('views/admin/AuditLogs.vue',{api:{getAdminAuditLogs:()=>late.promise}});const read=other.bindings.loadLogs();other.unmount()
  late.resolve({records:[{id:3}],total:1,current:1});await read;assert.equal(other.bindings.logs.value.length,0)
})

test('日志类型加载失败不阻断列表，可独立重试',async()=>{
  let fails=true;const h=await loadScript('views/admin/AuditLogs.vue',{api:{getAdminAuditActions:async()=>{if(fails)throw new Error('故障');return ['用户登录']},getAdminAuditLogs:async()=>({records:[{id:2}],total:1,current:1})}})
  await h.mount();assert.equal(h.bindings.actionsError.value,true);assert.equal(h.bindings.logs.value[0].id,2)
  fails=false;await h.bindings.loadActions();assert.equal(h.bindings.actionsError.value,false);assert.equal(h.bindings.actions.value[0],'用户登录')
})

test('日志重置回到第一页，末页消失回退到有效页',async()=>{
  const sent=[],{bindings:ui}=await loadScript('views/admin/AuditLogs.vue',{api:{getAdminAuditLogs:async p=>{sent.push(p);return {records:[],total:0,current:p.page}}}})
  await ui.loadLogs(3);assert.equal(sent.map(p=>p.page).join(','),'3,1');assert.equal(ui.page.value,1)
  ui.filters.action='用户登录';ui.filters.operatorId='7';await ui.resetFilters();assert.equal(ui.filters.action,'');assert.equal(sent.at(-1).operatorId,undefined);assert.equal(sent.at(-1).page,1)
})

test('日志显示区分未知和已不存在身份，不显示原始详情或 IP',async()=>{
  const {bindings:ui}=await loadScript('views/admin/AuditLogs.vue')
  assert.equal(ui.operatorText({userId:null,operatorExists:false}),'操作者未记录');assert.equal(ui.operatorText({userId:9,operatorExists:false}),'账号已不存在')
  assert.match(ui.operatorText({userId:1,operatorExists:true,operatorUsername:'admin',operatorRealName:'虚构管理员'}),/虚构管理员/)
  assert.equal(ui.summaryText({targetType:'RESOURCE',targetId:'7',revision:'2',enabled:false,detail:'PRIVATE',ip:'PRIVATE'}),'资源 ID：7；修订号：2；停用')
  assert.match(ui.summaryText({targetType:'AUTH',detail:'PRIVATE'}),/认证记录/);assert.match(ui.summaryText({targetType:'CLASS',targetId:null}),/未提供/)
  const source=await readFile(new URL('../src/views/admin/AuditLogs.vue',import.meta.url),'utf8');assert.equal(source.includes('v-html'),false);assert.equal(source.includes('row.detail'),false);assert.equal(source.includes('row.ip'),false)
})

test('求助目录刷新先清除旧联系方式，失败时不显示旧资源或空目录',async()=>{
  const pending=deferred(),{bindings:ui}=await loadScript('views/student/Crisis.vue',{api:{getStudentResources:()=>pending.promise}})
  ui.resources.value=[{id:1,contact:'旧渠道'}];const request=ui.loadResources();assert.equal(ui.resources.value.length,0)
  pending.reject(new Error('失败'));await request;assert.equal(ui.loadError.value,true);assert.equal(ui.resources.value.length,0);assert.equal(ui.loading.value,false)
})

test('求助目录翻页迟到响应及卸载后响应不能回填',async()=>{
  const first=deferred(),second=deferred(),h=await loadScript('views/student/Crisis.vue',{api:{getStudentResources:p=>p.page===1?first.promise:second.promise}}),ui=h.bindings
  const a=ui.loadResources(1),b=ui.loadResources(2);second.resolve({records:[{id:2}],total:12,current:2});await b;first.resolve({records:[{id:1}],total:12,current:1});await a
  assert.equal(ui.resources.value[0].id,2);assert.equal(ui.page.value,2)
  const late=deferred(),other=await loadScript('views/student/Crisis.vue',{api:{getStudentResources:()=>late.promise}})
  const read=other.bindings.loadResources();other.unmount();late.resolve({records:[{id:3}],total:1,current:1});await read;assert.equal(other.bindings.resources.value.length,0)
})

test('空目录与错误分开，停用后末页消失会回到有效页，固定紧急提示独立存在',async()=>{
  const sent=[],{bindings:ui}=await loadScript('views/student/Crisis.vue',{api:{getStudentResources:async p=>{sent.push(p.page);return {records:[],total:0,current:p.page}}}})
  await ui.loadResources(2);assert.equal(sent.join(','),'2,1');assert.equal(ui.page.value,1);assert.equal(ui.loadError.value,false)
  const source=await readFile(new URL('../src/views/student/Crisis.vue',import.meta.url),'utf8')
  assert.match(source,/title="紧急情况"/);assert.equal(source.includes('v-html'),false);assert.equal(source.includes('const resources = ['),false)
})

test('管理员切换资源详情或关闭后旧响应不覆盖当前资源',async()=>{
  const first=deferred(),second=deferred(),{bindings:ui}=await loadScript('views/admin/Resources.vue',{api:{getAdminResource:id=>id===1?first.promise:second.promise}})
  const a=ui.openDetail(1),b=ui.openDetail(2);second.resolve({id:2,revision:8});await b;first.resolve({id:1,revision:2});await a;assert.equal(ui.detail.value.id,2)
  ui.closeDetail();assert.equal(ui.detail.value,null)
})

test('资源编辑冲突保留草稿和打开时修订号，不自动启用',async()=>{
  let sent;const {bindings:ui}=await loadScript('views/admin/Resources.vue',{api:{updateAdminResource:async(id,body)=>{sent=body;throw new Error('资源已变化')}}})
  ui.detail.value={id:4,revision:6,resourceName:'资源',contact:'原渠道',description:'说明'};ui.openEdit();ui.form.contact='草稿渠道';ui.editorRef.value={validate:async()=>true}
  await ui.saveResource();assert.equal(sent.expectedRevision,6);assert.equal(ui.form.contact,'草稿渠道');assert.equal(ui.editorVisible.value,true);assert.match(ui.editorError.value,/资源已变化/)
})

test('资源启用需核对确认，版本冲突保留依据和原版本',async()=>{
  let calls=0,sent;const {bindings:ui}=await loadScript('views/admin/Resources.vue',{api:{setResourceStatus:async(id,body)=>{calls++;sent=body;throw new Error('版本冲突')}}})
  ui.detail.value={id:4,revision:5,enabled:false};ui.openEnable();ui.enableRef.value={validate:async()=>true};ui.enableForm.verificationBasis='虚构核对依据';ui.enableForm.verifiedOn='2026-10-23'
  await ui.enableResource();assert.equal(calls,0);ui.enableConfirmed.value=true;await ui.enableResource()
  assert.equal(sent.expectedRevision,5);assert.equal(sent.enabled,true);assert.equal(ui.enableForm.verificationBasis,'虚构核对依据');assert.equal(ui.enableVisible.value,true);assert.match(ui.enableError.value,/版本冲突/)
})

test('保存资源时禁止重复提交，成功采用服务端停用状态',async()=>{
  let calls=0;const pending=deferred(),{bindings:ui}=await loadScript('views/admin/Resources.vue',{api:{createAdminResource:()=>{calls++;return pending.promise},getAdminResources:async()=>({records:[],total:0,current:1})}})
  ui.openCreate();ui.editorRef.value={validate:async()=>true};const first=ui.saveResource();await Promise.resolve();await ui.saveResource()
  pending.resolve({id:5,revision:0,enabled:false});await first;assert.equal(calls,1);assert.equal(ui.detail.value.enabled,false);assert.equal(ui.editorVisible.value,false)
})

test('取消停用不调用接口，再次启用必须重新输入核对依据',async()=>{
  let calls=0;const {bindings:ui}=await loadScript('views/admin/Resources.vue',{confirm:async()=>{throw 'cancel'},api:{setResourceStatus:async()=>{calls++}}})
  ui.detail.value={id:4,revision:5,enabled:true};await ui.disableResource();assert.equal(calls,0);assert.equal(ui.detail.value.enabled,true)
  ui.detail.value.enabled=false;ui.enableForm.verificationBasis='上次依据';ui.enableForm.verifiedOn='2026-10-22';ui.enableConfirmed.value=true;ui.openEnable()
  assert.equal(ui.enableForm.verificationBasis,'');assert.equal(ui.enableForm.verifiedOn,'');assert.equal(ui.enableConfirmed.value,false)
})

test('知识详情切换或关闭后迟到响应不回填旧版本',async()=>{
  const one=deferred(),two=deferred()
  const {bindings:ui}=await loadScript('views/admin/Knowledge.vue',{api:{getAdminKnowledgeDetail:id=>id===1?one.promise:two.promise}})
  const first=ui.openDetail(1),second=ui.openDetail(2);two.resolve({id:2,revision:5});await second
  one.resolve({id:1,revision:1});await first;assert.equal(ui.detail.value.id,2)
  const late=deferred(),h=await loadScript('views/admin/Knowledge.vue',{api:{getAdminKnowledgeDetail:()=>late.promise}})
  const read=h.bindings.openDetail(3);h.bindings.closeDetail();late.resolve({id:3});await read;assert.equal(h.bindings.detail.value,null)
})

test('知识编辑冲突保留草稿和原修订号，不自动重试覆盖',async()=>{
  const sent=[]
  const {bindings:ui}=await loadScript('views/admin/Knowledge.vue',{api:{updateAdminKnowledge:async(id,body)=>{sent.push(body);throw new Error('版本冲突')}}})
  ui.detail.value={id:7,revision:3,title:'原文'};ui.openEdit();ui.form.title='修改草稿';ui.editorRef.value={validate:async()=>true}
  await ui.saveContent();assert.equal(ui.form.title,'修改草稿');assert.equal(ui.editorVisible.value,true);assert.equal(sent[0].expectedRevision,3)
  assert.match(ui.editorError.value,/版本冲突/);assert.equal(ui.busy.value,false)
})

test('知识保存期间不重复提交，成功采用服务端停用的新版本',async()=>{
  const pending=deferred();let calls=0
  const {bindings:ui}=await loadScript('views/admin/Knowledge.vue',{api:{createAdminKnowledge:()=>{calls++;return pending.promise},getAdminKnowledge:async()=>({records:[],total:0,current:1})}})
  ui.openCreate();ui.editorRef.value={validate:async()=>true};const first=ui.saveContent();await Promise.resolve();await ui.saveContent()
  pending.resolve({id:9,currentVersion:1,revision:0,enabled:false});await first
  assert.equal(calls,1);assert.equal(ui.detail.value.enabled,false);assert.equal(ui.editorVisible.value,false);assert.equal(ui.detailVisible.value,true)
})

test('知识审核需明确确认且绑定打开时修订号，登记后不会自动启用',async()=>{
  let calls=0,payload
  const {bindings:ui}=await loadScript('views/admin/Knowledge.vue',{api:{recordKnowledgeReview:async(id,body)=>{calls++;payload=body;return {id,revision:8,enabled:false,reviewerName:body.reviewerName}},getAdminKnowledge:async()=>({records:[],total:0,current:1})}})
  ui.detail.value={id:4,revision:7,currentVersion:2,title:'虚构内容'};ui.openReview();ui.reviewRef.value={validate:async()=>true}
  ui.reviewForm.reviewerName='虚构外部审核人';await ui.saveReview();assert.equal(calls,0)
  ui.reviewConfirmed.value=true;await ui.saveReview();assert.equal(payload.expectedRevision,7);assert.equal(ui.detail.value.enabled,false);assert.equal(ui.reviewVisible.value,false)
})

test('知识审核冲突保留录入内容，不替换成最新版本重新登记',async()=>{
  const {bindings:ui}=await loadScript('views/admin/Knowledge.vue',{api:{recordKnowledgeReview:async()=>{throw new Error('内容已变化')}}})
  ui.detail.value={id:5,revision:2};ui.openReview();ui.reviewRef.value={validate:async()=>true};ui.reviewConfirmed.value=true;ui.reviewForm.reviewEvidence='虚构资料编号'
  await ui.saveReview();assert.equal(ui.reviewVisible.value,true);assert.equal(ui.reviewForm.reviewEvidence,'虚构资料编号');assert.equal(ui.reviewTarget.value.revision,2);assert.match(ui.reviewError.value,/内容已变化/)
})

test('知识版本历史切换忽略旧响应，列表失败清除旧结果',async()=>{
  const one=deferred(),two=deferred()
  const {bindings:ui}=await loadScript('views/admin/Knowledge.vue',{api:{getKnowledgeVersions:id=>id===1?one.promise:two.promise,getAdminKnowledge:async()=>{throw new Error('失败')}}})
  const first=ui.openHistory({id:1,title:'一'}),second=ui.openHistory({id:2,title:'二'})
  two.resolve({records:[{id:20}],total:1,current:1});await second;one.resolve({records:[{id:10}],total:1,current:1});await first
  assert.equal(ui.history.value[0].id,20);ui.items.value=[{id:1}];await ui.loadList();assert.equal(ui.items.value.length,0);assert.equal(ui.listError.value,true)
})

test('知识来源链接仅接受无凭据的 HTTP(S)，正文模板不执行 HTML',async()=>{
  const {bindings:ui}=await loadScript('views/admin/Knowledge.vue')
  assert.equal(ui.safeSource('javascript:alert(1)'),null);assert.equal(ui.safeSource('https://user:password@example.org'),null)
  assert.equal(ui.safeSource('file:///C:/private'),null);assert.equal(ui.safeSource('https://example.org/a'),'https://example.org/a')
  const template=await readFile(new URL('../src/views/admin/Knowledge.vue',import.meta.url),'utf8');assert.equal(template.includes('v-html'),false)
})

test('知识启停使用当前修订号，取消确认不提交，卸载后响应失效',async()=>{
  let calls=0
  const cancelled=await loadScript('views/admin/Knowledge.vue',{confirm:async()=>{throw 'cancel'},api:{setKnowledgeStatus:async()=>{calls++}}})
  cancelled.bindings.detail.value={id:1,revision:8,enabled:false};await cancelled.bindings.changeStatus();assert.equal(calls,0)
  const late=deferred(),h=await loadScript('views/admin/Knowledge.vue',{api:{getAdminKnowledgeDetail:()=>late.promise}})
  const request=h.bindings.openDetail(1);h.unmount();late.resolve({id:1});await request;assert.equal(h.bindings.detail.value,null)
})

test('统计切换任务立即清空旧数据，迟到响应不覆盖新任务',async()=>{
  const one=deferred(),two=deferred()
  const {bindings:ui}=await loadScript('views/teacher/TaskStatistics.vue',{api:{getTeacherTaskStatistics:id=>id===1?one.promise:two.promise}})
  const first=ui.openStatistics(1);ui.statistics.value={taskId:1}
  const second=ui.openStatistics(2);assert.equal(ui.statistics.value,null)
  two.resolve({taskId:2});await second;one.resolve({taskId:1});await first
  assert.equal(ui.statistics.value.taskId,2);assert.equal(ui.selectedId.value,2)
})

test('统计刷新被拒绝后清除旧人数，不把失败显示成零值',async()=>{
  const {bindings:ui}=await loadScript('views/teacher/TaskStatistics.vue',{api:{getTeacherTaskStatistics:async()=>{throw new Error('404')}}})
  ui.statistics.value={visibleCount:5};await ui.openStatistics(1)
  assert.equal(ui.statistics.value,null);assert.equal(ui.statisticsError.value,true);assert.equal(ui.statisticsLoading.value,false)
})

test('任务列表刷新或卸载使旧统计响应失效',async()=>{
  const pending=deferred()
  const h=await loadScript('views/teacher/TaskStatistics.vue',{api:{getTeacherTaskStatistics:()=>pending.promise,getTeacherTasks:async()=>({records:[],total:0,current:1})}}),ui=h.bindings
  const request=ui.openStatistics(1);await ui.loadTasks(1);pending.resolve({taskId:1});await request
  assert.equal(ui.statistics.value,null);assert.equal(ui.selectedId.value,null)
  const late=deferred();const other=await loadScript('views/teacher/TaskStatistics.vue',{api:{getTeacherTaskStatistics:()=>late.promise}})
  const inFlight=other.bindings.openStatistics(2);other.unmount();late.resolve({taskId:2});await inFlight
  assert.equal(other.bindings.statistics.value,null)
})

test('未选择任务不自动汇总历史，合法任务查询参数才发统计请求',async()=>{
  let calls=0;const api={getTeacherTasks:async()=>({records:[],total:0,current:1}),getTeacherTaskStatistics:async()=>{calls++;return {taskId:8}}}
  const empty=await loadScript('views/teacher/TaskStatistics.vue',{api,route:{query:{}}});await empty.mount();assert.equal(calls,0)
  const chosen=await loadScript('views/teacher/TaskStatistics.vue',{api,route:{query:{taskId:'8'}}});await chosen.mount();assert.equal(calls,1)
  await chosen.bindings.openStatistics(9);assert.equal(chosen.navigations.at(-1).query.taskId,'9');assert.equal(calls,2)
  await chosen.bindings.openStatistics('bad');assert.equal(calls,2);assert.equal(chosen.bindings.statisticsError.value,true)
})

test('统计成功的零值可展示，未知依据独立且零分布不除零',async()=>{
  const {bindings:ui}=await loadScript('views/teacher/TaskStatistics.vue',{api:{getTeacherTaskStatistics:async()=>({visibleCount:0})}})
  await ui.openStatistics(1);assert.equal(ui.statistics.value.visibleCount,0);assert.equal(ui.statisticsError.value,false)
  assert.equal(ui.barWidth(0,0),'0%');assert.equal(ui.distribution({LEGACY:2},ui.UNKNOWN_TEXT)[0].count,2)
  assert.equal(ui.severityDistribution({NONE:0})[0].label,'无或极轻')
})

test('任务的分类统计入口携带具体任务，不打开全部历史',async()=>{
  const h=await loadScript('views/teacher/Tasks.vue');h.bindings.openStatistics({id:18})
  assert.equal(h.navigations[0].path,'/teacher/statistics');assert.equal(h.navigations[0].query.taskId,'18')
})

test('教师切换任务立即清空结果，旧响应不能覆盖新任务', async () => {
  const old=deferred(), latest=deferred()
  const h=await loadScript('views/teacher/Tasks.vue',{api:{getTeacherTaskResults:id=>id===1?old.promise:latest.promise}})
  const ui=h.bindings, first=ui.openResults({id:1,title:'旧任务'})
  ui.results.value=[{studentId:11}]
  const second=ui.openResults({id:2,title:'新任务'})
  assert.equal(ui.results.value.length,0)
  latest.resolve({records:[{studentId:22}],total:1,current:1}); await second
  old.resolve({records:[{studentId:11}],total:1,current:1}); await first
  assert.equal(ui.results.value[0].studentId,22); assert.equal(ui.selectedTask.value.id,2)
})

test('结果刷新撤销摘要，拒绝请求清除上次健康数据和人数', async () => {
  let fail=false
  const h=await loadScript('views/teacher/Tasks.vue',{api:{getTeacherTaskResults:async()=>{
    if(fail)throw new Error('404')
    return {records:[{studentId:10,summaryShared:false,duration:null,impact:null}],total:1,current:1}
  }}})
  const ui=h.bindings; ui.selectedTask.value={id:1}; ui.resultsVisible.value=true
  ui.results.value=[{studentId:10,summaryShared:true,duration:'OVER_THREE_MONTHS'}]
  const refreshing=ui.loadResults(1); assert.equal(ui.results.value.length,0); await refreshing
  assert.equal(ui.results.value[0].summaryShared,false); assert.equal(ui.results.value[0].duration,null)
  fail=true; await ui.loadResults(1)
  assert.equal(ui.results.value.length,0); assert.equal(ui.resultsTotal.value,0); assert.equal(ui.resultsError.value,true)
})

test('关闭结果或刷新任务列表后迟到结果不能重新显示', async () => {
  const pending=deferred()
  const h=await loadScript('views/teacher/Tasks.vue',{api:{getTeacherTaskResults:()=>pending.promise,getTeacherTasks:async()=>({records:[],total:0,current:1})}})
  const ui=h.bindings, request=ui.openResults({id:1})
  await ui.loadTasks(1)
  pending.resolve({records:[{studentId:10}],total:1,current:1}); await request
  assert.equal(ui.resultsVisible.value,false); assert.equal(ui.results.value.length,0); assert.equal(ui.selectedTask.value,null)
  const late=deferred(); const second=await loadScript('views/teacher/Tasks.vue',{api:{getTeacherTaskResults:()=>late.promise}})
  const opening=second.bindings.openResults({id:2}); second.unmount()
  late.resolve({records:[{studentId:12}],total:1,current:1}); await opening
  assert.equal(second.bindings.results.value.length,0)
})

test('部分结果、旧版未知与零分分别呈现，不把缺失当阴性', async () => {
  const {bindings:ui}=await loadScript('views/teacher/Tasks.vue')
  assert.equal(ui.scoreText(null,null),'—'); assert.match(ui.scoreText(0,'NONE'),/^0 分/)
  assert.equal(ui.focusText({completionStatus:'IN_PROGRESS',focusDirection:'BOTH'}),'本轮未完成')
  assert.equal(ui.focusText({completionStatus:'COMPLETED',focusDirection:null}),'未记录全轮分类')
  assert.equal(ui.flagText({completionStatus:'IN_PROGRESS'},null),'未记录')
  assert.equal(ui.flagText({completionStatus:'IN_PROGRESS',ruleVersion:'v1'},false),'已提交信息未触发')
  assert.equal(ui.contextText('impact','DECLINED'),'未提供（不愿回答）')
})

test('教师切换班级后旧名单响应不能覆盖新名单', async () => {
  const old = deferred(), latest = deferred()
  const h = await loadScript('views/teacher/Classes.vue', { api: {
    getTeacherStudents: (id) => id === 1 ? old.promise : latest.promise
  } })
  const first = h.bindings.openMembers({ id: 1 }), second = h.bindings.openMembers({ id: 2 })
  latest.resolve({ records: [{ id: 22 }], total: 1, current: 1 }); await second
  old.resolve({ records: [{ id: 11 }], total: 1, current: 1 }); await first
  assert.equal(h.bindings.members.value[0].id, 22)
})

test('负责关系重新查询或名单请求被拒绝时清除旧学生数据', async () => {
  const h = await loadScript('views/teacher/Classes.vue', { api: {
    getTeacherStudents: async () => { throw new Error('not found') },
    getTeacherClasses: async () => { throw new Error('unavailable') }
  } })
  const ui = h.bindings
  ui.members.value = [{ id: 4 }]; ui.selectedClass.value = { id: 1 }
  await ui.loadMembers(1)
  assert.equal(ui.members.value.length, 0); assert.equal(ui.membersError.value, true)
  ui.membersVisible.value = true; ui.members.value = [{ id: 4 }]; ui.classes.value = [{ id: 1 }]
  await ui.loadClasses(1)
  assert.equal(ui.membersVisible.value, false); assert.equal(ui.members.value.length, 0)
  assert.equal(ui.classes.value.length, 0); assert.equal(ui.loadError.value, true)
})

test('预警筛选忽略过期响应，失败时不保留上次预警', async () => {
  const old = deferred(), latest = deferred()
  const h = await loadScript('views/teacher/RiskList.vue', { api: {
    getRiskPage: ({status}) => status === 'PENDING' ? old.promise : latest.promise
  } })
  const ui = h.bindings
  ui.status.value = 'PENDING'; const first = ui.load()
  ui.status.value = 'REVIEWED'; const second = ui.load()
  latest.resolve({records:[{ id: 2 }],total:1,current:1}); await second; old.resolve({records:[{ id: 1 }],total:1,current:1}); await first
  assert.equal(ui.list.value[0].id, 2)
  const failed = await loadScript('views/teacher/RiskList.vue', { api: { getRiskPage: async () => { throw new Error('403') } } })
  failed.bindings.list.value = [{ id: 1 }]; await failed.bindings.load()
  assert.equal(failed.bindings.list.value.length, 0); assert.equal(failed.bindings.loadError.value, true)
})

test('审核提交中拒绝重复请求，失败保留备注和窗口', async () => {
  const pending = deferred(); let calls = 0
  const h = await loadScript('views/teacher/RiskList.vue', { api: {
    getRiskEvidence:async()=>({id:10,status:'PENDING',reviewVersion:3}),
    reviewRisk: async () => { calls++; await pending.promise }
  } })
  const ui = h.bindings; await ui.openReview({ id: 10 }); ui.reviewRemark.value = '核实备注'
  ui.reviewSuggestion.value='NEEDS_VERIFICATION';ui.reviewAcknowledged.value=true
  const first = ui.onConfirm(); await ui.onConfirm(); assert.equal(calls, 1)
  pending.reject(new Error('权限已变化')); await first
  assert.equal(ui.dialogVisible.value, true); assert.equal(ui.reviewRemark.value, '核实备注')
  assert.equal(ui.submitting.value, false)
  assert.equal(ui.reviewSuggestion.value,'NEEDS_VERIFICATION');assert.equal(ui.reviewContext.value,null)
  assert.equal(ui.canSubmitReview(),false)
})

test('复核必须重新读取当前依据并选择建议、说明和人工确认',async()=>{
  const {bindings:ui}=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:async()=>({id:1,status:'PENDING',reviewVersion:0})}})
  await ui.openReview({id:1,reviewVersion:99});assert.equal(ui.reviewContext.value.reviewVersion,0)
  assert.equal(ui.canSubmitReview(),false);ui.reviewSuggestion.value='NEEDS_VERIFICATION';ui.reviewRemark.value=' \t '
  ui.reviewAcknowledged.value=true;assert.equal(ui.canSubmitReview(),false)
  ui.reviewRemark.value='等待联系核实';assert.equal(ui.canSubmitReview(),true)
  ui.reviewRemark.value='a'.repeat(501);assert.equal(ui.canSubmitReview(),false)
})

test('保存待核实传回已读版本，不自行替换为最新值',async()=>{
  let saved
  const {bindings:ui}=await loadScript('views/teacher/RiskList.vue',{api:{
    getRiskEvidence:async()=>({id:1,status:'PENDING',reviewVersion:7}),
    reviewRisk:async(id,body)=>{saved={id,...body}},getRiskPage:async()=>({records:[],total:0,current:1})
  }})
  await ui.openReview({id:1});ui.reviewSuggestion.value='NEEDS_VERIFICATION';ui.reviewRemark.value='尚待核实';ui.reviewAcknowledged.value=true
  await ui.onConfirm();assert.equal(saved.expectedVersion,7);assert.equal(saved.reviewSuggestion,'NEEDS_VERIFICATION')
  assert.equal(ui.dialogVisible.value,false);assert.equal(ui.reviewRemark.value,'')
})

test('冲突后保留全部草稿，重新读取并人工确认后才能再提交',async()=>{
  let version=1,calls=0
  const {bindings:ui}=await loadScript('views/teacher/RiskList.vue',{api:{
    getRiskEvidence:async()=>({id:1,status:'PENDING',reviewVersion:version,reviewRemark:'服务器旧说明'}),
    reviewRisk:async()=>{calls++;throw new Error('409')}
  }})
  await ui.openReview({id:1});ui.reviewSuggestion.value='MEDICAL_ASSESSMENT';ui.reviewRemark.value='本次核实说明';ui.reviewAcknowledged.value=true
  await ui.onConfirm();await ui.onConfirm();assert.equal(calls,1);assert.equal(ui.reviewRemark.value,'本次核实说明')
  version=2;await ui.readReviewContext(true);assert.equal(ui.reviewContext.value.reviewVersion,2)
  assert.equal(ui.reviewRemark.value,'本次核实说明');assert.equal(ui.reviewSuggestion.value,'MEDICAL_ASSESSMENT')
  assert.equal(ui.canSubmitReview(),false);ui.reviewAcknowledged.value=true;assert.equal(ui.canSubmitReview(),true)
})

test('已复核、读取失败与缺少版本均不能写入',async()=>{
  for(const row of [{status:'REVIEWED',reviewVersion:1},{status:'PENDING'}]) {
    let calls=0;const {bindings:ui}=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:async()=>row,reviewRisk:async()=>calls++}})
    await ui.openReview({id:1});ui.reviewSuggestion.value='SUPPORT_PROVIDED';ui.reviewRemark.value='说明';ui.reviewAcknowledged.value=true
    await ui.onConfirm();assert.equal(calls,0)
  }
  const {bindings:ui}=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:async()=>{throw new Error('404')}}})
  await ui.openReview({id:1});assert.equal(ui.reviewContext.value,null);assert.ok(ui.reviewError.value)
})

test('关闭、切换和卸载使复核依据迟到响应失效',async()=>{
  const one=deferred(),two=deferred()
  const h=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:id=>id===1?one.promise:two.promise}}),ui=h.bindings
  const first=ui.openReview({id:1}),second=ui.openReview({id:2})
  two.resolve({id:2,status:'PENDING',reviewVersion:0});await second
  one.resolve({id:1,status:'PENDING',reviewVersion:0});await first;assert.equal(ui.reviewContext.value.id,2)
  ui.closeReview();assert.equal(ui.reviewContext.value,null);assert.equal(ui.reviewAcknowledged.value,false)
  const late=deferred();const other=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:()=>late.promise}})
  const request=other.bindings.openReview({id:3});other.unmount();late.resolve({id:3,status:'PENDING',reviewVersion:1});await request
  assert.equal(other.bindings.reviewContext.value,null)
})

test('复核成功后末页空出时返回有效页，保留旧记录未分类提示',async()=>{
  const pages=[];const {bindings:ui}=await loadScript('views/teacher/RiskList.vue',{api:{
    getRiskEvidence:async()=>({id:1,status:'PENDING',reviewVersion:0}),reviewRisk:async()=>{},
    getRiskPage:async({page})=>{pages.push(page);return {records:page===2?[]:[{id:5}],total:10,current:page}}
  }})
  ui.page.value=2;await ui.openReview({id:1});ui.reviewSuggestion.value='CAMPUS_ASSESSMENT';ui.reviewRemark.value='说明';ui.reviewAcknowledged.value=true
  await ui.onConfirm();assert.deepEqual(pages,[2,1]);assert.equal(ui.page.value,1)
  assert.match(ui.suggestionText(null),/未记录/)
})

test('切换预警依据时清空上条记录，迟到响应不能覆盖当前记录', async () => {
  const old=deferred(), latest=deferred()
  const {bindings:ui}=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:id=>id===1?old.promise:latest.promise}})
  const first=ui.openEvidence({id:1});ui.evidence.value={id:1,reason:'旧依据'}
  const second=ui.openEvidence({id:2});assert.equal(ui.evidence.value,null)
  latest.resolve({id:2});await second;old.resolve({id:1});await first
  assert.equal(ui.evidence.value.id,2)
})

test('预警依据被拒绝或关闭后不会继续显示旧信息', async () => {
  const h=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:async()=>{throw new Error('404')}}})
  h.bindings.evidence.value={id:1};await h.bindings.openEvidence({id:1})
  assert.equal(h.bindings.evidence.value,null);assert.equal(h.bindings.evidenceError.value,true)
  const pending=deferred(), late=await loadScript('views/teacher/RiskList.vue',{api:{getRiskEvidence:()=>pending.promise}})
  const request=late.bindings.openEvidence({id:2});late.bindings.closeEvidence()
  pending.resolve({id:2});await request
  assert.equal(late.bindings.evidence.value,null);assert.equal(late.bindings.evidenceVisible.value,false)
})

test('刷新或离开预警页面使依据和分页响应失效', async () => {
  const pending=deferred()
  const h=await loadScript('views/teacher/RiskList.vue',{api:{getRiskPage:()=>pending.promise}})
  h.bindings.evidenceVisible.value=true;h.bindings.evidence.value={id:1}
  const request=h.bindings.load(2)
  assert.equal(h.bindings.evidence.value,null);assert.equal(h.bindings.evidenceVisible.value,false)
  h.unmount();pending.resolve({records:[{id:3}],total:11,current:2});await request
  assert.equal(h.bindings.list.value.length,0);assert.equal(h.bindings.total.value,0)
})

test('预警依据区分未提交安全项、零分、未触发及未知版本', async () => {
  const {bindings:ui}=await loadScript('views/teacher/RiskList.vue')
  assert.match(ui.safetyText({evidenceStatus:'AVAILABLE',phq9Score:null,safetyConcern:false}),/尚无/)
  assert.match(ui.safetyText({evidenceStatus:'AVAILABLE',phq9Score:1,safetyConcern:true}),/非零/)
  assert.equal(ui.safetyText({evidenceStatus:'UNAVAILABLE'}),'依据未记录')
  const sources=ui.evidenceSources({phq9Score:0,phq9Severity:'NONE',phq9CutoffHit:false,reviewCutoff:10})
  assert.match(sources[0].score,/0 分/);assert.equal(sources[1].score,'当时未提交');assert.equal(sources[1].cutoff,'—')
})

test('登录页默认不露出注册入口，仅在开放注册时显示', async () => {
  const closed = await loadScript('views/Login.vue', { api: { getRegistrationStatus: async () => ({ enabled: false }) } })
  await closed.mount()
  assert.equal(closed.bindings.registrationEnabled.value, false)
  const failed = await loadScript('views/Login.vue', { api: { getRegistrationStatus: async () => { throw new Error('down') } } })
  await failed.mount()
  assert.equal(failed.bindings.registrationEnabled.value, false)
  const open = await loadScript('views/Login.vue', { api: { getRegistrationStatus: async () => ({ enabled: true }) } })
  await open.mount()
  assert.equal(open.bindings.registrationEnabled.value, true)
  const source = await readFile(new URL('../src/views/Login.vue', import.meta.url), 'utf8')
  assert.match(source, /v-if="registrationEnabled"/)
})

test('关闭自助注册时注册页不提交账号', async () => {
  let called = 0
  const closed = await loadScript('views/Register.vue', { api: {
    getRegistrationStatus: async () => ({ enabled: false }),
    register: async () => { called += 1; return { user: { id: 1, role: 'STUDENT' } } }
  } })
  await closed.mount()
  assert.equal(closed.bindings.registrationEnabled.value, false)
  closed.bindings.form.username = 'student'
  closed.bindings.form.password = 'StudentPass123!'
  closed.bindings.form.realName = '学生'
  closed.bindings.form.studentNo = '20260001'
  await closed.bindings.onSubmit()
  assert.equal(called, 0)
})

test('管理员与教师登录后进入各自职责首页', async () => {
  for (const [role, path] of [['ADMIN', '/admin/users'], ['COUNSELOR', '/teacher/classes']]) {
    const h = await loadScript('views/Login.vue', { userStore: { role, login: async () => ({ consentAgreed: true }) } })
    h.bindings.form.username = 'test'; h.bindings.form.password = 'test-only'
    await h.bindings.onSubmit(); assert.equal(h.navigations[0], path)
  }
})

test('路由拒绝跨角色入口并返回各自首页', async () => {
  for (const [role, targetRoles, path] of [['ADMIN', ['COUNSELOR'], '/admin/users'], ['COUNSELOR', ['ADMIN'], '/teacher/classes']]) {
    const h = await loadScript('router/index.js', { api: { getMe: async () => ({ role }) } })
    const result = await h.bindings.default.guard({ path: '/restricted', meta: { roles: targetRoles } })
    assert.equal(result, path)
  }
})

test('统计失败有错误状态，组件卸载后迟到的响应不绘图', async () => {
  const pending = deferred()
  const h = await loadScript('views/teacher/Dashboard.vue', { api: { getDashboard: () => pending.promise } })
  const loading = h.bindings.loadDashboard(); h.unmount()
  pending.resolve({ studentCount: 999 }); await loading
  assert.equal(h.bindings.data.value.studentCount, 0)
  const failed = await loadScript('views/teacher/Dashboard.vue', { api: { getDashboard: async () => { throw new Error('403') } } })
  await failed.bindings.loadDashboard(); assert.equal(failed.bindings.loadError.value, true)
})

test('班级名单切换时旧班级响应不覆盖新班级名单', async () => {
  const old = deferred(), latest = deferred()
  const harness = await loadScript('views/admin/Classes.vue', { api: {
    getClassStudents: (id) => id === 1 ? old.promise : latest.promise
  } })
  const first = harness.bindings.openMembers({ id: 1, className: '一班' })
  const second = harness.bindings.openMembers({ id: 2, className: '二班' })
  latest.resolve({ records: [{ id: 22 }], current: 1, total: 1 }); await second
  old.resolve({ records: [{ id: 11 }], current: 1, total: 1 }); await first
  assert.equal(harness.bindings.members.value[0].id, 22)
})

test('教师搜索遵守账号接口50字限制，长搜索使此前的响应失效', async () => {
  const pending = deferred(), calls = []
  const harness = await loadScript('views/admin/Classes.vue', { api: {
    getAdminUsers: (params) => { calls.push(params); return pending.promise }
  } })
  const ui = harness.bindings
  const previous = ui.searchTeachers('a'.repeat(50))
  assert.equal(calls.length, 1); assert.equal(calls[0].keyword.length, 50)
  assert.equal(ui.teacherLoading.value, true)
  await ui.searchTeachers('a'.repeat(51))
  assert.equal(calls.length, 1); assert.equal(ui.teacherLoading.value, false)
  pending.resolve({ records: [{ id: 2, username: 'stale-teacher' }] }); await previous
  assert.equal(ui.teachers.value.length, 0)
})

test('创建班级失败保留表单，成功后关闭并刷新列表', async () => {
  let fail = true, reloads = 0
  const harness = await loadScript('views/admin/Classes.vue', { api: {
    getAdminUsers: async () => ({ records: [] }),
    createAdminClass: async () => { if (fail) throw new Error('名称重复') },
    getAdminClasses: async () => { reloads++; return { records: [], current: 1, total: 0 } }
  } })
  const ui = harness.bindings
  await ui.openClass(); ui.classRef.value = { validate: async () => true }
  ui.classForm.className = '一班'; ui.classForm.teacherId = 2
  await ui.saveClass()
  assert.equal(ui.classVisible.value, true); assert.equal(ui.classForm.className, '一班'); assert.equal(reloads, 0)
  fail = false; await ui.saveClass()
  assert.equal(ui.classVisible.value, false); assert.equal(reloads, 1)
})

test('取消学生移班不调用接口，也不改本地班级', async () => {
  let calls = 0
  const harness = await loadScript('views/admin/Classes.vue', { confirm: async () => { throw 'cancel' }, api: {
    assignClassStudent: async () => { calls++ }
  } })
  harness.bindings.selectedClass.value = { id: 10, className: '一班' }
  const student = { id: 7, classId: 11, className: '二班' }
  await harness.bindings.assignStudent(student)
  assert.equal(calls, 0); assert.equal(student.classId, 11); assert.equal(harness.bindings.busy.value, false)
})

test('移班发送原班级作为并发条件，冲突时不宣称成功', async () => {
  const calls = []
  const harness = await loadScript('views/admin/Classes.vue', { api: {
    assignClassStudent: async (...args) => { calls.push(args); throw new Error('归属已变化') }
  } })
  harness.bindings.selectedClass.value = { id: 10, className: '一班' }
  const student = { id: 7, classId: 11, className: '二班' }
  await harness.bindings.assignStudent(student)
  assert.deepEqual(calls, [[10, 7, 11]]); assert.equal(student.classId, 11)
})

test('加入本班成功后刷新班级人数、成员与候选列表', async () => {
  let assigned = 0, members = 0, classes = 0, candidates = 0
  const page = { records: [], current: 1, total: 0 }
  const harness = await loadScript('views/admin/Classes.vue', { api: {
    assignClassStudent: async (group, student, previous) => { assert.equal(group, 10); assert.equal(student, 7); assert.equal(previous, null); assigned++ },
    getClassStudents: async () => { members++; return page }, getAdminClasses: async () => { classes++; return page },
    getClassCandidates: async () => { candidates++; return page }
  } })
  harness.bindings.selectedClass.value = { id: 10, className: '一班' }
  await harness.bindings.assignStudent({ id: 7, classId: null })
  assert.deepEqual([assigned, members, classes, candidates], [1, 1, 1, 1])
})

test('有学生的班级不触发删除，取消删除空班也不调用接口', async () => {
  let calls = 0
  const harness = await loadScript('views/admin/Classes.vue', { confirm: async () => { throw 'cancel' }, api: {
    deleteAdminClass: async () => { calls++ }
  } })
  await harness.bindings.removeClass({ id: 10, studentCount: 1 })
  await harness.bindings.removeClass({ id: 11, studentCount: 0 })
  assert.equal(calls, 0)
})

test('账号列表保留停用筛选值，翻页乱序响应不覆盖新结果', async () => {
  const second = deferred(), third = deferred()
  const calls = []
  const harness = await loadScript('views/admin/Users.vue', { api: {
    getAdminUsers: (params) => { calls.push(params); return params.page === 2 ? second.promise : third.promise }
  } })
  harness.bindings.filters.enabled = false
  const old = harness.bindings.loadUsers(2), current = harness.bindings.loadUsers(3)
  third.resolve({ records: [{ id: 30 }], current: 3, total: 31 })
  await current
  second.resolve({ records: [{ id: 20 }], current: 2, total: 31 })
  await old
  assert.equal(calls[0].enabled, false)
  assert.equal(harness.bindings.page.value, 3)
  assert.equal(harness.bindings.users.value[0].id, 30)
})

test('创建账号成功才关闭表单并刷新列表，提交中防止重复创建', async () => {
  const pending = deferred()
  let creates = 0, queries = 0
  const harness = await loadScript('views/admin/Users.vue', { api: {
    createAdminUser: async () => { creates++; return pending.promise },
    getAdminUsers: async () => { queries++; return { records: [], current: 1, total: 0 } }
  } })
  const ui = harness.bindings
  ui.openCreate()
  ui.createRef.value = { validate: async () => true }
  ui.createForm.password = 'ExamplePass123!'
  const first = ui.submitCreate(), second = ui.submitCreate()
  await new Promise((resolve) => setImmediate(resolve))
  assert.equal(creates, 1)
  assert.equal(ui.createVisible.value, true)
  assert.equal(queries, 0)
  pending.resolve({ id: 7 })
  await Promise.all([first, second])
  assert.equal(ui.createVisible.value, false)
  assert.equal(ui.createForm.password, '')
  assert.equal(queries, 1)
})

test('创建失败时保留表单和输入，不宣称创建成功', async () => {
  const harness = await loadScript('views/admin/Users.vue', { api: {
    createAdminUser: async () => { throw new Error('学号重复') }
  } })
  const ui = harness.bindings
  ui.openCreate()
  ui.createRef.value = { validate: async () => true }
  ui.createForm.username = 'new-user'
  await ui.submitCreate()
  assert.equal(ui.createVisible.value, true)
  assert.equal(ui.createForm.username, 'new-user')
  assert.equal(ui.saving.value, false)
})

test('取消停用时不调用接口也不更改列表中的状态', async () => {
  let changes = 0
  const harness = await loadScript('views/admin/Users.vue', { confirm: async () => { throw 'cancel' }, api: {
    setAdminUserStatus: async () => { changes++ }
  } })
  const user = { id: 7, username: 'student', enabled: true }
  await harness.bindings.toggleStatus(user)
  assert.equal(changes, 0)
  assert.equal(user.enabled, true)
  assert.equal(harness.bindings.changingStatus.value, null)
})

test('重置本人密码成功后清除身份并转到登录页', async () => {
  let cleared = 0, reset = 0
  const harness = await loadScript('views/admin/Users.vue', {
    userStore: { user: { id: 1 }, clearSession: () => { cleared++ } }, api: {
      resetAdminUserPassword: async (id, password) => { assert.equal(id, 1); assert.equal(password, 'NewPassword123!'); reset++ }
    }
  })
  const ui = harness.bindings
  ui.openReset({ id: 1, username: 'admin' })
  ui.resetRef.value = { validate: async () => true }
  ui.resetForm.password = ui.resetForm.confirmPassword = 'NewPassword123!'
  await ui.submitReset()
  assert.equal(reset, 1)
  assert.equal(cleared, 1)
  assert.deepEqual(harness.navigations, ['/login'])
  assert.equal(ui.resetForm.password, '')
})

test('角色保存失败时保留选择且不使当前管理员退出', async () => {
  let cleared = 0
  const harness = await loadScript('views/admin/Users.vue', {
    userStore: { user: { id: 1 }, clearSession: () => { cleared++ } }, api: {
      setAdminUserRole: async () => { throw new Error('最后一个管理员') }
    }
  })
  const ui = harness.bindings
  ui.openRole({ id: 1, role: 'ADMIN', username: 'admin' })
  ui.roleRef.value = { validate: async () => true }
  ui.roleForm.role = 'COUNSELOR'
  await ui.submitRole()
  assert.equal(ui.roleVisible.value, true)
  assert.equal(ui.roleForm.role, 'COUNSELOR')
  assert.equal(cleared, 0)
})

test('报告页使用真实分页响应并可加载第二页', async () => {
  const pages = [
    { records: Array.from({ length: 10 }, (_, id) => ({ id })), current: 1, total: 12 },
    { records: [{ id: 10 }, { id: 11 }], current: 2, total: 12 }
  ]
  const harness = await loadScript('views/student/Report.vue', { api: {
    getAssessments: async (page, size) => { assert.equal(size, 10); return pages[page - 1] },
    getLatestAssessment: async () => ({ id: 11 })
  } })
  await harness.mount()
  assert.equal(harness.bindings.list.value.length, 10)
  assert.equal(harness.bindings.total.value, 12)
  await harness.bindings.loadHistory(2)
  assert.equal(harness.bindings.page.value, 2)
  assert.equal(harness.bindings.list.value.length, 2)
})

test('快速翻页时旧响应不覆盖新的页面', async () => {
  const second = deferred(), third = deferred()
  const harness = await loadScript('views/student/Report.vue', { api: {
    getAssessments: (page) => page === 2 ? second.promise : third.promise
  } })
  const pendingSecond = harness.bindings.loadHistory(2)
  const pendingThird = harness.bindings.loadHistory(3)
  third.resolve({ records: [{ id: 30 }], current: 3, total: 31 })
  await pendingThird
  second.resolve({ records: [{ id: 20 }], current: 2, total: 31 })
  await pendingSecond
  assert.equal(harness.bindings.page.value, 3)
  assert.equal(harness.bindings.list.value[0].id, 30)
  assert.equal(harness.bindings.loadingHistory.value, false)
})

test('退出必须等待服务端确认才清除身份', async () => {
  const pending = deferred()
  const sessionStorage = storage({ sms_user: JSON.stringify({ id: 7, username: 'student', role: 'STUDENT' }) })
  let cacheCleared = 0
  const harness = await loadScript('store/user.js', { storage: sessionStorage,
    api: { logout: () => pending.promise }, clearAuthCache: () => { cacheCleared++ } })
  const store = harness.bindings.useUserStore(createPinia())
  const logout = store.logout()
  assert.equal(store.user.id, 7)
  assert.notEqual(sessionStorage.getItem('sms_user'), null)
  assert.equal(cacheCleared, 0)
  pending.resolve()
  await logout
  assert.equal(store.user, null)
  assert.equal(sessionStorage.getItem('sms_user'), null)
  assert.equal(cacheCleared, 1)
})

test('服务端退出失败时保留身份，不能宣称已经退出', async () => {
  const sessionStorage = storage({ sms_user: JSON.stringify({ id: 7, role: 'STUDENT' }) })
  const harness = await loadScript('store/user.js', { storage: sessionStorage,
    api: { logout: async () => { throw new Error('网络中断') } } })
  const store = harness.bindings.useUserStore(createPinia())
  await assert.rejects(store.logout(), /网络中断/)
  assert.equal(store.user.id, 7)
  assert.notEqual(sessionStorage.getItem('sms_user'), null)
})

test('其他标签切换账号时，清除当前页面身份并跳转登录', async () => {
  let channel, redirects = 0
  const h = await loadScript('utils/authSession.js', {
    storage: storage({ sms_user: '{}'}),
    BroadcastChannel: class { constructor() { channel = this } }
  })
  h.bindings.setCachedUser({ id: 7 })
  h.bindings.setLoginRedirect(() => { redirects++ })
  channel.onmessage({ data: 7 })
  assert.equal(redirects, 0)
  channel.onmessage({ data: 8 })
  assert.equal(redirects, 1)
  assert.equal(h.bindings.getCachedUser(), null)
  assert.equal(h.storage.getItem('sms_user'), null)
})

test('未同意的学生可浏览知识和求助资源，筛查与问答仍需同意', async () => {
  let queries = 0
  const api = {
    getMe: async () => ({ id: 7, role: 'STUDENT' }),
    getConsent: async () => { queries++; return { agreed: false } }
  }
  const { bindings } = await loadScript('router/index.js', { api })
  const router = bindings.default
  const routes = router.routes.find(route => route.path === '/student').children
  for (const path of ['crisis', 'knowledge']) {
    const route = routes.find(route => route.path === path)
    assert.equal(await router.guard({ path: `/student/${path}`, meta: route.meta }), true)
  }
  assert.equal(queries, 0)
  for (const path of ['/student/tasks/42/scale', '/student/chat']) {
    assert.equal(await router.guard({ path, meta: {} }), '/student/consent')
  }
  assert.equal(queries, 2)
})

function questions(type) {
  return Array.from({ length: type === 'PHQ9' ? 9 : 7 }, (_, i) => ({ index: i + 1, text: '题目', options: ['0', '1', '2', '3'] }))
}

const fixedBatch='123e4567-e89b-42d3-a456-426614174000'
const assignedTask={ id:42, title:'教师任务', batchId:fixedBatch, closed:false, deadline:'2026-10-17 12:00:00' }
const savedIntake={saved:true,locked:false,narrative:'',duration:'NOT_PROVIDED',impact:'NOT_PROVIDED',helpSeeking:'NOT_PROVIDED',adultConfirmed:true,shareSummary:false}
const taskApi={getScreeningIntake:async()=>({...savedIntake}),getStudentTask:async()=>({...assignedTask}),getScreeningBatch:async()=>({records:[]}),getScaleQuestions:async(type)=>questions(type)}

test('两份量表使用教师分配的固定批次，首份完成后引导另一份', async()=>{
  const requests=[]
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,submitScale:async(body)=>{
    requests.push(body); return {sources:requests.map(r=>({scaleType:r.scaleType})),batchComplete:requests.length===2,riskLevel:'GREEN'}
  }}})
  await h.mount(); h.bindings.answers.value=Array(9).fill(0); await h.bindings.onSubmit()
  assert.equal(h.bindings.type.value,'GAD7'); assert.equal(h.navigations.length,0)
  h.bindings.answers.value=Array(7).fill(0); await h.bindings.onSubmit()
  assert.equal(requests[0].batchId,fixedBatch); assert.equal(requests[1].batchId,fixedBatch)
  assert.equal(h.bindings.startNewBatch,undefined); assert.deepEqual(h.navigations,[`/student/report?batchId=${fixedBatch}`])
})

test('危机结果立即展示报告，重新进入任务从服务器恢复同轮另一份量表', async()=>{
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,
    submitScale:async()=>({sources:[{scaleType:'PHQ9'}],batchComplete:false,safetyConcern:true})}})
  await h.mount(); h.bindings.answers.value=[0,0,0,0,0,0,0,0,2]; await h.bindings.onSubmit()
  assert.deepEqual(h.navigations,[`/student/report?batchId=${fixedBatch}`])
  const resumed=await loadScript('views/student/Scale.vue',{api:{...taskApi,
    getScreeningBatch:async(batch)=>{assert.equal(batch,fixedBatch);return {records:[{scaleType:'PHQ9'}], safetyConcern: true}}}})
  await resumed.mount(); assert.equal(resumed.bindings.batchId.value,fixedBatch); assert.equal(resumed.bindings.type.value,'GAD7')
  assert.equal(resumed.bindings.safetyConcern.value, true)
})

test('加载和提交期间不能重复提交，也不存在自行创建轮次的操作', async()=>{
  const pending=deferred(); let submissions=0
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,submitScale:async()=>{submissions++;return pending.promise}}})
  await h.mount(); h.bindings.answers.value=Array(9).fill(0)
  const first=h.bindings.onSubmit(); await h.bindings.onSubmit(); assert.equal(submissions,1)
  assert.equal(h.bindings.batchId.value,fixedBatch); assert.equal(h.bindings.createBatch,undefined)
  pending.resolve({sources:[{scaleType:'PHQ9'}],batchComplete:false,safetyConcern:true}); await first
})

test('提交的成功响应丢失后，按服务器批次恢复为 1/2 并转到另一份量表', async()=>{
  let batches=0
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,submitScale:async()=>{throw new Error('网络异常，请稍后重试')},
    getScreeningBatch:async()=>({records:++batches===1?[]:[{scaleType:'PHQ9'}]})}})
  await h.mount(); h.bindings.answers.value=Array(9).fill(0); await h.bindings.onSubmit()
  assert.deepEqual(h.bindings.completedTypes.value,['PHQ9']); assert.equal(h.bindings.type.value,'GAD7')
  assert.equal(h.bindings.questions.value.length,7); assert.equal(h.bindings.intakeLocked.value,true)
  assert.equal(h.bindings.loadError.value,false); assert.equal(h.bindings.submitting.value,false); assert.equal(h.navigations.length,0)
  assert.equal(h.bindings.canAnswer.value,true)
})

test('首份 PHQ-9 的成功响应丢失后仍先打开本批次安全报告', async () => {
  let reads = 0
  const h = await loadScript('views/student/Scale.vue', { api: {
    ...taskApi,
    submitScale: async () => { throw new Error('连接中断') },
    getScreeningBatch: async () => ++reads === 1 ? { records: [] } : {
      records: [{ scaleType: 'PHQ9' }], safetyConcern: true, assessmentId: 73
    }
  } })
  await h.mount()
  h.bindings.answers.value = [0, 0, 0, 0, 0, 0, 0, 0, 1]
  await h.bindings.onSubmit()
  assert.deepEqual(h.navigations, [`/student/report?batchId=${fixedBatch}`])
  assert.equal(h.bindings.type.value, 'PHQ9')
})

test('第二份作答的成功响应丢失后，恢复为 2/2 并进入本人报告', async()=>{
  let batches=0
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,submitScale:async()=>{throw new Error('网络异常，请稍后重试')},
    getScreeningBatch:async()=>({records:++batches===1?[]:[{scaleType:'PHQ9'},{scaleType:'GAD7'}]})}})
  await h.mount(); h.bindings.answers.value=Array(9).fill(0); await h.bindings.onSubmit()
  assert.equal(h.bindings.batchComplete.value,true); assert.deepEqual(h.navigations,[`/student/report?batchId=${fixedBatch}`])
})

test('服务端确未保存时保留答案和当前量表，学生可以再次提交', async()=>{
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,submitScale:async()=>{throw new Error('网络异常，请稍后重试')}}})
  await h.mount(); h.bindings.answers.value=[0,1,2,0,1,2,0,1,2]; await h.bindings.onSubmit()
  assert.deepEqual(h.bindings.answers.value,[0,1,2,0,1,2,0,1,2]); assert.equal(h.bindings.type.value,'PHQ9')
  assert.deepEqual(h.bindings.completedTypes.value,[]); assert.equal(h.bindings.intakeLocked.value,false)
  assert.equal(h.bindings.canAnswer.value,true); assert.equal(h.bindings.loadError.value,false); assert.equal(h.navigations.length,0)
})

test('恢复进度时批次暂时读不到，保留页面现状且不标记加载失败', async()=>{
  let batches=0
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,submitScale:async()=>{throw new Error('网络异常，请稍后重试')},
    getScreeningBatch:async()=>{if(++batches===1)return {records:[]};throw new Error('网络异常，请稍后重试')}}})
  await h.mount(); h.bindings.answers.value=Array(9).fill(0); await h.bindings.onSubmit()
  assert.deepEqual(h.bindings.answers.value,Array(9).fill(0)); assert.equal(h.bindings.loadError.value,false)
  assert.equal(h.bindings.canAnswer.value,true); assert.equal(h.navigations.length,0)
})

test('提交失败后任务已无法读取时，停止作答并标记加载失败', async()=>{
  let tasks=0
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,submitScale:async()=>{throw new Error('网络异常，请稍后重试')},
    getStudentTask:async()=>{if(++tasks===1)return {...assignedTask};throw new Error('404')}}})
  await h.mount(); h.bindings.answers.value=Array(9).fill(0); await h.bindings.onSubmit()
  assert.equal(h.bindings.loadError.value,true); assert.equal(h.bindings.canAnswer.value,false); assert.equal(h.navigations.length,0)
})

test('已截止和无权访问的任务不能加载题目或提交',async()=>{
  let questions=0,submissions=0
  for (const fail of [false,true]) {
    const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,
      getStudentTask:async()=>{if(fail)throw new Error('404');return {...assignedTask,closed:true}},
      getScaleQuestions:async()=>{questions++;return []},submitScale:async()=>{submissions++}}})
    await h.mount(); await h.bindings.onSubmit(); assert.equal(h.bindings.canAnswer.value,false)
  }
  assert.equal(questions,0);assert.equal(submissions,0)
})

test('提交时服务器判定已截止，页面停止继续作答',async()=>{
  let loads=0
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,
    getStudentTask:async()=>({...assignedTask,closed:loads++>0}),submitScale:async()=>{throw new Error('409')}}})
  await h.mount();h.bindings.answers.value=Array(9).fill(0);await h.bindings.onSubmit()
  assert.equal(h.bindings.task.value.closed,true);assert.equal(h.bindings.canAnswer.value,false)
})

test('教师发布防止重复请求，失败保留填写的任务信息',async()=>{
  const pending=deferred();let calls=0
  const h=await loadScript('views/teacher/Tasks.vue',{api:{publishScreeningTask:async()=>{calls++;return pending.promise}}})
  const ui=h.bindings;ui.publishVisible.value=true;Object.assign(ui.form,{title:'期中筛查',classId:10,deadline:'2026-10-17 12:00:00'})
  const first=ui.onPublish();await ui.onPublish();assert.equal(calls,1)
  pending.reject(new Error('403'));await first
  assert.equal(ui.publishVisible.value,true);assert.equal(ui.form.title,'期中筛查');assert.equal(ui.publishing.value,false)
})

test('任务列表旧响应不能覆盖新页，失败清空旧任务',async()=>{
  const older=deferred(),latest=deferred()
  const h=await loadScript('views/student/Tasks.vue',{api:{getStudentTasks:({page})=>page===1?older.promise:latest.promise}})
  const first=h.bindings.loadTasks(1),second=h.bindings.loadTasks(2)
  latest.resolve({records:[{id:2}],total:20,current:2});await second
  older.resolve({records:[{id:1}],total:20,current:1});await first
  assert.equal(h.bindings.tasks.value[0].id,2)
  const failed=await loadScript('views/teacher/Tasks.vue',{api:{getTeacherTasks:async()=>{throw new Error('403')}}})
  failed.bindings.tasks.value=[{id:1}];await failed.bindings.loadTasks(1)
  assert.equal(failed.bindings.tasks.value.length,0);assert.equal(failed.bindings.loadError.value,true)
})

test('聊天加载更早记录使用ID游标并正确前置，新发送消息仍在末尾', async () => {
  const calls = []
  const recent = Array.from({ length: 20 }, (_, i) => ({ id: 42 + i, role: 'USER', content: '最近记录' }))
  const older = Array.from({ length: 20 }, (_, i) => ({ id: 22 + i, role: 'USER', content: '更早记录' }))
  const harness = await loadScript('views/student/Chat.vue', { api: {
    getChatHistory: async (...args) => { calls.push(args); return calls.length === 1 ? recent : older },
    sendChat: async () => '新的回复'
  } })
  await harness.mount()
  harness.bindings.input.value = '新的提问'
  await harness.bindings.onSend()
  await harness.bindings.onLoadMore()
  assert.deepEqual(calls[1], [2, 20, 42])
  const messages = Array.from(harness.bindings.messages.value)
  assert.deepEqual(messages.slice(0, 40).map((message) => message.id), Array.from({ length: 40 }, (_, i) => 22 + i))
  assert.equal(messages[40].content, '新的提问')
  assert.equal(messages[41].content, '新的回复')
})

test('知识问答展示回答与已审核来源', async () => {
  const asked = []
  const harness = await loadScript('views/student/Knowledge.vue', { api: {
    searchKnowledge: async () => [], getConsent: async () => ({ agreed: true }),
    askKnowledge: async (content) => {
      asked.push(content)
      return {
        answer: '焦虑是常见反应，与临床焦虑不同。',
        sources: [{
          articleId: 3, version: 2, title: '焦虑障碍', category: '焦虑',
          manifestations: '持续紧张', assessmentGuide: '由专业人员评估', applicability: '成人',
          sourceName: '虚构来源', sourceUrl: 'https://example.org/ref', reviewerName: '审核人', reviewedOn: '2026-10-20'
        }],
        crisis: false, insufficient: false, degraded: false
      }
    }
  } })
  await harness.mount()
  harness.bindings.knowledgeInput.value = '焦虑和普通紧张有什么区别？'
  await harness.bindings.onAsk()
  assert.deepEqual(asked, ['焦虑和普通紧张有什么区别？'])
  const list = Array.from(harness.bindings.knowledgeMessages.value)
  assert.equal(list.length, 2)
  assert.equal(list[0].content, '焦虑和普通紧张有什么区别？')
  assert.equal(list[1].answer, '焦虑是常见反应，与临床焦虑不同。')
  assert.equal(list[1].sources[0].articleId, 3)
  assert.equal(list[1].degraded, false)
  assert.equal(harness.bindings.entries.value.length, 0, '问答结果不混入知识条目列表')
})

test('危机提示不带来源并可跳转危机资源页', async () => {
  const harness = await loadScript('views/student/Knowledge.vue', { api: {
    searchKnowledge: async () => [], getConsent: async () => ({ agreed: true }),
    askKnowledge: async () => ({
      answer: '请立即联系身边信任的人，拨打 12356 或 110/120。',
      sources: [], crisis: true, insufficient: false, degraded: false
    })
  } })
  await harness.mount()
  harness.bindings.knowledgeInput.value = '我不想活了'
  await harness.bindings.onAsk()
  const reply = Array.from(harness.bindings.knowledgeMessages.value)[1]
  assert.equal(reply.crisis, true)
  assert.equal(reply.sources.length, 0)
  harness.bindings.goCrisis()
  assert.deepEqual(harness.navigations, ['/student/crisis'])
})

test('知识问答完成后可清空记录，发送中不重复请求', async () => {
  const pending = deferred()
  let calls = 0
  const harness = await loadScript('views/student/Knowledge.vue', { api: {
    searchKnowledge: async () => [], getConsent: async () => ({ agreed: true }),
    askKnowledge: async () => { calls++; return pending.promise }
  } })
  await harness.mount()
  harness.bindings.knowledgeInput.value = '常见的心理困扰有哪些表现？'
  const ask = harness.bindings.onAsk()
  harness.bindings.knowledgeInput.value = '另一条问题'
  await harness.bindings.onAsk()
  pending.resolve({ answer: '迟到回答', sources: [], crisis: false, insufficient: false, degraded: false })
  await ask
  assert.equal(calls, 1)
  assert.equal(harness.bindings.knowledgeMessages.value.length, 2)
  harness.bindings.clearKnowledge()
  assert.equal(harness.bindings.knowledgeMessages.value.length, 0)
  assert.equal(harness.bindings.knowledgeSending.value, false)
})

test('知识问答请求失败时给出兜底提示，不伪造来源', async () => {
  const harness = await loadScript('views/student/Knowledge.vue', { api: {
    searchKnowledge: async () => [], getConsent: async () => ({ agreed: true }),
    askKnowledge: async () => { throw new Error('503') }
  } })
  await harness.mount()
  harness.bindings.knowledgeInput.value = '专业人员怎样评估抑郁？'
  await harness.bindings.onAsk()
  const reply = Array.from(harness.bindings.knowledgeMessages.value)[1]
  assert.match(reply.answer, /请求失败/)
  assert.equal(reply.sources.length, 0)
  assert.equal(reply.insufficient, false)
  assert.equal(harness.bindings.knowledgeSending.value, false)
})

test('聊天发送失败时撤回用户气泡并把内容放回输入框', async () => {
  const harness = await loadScript('views/student/Chat.vue', { api: {
    getChatHistory: async () => [],
    sendChat: async () => { throw Object.assign(new Error('请求过于频繁'), { businessCode: 1005 }) }
  } })
  await harness.mount()
  harness.bindings.input.value = '我最近很难受'
  await harness.bindings.onSend()
  assert.equal(harness.bindings.messages.value.length, 0)
  assert.equal(harness.bindings.input.value, '我最近很难受')
  assert.equal(harness.bindings.sending.value, false)
})

test('清空成功后迟到的发送回复和历史响应不再回填', async () => {
  const reply = deferred(), history = deferred()
  let reads = 0
  const h = await loadScript('views/student/Chat.vue', { api: {
    getChatHistory: async () => ++reads === 1 ? [] : history.promise,
    sendChat: async () => reply.promise,
    clearChatHistory: async () => {}
  } })
  await h.mount()
  h.bindings.input.value = '清空前的问题'
  const sending = h.bindings.onSend()
  const loading = h.bindings.loadHistory()
  await h.bindings.onClear()
  reply.resolve('迟到的回复')
  history.resolve([{ id: 1, role: 'USER', content: '迟到的历史' }])
  await Promise.all([sending, loading])
  assert.equal(h.bindings.messages.value.length, 0)
  assert.equal(h.bindings.sending.value, false)
  assert.equal(h.bindings.loadingHistory.value, false)
})

test('聊天在另一标签页被清空后重新读取且不恢复旧输入', async () => {
  const h = await loadScript('views/student/Chat.vue', { api: {
    getChatHistory: async () => [],
    sendChat: async () => { throw Object.assign(new Error('聊天记录已清空'), { businessCode: 1008 }) }
  } })
  await h.mount()
  h.bindings.input.value = '旧问题'
  await h.bindings.onSend()
  assert.equal(h.bindings.input.value, '')
  assert.equal(h.bindings.uncertainMessage.value, '')
  assert.equal(h.bindings.messages.value.length, 0)
})

test('切号离开聊天页会关闭清空弹框，旧确认即使迟到也不请求删除', async () => {
  const pending = deferred()
  let closed = false, deletes = 0
  const h = await loadScript('views/student/Chat.vue', {
    confirm: () => pending.promise,
    closeMessageBox: () => { closed = true },
    api: { clearChatHistory: async () => { deletes++ } }
  })
  const clearing = h.bindings.onClear()
  h.unmount()
  pending.resolve()
  await clearing
  assert.equal(deletes, 0)
  assert.equal(closed, true)
})

test('清空请求期间禁止发送新消息', async () => {
  const started = deferred(), clearing = deferred()
  let sends = 0
  const h = await loadScript('views/student/Chat.vue', { api: {
    getChatHistory: async () => [{ id: 1, role: 'USER', content: '旧记录' }],
    sendChat: async () => { sends++ },
    clearChatHistory: async () => { started.resolve(); return clearing.promise }
  } })
  await h.mount()
  const request = h.bindings.onClear()
  await started.promise
  assert.equal(h.bindings.clearing.value, true)
  h.bindings.input.value = '清空期间的新问题'
  await h.bindings.onSend()
  assert.equal(sends, 0)
  clearing.resolve()
  await request
  assert.equal(h.bindings.messages.value.length, 0)
  assert.equal(h.bindings.clearing.value, false)
})

test('知识提问收到同意失效后转为只读，仍保留可浏览的条目', async () => {
  const h = await loadScript('views/student/Knowledge.vue', { api: {
    getConsent: async () => ({ agreed: true }),
    searchKnowledge: async () => [{ articleId: 1 }],
    askKnowledge: async () => { throw Object.assign(new Error('需同意'), { businessCode: 1001 }) }
  } })
  await h.mount()
  const ui = h.bindings
  ui.knowledgeInput.value = '问题'
  await ui.onAsk()
  assert.equal(ui.consentAgreed.value, false)
  assert.equal(ui.knowledgeMessages.value.length, 0)
  assert.equal(ui.entries.value.length, 1)
  assert.equal(ui.knowledgeSending.value, false)
})

test('知识页后发起的搜索优先，旧关键词的结果不覆盖', async () => {
  const first = deferred(), second = deferred()
  const h = await loadScript('views/student/Knowledge.vue', { api: {
    searchKnowledge: async (keyword) => keyword === '旧词' ? first.promise : second.promise
  } })
  h.bindings.keyword.value = '旧词'
  const older = h.bindings.loadEntries()
  h.bindings.keyword.value = '新词'
  const newer = h.bindings.loadEntries()
  second.resolve([{ articleId: 2, title: '新词结果' }])
  await newer
  first.resolve([{ articleId: 1, title: '旧词结果' }])
  await older
  assert.deepEqual(h.bindings.entries.value.map((entry) => entry.articleId), [2])
  assert.equal(h.bindings.loading.value, false)
  assert.equal(h.bindings.failed.value, false)
})

test('同意状态查询遇到网络故障时保留登录并转到同意页', async () => {
  let me = 0
  const h = await loadScript('router/index.js', { api: {
    getMe: async () => { me++; return { id: 7, username: 's', role: 'STUDENT' } },
    getConsent: async () => { throw new Error('网络异常') }
  } })
  const guard = h.bindings.default.guard
  assert.equal(await guard({ path: '/student/tasks', meta: {} }), '/student/consent')
  assert.equal(await guard({ path: '/student/chat', meta: {} }), '/student/consent')
  assert.equal(me, 1, '查询失败不应清除已验证的登录')
})

test('从指定批次切换到最新报告时移除地址中的批次参数', async () => {
  let latest = 0
  const h = await loadScript('views/student/Report.vue', {
    route: { path: '/student/report', query: { batchId: 'b1' } },
    api: { getLatestAssessment: async () => { latest++; return { id: 73 } } }
  })
  await h.bindings.loadLatest()
  assert.equal(h.navigations.length, 1)
  assert.equal(h.navigations[0].path, '/student/report')
  assert.equal(h.navigations[0].query, undefined)
  assert.equal(latest, 0, '由路由变化后的监听统一加载最新报告')
})

test('发布截止时间换算为北京时间后提交', async () => {
  const sent = []
  const h = await loadScript('views/teacher/Tasks.vue', { api: {
    publishScreeningTask: async (payload) => { sent.push(payload) },
    getTeacherTasks: async () => ({ records: [], total: 0, current: 1 })
  } })
  const ui = h.bindings
  Object.assign(ui.form, { title: '期中筛查', classId: 10, deadline: '2026-12-20 18:30:00' })
  await ui.onPublish()
  assert.equal(sent.length, 1)
  assert.equal(sent[0].title, '期中筛查')
  assert.equal(sent[0].deadline, ui.toBeijingTime('2026-12-20 18:30:00'))
  // 东八区环境下换算前后应完全一致。
  if (new Date(2026, 0, 1).getTimezoneOffset() === -480) assert.equal(sent[0].deadline, '2026-12-20 18:30:00')
})

test('未签署同意的学生只能浏览知识条目，不显示提问区', async () => {
  const h = await loadScript('views/student/Knowledge.vue', { api: {
    searchKnowledge: async () => [{ articleId: 1, title: '条目' }],
    getConsent: async () => ({ agreed: false })
  } })
  await h.mount()
  assert.equal(h.bindings.consentAgreed.value, false)
  assert.equal(h.bindings.entries.value.length, 1)
  assert.equal(h.bindings.knowledgeMessages.value.length, 0)
})

test('同意状态查询失败时不显示提问区', async () => {
  const h = await loadScript('views/student/Knowledge.vue', { api: {
    searchKnowledge: async () => [],
    getConsent: async () => { throw new Error('网络异常') }
  } })
  await h.mount()
  assert.equal(h.bindings.consentAgreed.value, null)
})

test('学生端来源链接只允许 http 与 https', async () => {
  const harness = await loadScript('views/student/Knowledge.vue', { api: { searchKnowledge: async () => [] } })
  await harness.mount()
  const { safeSource } = harness.bindings
  assert.equal(safeSource('https://example.org/ref'), 'https://example.org/ref')
  assert.equal(safeSource('http://example.org/ref'), 'http://example.org/ref')
  assert.equal(safeSource('javascript:alert(1)'), null)
  assert.equal(safeSource('data:text/html,<script>'), null)
  assert.equal(safeSource('不是网址'), null)
})

test('路由守卫验证身份后回写用户 store，新标签页菜单不为空', async () => {
  const hydrated = []
  const harness = await loadScript('router/index.js', {
    api: { getMe: async () => ({ id: 7, username: 'admin', role: 'ADMIN' }) },
    userStore: { role: '', hydrate: (user) => hydrated.push(user) }
  })
  const result = await harness.bindings.default.guard({ path: '/admin/users', meta: { roles: ['ADMIN'] } })
  assert.equal(result, true)
  assert.deepEqual(hydrated, [{ id: 7, username: 'admin', role: 'ADMIN' }])
})

test('知情同意撤回成功后更新状态，失败则保留已同意状态', async () => {
  let shouldFail = false, withdrawals = 0
  const harness = await loadScript('views/student/Consent.vue', { api: {
    getConsent: async () => ({ agreed: true }),
    withdrawConsent: async () => { withdrawals++; if (shouldFail) throw new Error('撤回失败') }
  } })
  await harness.mount()
  assert.equal(harness.bindings.agreed.value, true)
  await harness.bindings.onWithdraw()
  assert.equal(harness.bindings.agreed.value, false)
  harness.bindings.agreed.value = true
  shouldFail = true
  await harness.bindings.onWithdraw()
  assert.equal(harness.bindings.agreed.value, true)
  assert.equal(withdrawals, 2)
})


test('未保存补充信息时不加载量表，保存失败保留输入',async()=>{
  let questionsLoaded=0
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,
    getScreeningIntake:async()=>({...savedIntake,saved:false,adultConfirmed:false}),
    getScaleQuestions:async()=>{questionsLoaded++;return questions('PHQ9')},
    saveScreeningIntake:async()=>{throw new Error('network')}}})
  await h.mount();assert.equal(h.bindings.canAnswer.value,false);assert.equal(questionsLoaded,0)
  h.bindings.intake.narrative='保留自述';h.bindings.intake.adultConfirmed=true;await h.bindings.saveIntake()
  assert.equal(h.bindings.intake.narrative,'保留自述');assert.equal(h.bindings.intakeSaved.value,false)
})

test('补充信息更改后必须保存再作答，拒绝共享仍可完成筛查',async()=>{
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,saveScreeningIntake:async(id,body)=>({...body,saved:true,locked:false})}})
  await h.mount();assert.equal(h.bindings.canAnswer.value,true)
  h.bindings.intake.impact='DECLINED';assert.equal(h.bindings.canAnswer.value,false)
  await h.bindings.saveIntake();assert.equal(h.bindings.canAnswer.value,true);assert.equal(h.bindings.intake.shareSummary,false)
})

test('共享撤回失败保留授权状态，成功后才改变显示',async()=>{
  let fail=true
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,getScreeningIntake:async()=>({...savedIntake,shareSummary:true}),
    setScreeningSharing:async()=>{if(fail)throw new Error('network')}}})
  await h.mount();await h.bindings.toggleSharing();assert.equal(h.bindings.intake.shareSummary,true)
  fail=false;await h.bindings.toggleSharing();assert.equal(h.bindings.intake.shareSummary,false)
})

test('编辑共享草稿不会改变已保存的授权状态', async () => {
  const h = await loadScript('views/student/Scale.vue', { api: {
    ...taskApi,
    getScreeningIntake: async () => ({ ...savedIntake, shareSummary: true }),
    saveScreeningIntake: async (_id, draft) => ({ ...draft, saved: true })
  } })
  await h.mount()
  h.bindings.intake.shareSummary = false
  assert.equal(h.bindings.savedShareSummary.value, true)
  await h.bindings.saveIntake()
  assert.equal(h.bindings.savedShareSummary.value, false)
})

test('未提供和不愿回答不被报告解释为没有影响或不需帮助',()=>{
  assert.equal(screening.contextText('impact','NOT_PROVIDED'),'未提供')
  assert.equal(screening.contextText('helpSeeking','DECLINED'),'未提供（不愿回答）')
  assert.equal(screening.contextText('impact','NONE'),'没有明显影响')
  assert.equal(screening.severityText('NONE'),'无或极轻')
})


test('共享预览使用已保存的两项，单独授权保留修改中的摘要', async () => {
  const h = await loadScript('views/student/Scale.vue', { api: {
    ...taskApi,
    getScreeningIntake: async () => ({ ...savedIntake, impact: 'SEVERE', duration: 'UNSURE' }),
    setScreeningSharing: async () => {},
    saveScreeningIntake: async (_id, draft) => ({ ...draft })
  } })
  await h.mount()
  const ui = h.bindings
  ui.intake.impact = 'NONE'
  assert.match(ui.savedSummaryText.value, /不确定.*严重影响/)
  await ui.toggleSharing()
  assert.equal(ui.savedShareSummary.value, true)
  assert.match(ui.savedSummaryText.value, /严重影响/)
  assert.equal(ui.intake.impact, 'NONE')
  await ui.saveIntake()
  assert.match(ui.savedSummaryText.value, /没有明显影响/)
})

test('共享请求期间的其他草稿不会被误标为已保存',async()=>{
  const pending=deferred()
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,setScreeningSharing:async()=>pending.promise}})
  await h.mount();const sharing=h.bindings.toggleSharing()
  h.bindings.intake.impact='SEVERE';pending.resolve();await sharing
  assert.equal(h.bindings.intakeDirty.value,true);assert.equal(h.bindings.canAnswer.value,false)
})

test('任务截止且补充信息有草稿时仍可按已保存授权状态切换共享',async()=>{
  const source=await readFile(new URL('../src/views/student/Scale.vue',import.meta.url),'utf8')
  assert.doesNotMatch(source.match(/<el-button[^>]*@click="toggleSharing"[^>]*>/)[0],/intakeDirty/)
  const calls=[]
  const h=await loadScript('views/student/Scale.vue',{api:{...taskApi,
    getStudentTask:async()=>({...assignedTask,closed:true}),
    setScreeningSharing:async(id,share)=>{calls.push([id,share])}}})
  await h.mount()
  h.bindings.intake.narrative='截止后仍保留的未保存自述'
  h.bindings.intake.shareSummary=true
  assert.equal(h.bindings.intakeDirty.value,true)
  assert.equal(h.bindings.canAnswer.value,false)
  await h.bindings.toggleSharing()
  assert.deepEqual(calls,[[42,true]])
  assert.equal(h.bindings.savedShareSummary.value,true)
  assert.equal(h.bindings.intake.narrative,'截止后仍保留的未保存自述')
  assert.equal(h.bindings.intakeDirty.value,true)
  h.bindings.intake.shareSummary=false
  await h.bindings.toggleSharing()
  assert.deepEqual(calls,[[42,true],[42,false]])
  assert.equal(h.bindings.savedShareSummary.value,false)
  assert.equal(h.bindings.intake.narrative,'截止后仍保留的未保存自述')
})


test('历史详情用报告 ID 替换批次定位，刷新还原所选报告并可切回最新', async () => {
  const h = await loadScript('views/student/Report.vue', { route: { query: { batchId: fixedBatch } } })
  await h.bindings.showReport(22)
  const target = h.navigations[0]
  assert.equal(target.query.assessmentId, '22')
  assert.equal(target.query.batchId, undefined)
  const refreshed = await loadScript('views/student/Report.vue', {
    route: target, api: { getAssessment: async id => ({ id }) }
  })
  await refreshed.mount()
  assert.equal(refreshed.bindings.latest.value.id, '22')
  await refreshed.bindings.loadLatest()
  assert.equal(refreshed.navigations[0].path, '/student/report')
  assert.equal(refreshed.navigations[0].query, undefined)
})

test('报告详情只展示最后选择的结果，旧安全提示不能迟到覆盖',async()=>{
  const a=deferred(),b=deferred()
  const h=await loadScript('views/student/Report.vue',{api:{getAssessment:id=>id===1?a.promise:b.promise}})
  const first=h.bindings.loadRouteReport(null,1),second=h.bindings.loadRouteReport(null,2)
  b.resolve({id:2,safetyConcern:true});await second;a.resolve({id:1,safetyConcern:false});await first
  assert.equal(h.bindings.latest.value.id,2);assert.equal(h.bindings.latest.value.safetyConcern,true)
})

test('指定批次时加载该轮报告，GAD-7 单份报告显示安全项尚未评估', async () => {
  const expected = { id: 73, ruleVersion: 'v1', safetyConcern: null }
  const h = await loadScript('views/student/Report.vue', { api: {
    getScreeningBatch: async id => { assert.equal(id, fixedBatch); return { assessmentId: 73 } },
    getAssessment: async id => { assert.equal(id, 73); return expected },
    getLatestAssessment: async () => ({ id: 99 })
  } })
  await h.bindings.loadRouteReport(fixedBatch)
  assert.equal(h.bindings.latest.value.id, 73)
  assert.equal(h.bindings.safetyText(expected), '尚未评估')
})

test('聊天响应丢失后读取已保存的消息且不会恢复为待发送草稿', async () => {
  let reads = 0
  const content = '我想和你聊一聊'
  const h = await loadScript('views/student/Chat.vue', { api: {
    getChatHistory: async () => ++reads === 1 ? [] : [{ id: 1, role: 'USER', content }],
    sendChat: async () => { throw new Error('连接中断') }
  } })
  await h.mount()
  h.bindings.input.value = content
  await h.bindings.onSend()
  assert.equal(h.bindings.input.value, '')
  assert.equal(h.bindings.uncertainMessage.value, content)
  assert.deepEqual(h.bindings.messages.value.map(message => message._id), ['server-1'])
})
