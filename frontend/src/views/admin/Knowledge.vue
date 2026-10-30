<template>
  <div class="knowledge-page">
    <div class="heading"><div><h2>心理知识内容</h2><p>维护来源和专业审核记录；仅当前版本已登记审核依据时可以启用。</p></div><el-button type="primary" :disabled="busy" @click="openCreate">新增知识内容</el-button></div>
    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent="loadList(1)">
        <el-form-item label="标题或类别"><el-input v-model="keyword" maxlength="80" clearable placeholder="输入标题或类别" /></el-form-item>
        <el-form-item label="启用状态"><el-select v-model="enabledFilter" clearable placeholder="全部" style="width:130px"><el-option label="启用" :value="true" /><el-option label="停用" :value="false" /></el-select></el-form-item>
        <el-form-item><el-button native-type="submit" :loading="loading">查询</el-button></el-form-item>
      </el-form>
      <el-alert v-if="listError" type="error" title="知识列表加载失败，请重新查询。" :closable="false" />
      <el-table v-loading="loading" :data="items" row-key="id" empty-text="暂无知识内容，请根据专业审核资料录入">
        <el-table-column prop="title" label="标题" min-width="210" /><el-table-column prop="category" label="类别" min-width="130" />
        <el-table-column label="内容版本" width="95"><template #default="{row}">v{{ row.currentVersion }}</template></el-table-column>
        <el-table-column label="审核登记" min-width="135"><template #default="{row}"><el-tag :type="row.reviewerName ? 'success' : 'warning'">{{ row.reviewerName ? '已登记审核依据' : '未登记审核' }}</el-tag></template></el-table-column>
        <el-table-column label="启用状态" width="90"><template #default="{row}"><el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag></template></el-table-column>
        <el-table-column prop="updatedAt" label="更新时间" min-width="170" />
        <el-table-column label="操作" min-width="180" fixed="right"><template #default="{row}"><el-button link type="primary" :disabled="busy" @click="openDetail(row.id)">查看与维护</el-button><el-button link type="primary" :disabled="busy" @click="openHistory(row)">历史版本</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="total" :current-page="page" :page-size="10" @current-change="loadList" />
    </el-card>

    <el-dialog v-model="detailVisible" title="当前知识内容" width="780px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy" @closed="closeDetail">
      <div v-loading="detailLoading">
        <el-alert v-if="detailError" type="error" title="内容读取失败，请关闭后重新打开。" :closable="false" />
        <template v-if="detail">
          <div class="heading"><div><h3>{{ detail.title }}</h3><p>{{ detail.category }} · v{{ detail.currentVersion }} · {{ detail.enabled ? '启用' : '停用' }}</p></div></div>
          <section><h4>常见表现</h4><p class="body-text">{{ detail.manifestations }}</p></section>
          <section><h4>专业评估说明</h4><p class="body-text">{{ detail.assessmentGuide }}</p></section>
          <section><h4>适用范围</h4><p class="body-text">{{ detail.applicability }}</p></section>
          <section><h4>内容来源</h4><a v-if="safeSource(detail.sourceUrl)" :href="safeSource(detail.sourceUrl)" target="_blank" rel="noopener noreferrer">{{ detail.sourceName }}</a><span v-else>{{ detail.sourceName }}</span><p class="body-text">{{ detail.sourceUrl }}</p></section>
          <section class="review-panel"><h4>本版本专业审核登记</h4>
            <template v-if="detail.reviewerName"><p>专业审核人：{{ detail.reviewerName }} · 审核日期：{{ detail.reviewedOn }}</p><p class="body-text">审核依据：{{ detail.reviewEvidence }}</p><p>登记管理员 ID：{{ detail.reviewRecordedBy }} · 登记时间：{{ detail.reviewRecordedAt }}</p></template>
            <p v-else>尚未登记专业审核依据，当前版本不能启用。</p>
          </section>
          <p class="hint">系统记录外部专业审核资料，不自动核验专业资质或资料真实性。审核登记后保留原记录；需要更正时保存新版本，再重新登记。</p>
        </template>
      </div>
      <template #footer><el-button :disabled="busy" @click="detailVisible=false">关闭</el-button><template v-if="detail"><el-button :disabled="busy || detailLoading" @click="openEdit">修订内容</el-button><el-button v-if="!detail.reviewerName" :disabled="busy || detailLoading" @click="openReview">登记专业审核</el-button><el-button :type="detail.enabled ? 'warning' : 'primary'" :disabled="busy || detailLoading || (!detail.enabled && !detail.reviewerName)" @click="changeStatus">{{ detail.enabled ? '停用本版本' : '启用本版本' }}</el-button></template></template>
    </el-dialog>

    <el-dialog v-model="editorVisible" :title="editingId ? '修订知识内容' : '新增知识内容'" width="760px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy">
      <el-alert v-if="editingId" type="warning" title="保存会生成新版本并自动停用。旧版本和审核保留，新版需要重新登记审核依据。" :closable="false" />
      <el-alert v-if="editorError" type="error" :title="editorError" :closable="false" />
      <el-form ref="editorRef" :model="form" :rules="contentRules" :disabled="busy" label-position="top" @submit.prevent="saveContent">
        <div class="two-columns"><el-form-item label="标题" prop="title"><el-input v-model="form.title" maxlength="120" /></el-form-item><el-form-item label="类别" prop="category"><el-input v-model="form.category" maxlength="80" placeholder="依专业审核资料填写" /></el-form-item></div>
        <el-form-item label="常见表现" prop="manifestations"><el-input v-model="form.manifestations" type="textarea" :rows="4" maxlength="5000" show-word-limit /></el-form-item>
        <el-form-item label="专业评估说明" prop="assessmentGuide"><el-input v-model="form.assessmentGuide" type="textarea" :rows="4" maxlength="5000" show-word-limit /></el-form-item>
        <el-form-item label="适用范围" prop="applicability"><el-input v-model="form.applicability" type="textarea" :rows="2" maxlength="1000" show-word-limit /></el-form-item>
        <el-form-item label="来源名称" prop="sourceName"><el-input v-model="form.sourceName" maxlength="200" /></el-form-item>
        <el-form-item label="来源网址" prop="sourceUrl"><el-input v-model="form.sourceUrl" maxlength="1000" placeholder="https://…" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="busy" @click="editorVisible=false">取消</el-button><el-button type="primary" :loading="busy" @click="saveContent">{{ editingId ? '保存为新版本' : '保存为停用内容' }}</el-button></template>
    </el-dialog>

    <el-dialog v-model="reviewVisible" title="登记本版本专业审核" width="580px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy">
      <p v-if="reviewTarget" class="hint">{{ reviewTarget.title }} · v{{ reviewTarget.currentVersion }}。请根据该版本的真实审核资料填写。</p>
      <el-alert v-if="reviewError" type="error" :title="reviewError" :closable="false" />
      <el-form ref="reviewRef" :model="reviewForm" :rules="reviewRules" :disabled="busy" label-position="top" @submit.prevent="saveReview">
        <el-form-item label="专业审核人" prop="reviewerName"><el-input v-model="reviewForm.reviewerName" maxlength="80" placeholder="外部专业审核人，不自动使用管理员姓名" /></el-form-item>
        <el-form-item label="审核日期" prop="reviewedOn"><el-date-picker v-model="reviewForm.reviewedOn" type="date" value-format="YYYY-MM-DD" :disabled-date="futureDate" style="width:100%" /></el-form-item>
        <el-form-item label="审核依据" prop="reviewEvidence"><el-input v-model="reviewForm.reviewEvidence" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="审核资料网址或文件编号，勿填写密码或学生个人信息" /></el-form-item>
      </el-form>
      <el-checkbox v-model="reviewConfirmed" :disabled="busy">我已核对审核资料与上述内容版本一致</el-checkbox>
      <template #footer><el-button :disabled="busy" @click="reviewVisible=false">取消</el-button><el-button type="primary" :loading="busy" :disabled="!reviewConfirmed" @click="saveReview">登记审核依据</el-button></template>
    </el-dialog>

    <el-dialog v-model="historyVisible" title="知识内容版本记录" width="820px" @closed="closeHistory">
      <p class="hint">{{ historyTitle }}。历史版本只读，不沿用其审核记录启用新正文。</p>
      <el-alert v-if="historyError" type="error" title="版本记录读取失败，请重新打开。" :closable="false" />
      <div v-loading="historyLoading"><el-collapse><el-collapse-item v-for="item in history" :key="item.id" :name="item.version" :title="`v${item.version} · ${item.title} · ${item.reviewerName ? '已登记审核依据' : '未登记审核'}`">
        <p>类别：{{ item.category }} · 录入管理员 ID：{{ item.createdBy }} · {{ item.createdAt }}</p>
        <h4>常见表现</h4><p class="body-text">{{ item.manifestations }}</p><h4>专业评估说明</h4><p class="body-text">{{ item.assessmentGuide }}</p><h4>适用范围</h4><p class="body-text">{{ item.applicability }}</p>
        <h4>来源</h4><p class="body-text">{{ item.sourceName }} · {{ item.sourceUrl }}</p>
        <div class="review-panel"><p>专业审核人：{{ item.reviewerName || '未登记' }} · 审核日期：{{ item.reviewedOn || '未登记' }}</p><p class="body-text">审核依据：{{ item.reviewEvidence || '未登记' }}</p><p v-if="item.reviewRecordedBy">登记管理员 ID：{{ item.reviewRecordedBy }} · {{ item.reviewRecordedAt }}</p></div>
      </el-collapse-item></el-collapse><el-empty v-if="!historyLoading && !historyError && !history.length" description="暂无版本记录" /></div>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="historyTotal" :current-page="historyPage" :page-size="10" @current-change="loadHistory" />
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminKnowledge, getAdminKnowledgeDetail, createAdminKnowledge, updateAdminKnowledge,
  recordKnowledgeReview, setKnowledgeStatus, getKnowledgeVersions } from '@/api'

const items=ref([]),total=ref(0),page=ref(1),keyword=ref(''),enabledFilter=ref(null),loading=ref(false),listError=ref(false),busy=ref(false)
const detailVisible=ref(false),detail=ref(null),detailLoading=ref(false),detailError=ref(false)
const editorVisible=ref(false),editingId=ref(null),editorRef=ref(),editorError=ref('')
const fields=['title','category','manifestations','assessmentGuide','applicability','sourceName','sourceUrl']
const form=reactive(Object.fromEntries(fields.map(key=>[key,''])))
let editingRevision=null,listSequence=0,detailSequence=0,historySequence=0,alive=true
const contentRules=Object.fromEntries(fields.map(key=>[key,[{required:true,whitespace:true,message:'请填写此项',trigger:'blur'}]]))
const reviewVisible=ref(false),reviewRef=ref(),reviewTarget=ref(null),reviewConfirmed=ref(false),reviewError=ref('')
const reviewForm=reactive({reviewerName:'',reviewedOn:'',reviewEvidence:''})
const reviewRules=Object.fromEntries(Object.keys(reviewForm).map(key=>[key,[{required:true,message:'请填写此项',trigger:'blur'}]]))
const historyVisible=ref(false),history=ref([]),historyTotal=ref(0),historyPage=ref(1),historyId=ref(null),historyTitle=ref(''),historyLoading=ref(false),historyError=ref(false)
const futureDate=date=>date.getTime()>new Date().setHours(23,59,59,999)
function safeSource(value) {
  try { const url=new URL(value);return ['http:','https:'].includes(url.protocol) && !url.username && !url.password ? url.href : null } catch { return null }
}
async function loadList(nextPage=1) {
  const sequence=++listSequence;loading.value=true;listError.value=false
  try { const data=await getAdminKnowledge({page:nextPage,size:10,keyword:keyword.value||undefined,enabled:typeof enabledFilter.value==='boolean'?enabledFilter.value:undefined})
    if(!alive || sequence!==listSequence)return
    items.value=data.records;total.value=data.total;page.value=data.current
  } catch { if(alive && sequence===listSequence){items.value=[];total.value=0;listError.value=true} }
  finally { if(alive && sequence===listSequence)loading.value=false }
}
async function openDetail(id) {
  const sequence=++detailSequence;detailVisible.value=true;detail.value=null;detailLoading.value=true;detailError.value=false
  try { const data=await getAdminKnowledgeDetail(id);if(alive && sequence===detailSequence)detail.value=data }
  catch { if(alive && sequence===detailSequence)detailError.value=true }
  finally { if(alive && sequence===detailSequence)detailLoading.value=false }
}
function closeDetail(){++detailSequence;detail.value=null;detailLoading.value=false}
function openCreate(){editingId.value=null;editingRevision=null;fields.forEach(key=>form[key]='');editorError.value='';editorRef.value?.clearValidate();editorVisible.value=true}
function openEdit(){if(!detail.value)return;editingId.value=detail.value.id;editingRevision=detail.value.revision;fields.forEach(key=>form[key]=detail.value[key]);editorError.value='';editorRef.value?.clearValidate();editorVisible.value=true}
async function saveContent() {
  if(busy.value)return
  try { if(!await editorRef.value?.validate() || busy.value)return }catch{return}
  busy.value=true;editorError.value=''
  try { const payload={...form};if(editingId.value)payload.expectedRevision=editingRevision
    const data=editingId.value ? await updateAdminKnowledge(editingId.value,payload) : await createAdminKnowledge(payload)
    if(!alive)return
    detail.value=data;detailVisible.value=true;detailError.value=false;editorVisible.value=false
    ElMessage.success('内容已保存并停用，请登记当前版本专业审核依据');await loadList(1)
  } catch(error){if(alive)editorError.value=error.message||'保存失败，草稿已保留，请重新读取并核对当前版本'}
  finally {busy.value=false}
}
function openReview() {
  if(!detail.value || detail.value.reviewerName)return
  reviewTarget.value={...detail.value};Object.assign(reviewForm,{reviewerName:'',reviewedOn:'',reviewEvidence:''});reviewError.value='';reviewConfirmed.value=false;reviewRef.value?.clearValidate();reviewVisible.value=true
}
async function saveReview() {
  if(busy.value || !reviewTarget.value || !reviewConfirmed.value)return
  try { if(!await reviewRef.value?.validate() || busy.value)return }catch{return}
  busy.value=true;reviewError.value=''
  try {const data=await recordKnowledgeReview(reviewTarget.value.id,{...reviewForm,expectedRevision:reviewTarget.value.revision})
    if(!alive)return;detail.value=data;reviewVisible.value=false;ElMessage.success('专业审核依据已登记，内容仍为停用');await loadList(page.value)
  }catch(error){if(alive)reviewError.value=error.message||'登记失败，输入已保留，请重新读取并核对当前版本'}finally{busy.value=false}
}
async function changeStatus() {
  if(busy.value || !detail.value)return
  const target={...detail.value};busy.value=true
  try {await ElMessageBox.confirm(`${target.enabled?'停用':'启用'}“${target.title}”的 v${target.currentVersion}？`,'确认启用状态',{confirmButtonText:'确认',cancelButtonText:'取消'})
    const data=await setKnowledgeStatus(target.id,{expectedRevision:target.revision,enabled:!target.enabled})
    if(!alive)return;detail.value=data;ElMessage.success(data.enabled?'当前版本已启用':'当前版本已停用');await loadList(page.value)
  }catch(error){if(alive && error instanceof Error){detail.value=null;detailError.value=true}}
  finally{busy.value=false}
}
async function openHistory(row){historyId.value=row.id;historyTitle.value=row.title;historyVisible.value=true;await loadHistory(1)}
async function loadHistory(nextPage=1) {
  const sequence=++historySequence,id=historyId.value;history.value=[];historyLoading.value=true;historyError.value=false
  try {const data=await getKnowledgeVersions(id,{page:nextPage,size:10});if(!alive||sequence!==historySequence)return;history.value=data.records;historyTotal.value=data.total;historyPage.value=data.current}
  catch{if(alive&&sequence===historySequence){historyError.value=true;historyTotal.value=0}}finally{if(alive&&sequence===historySequence)historyLoading.value=false}
}
function closeHistory(){++historySequence;history.value=[];historyLoading.value=false}
onMounted(()=>loadList(1))
onBeforeUnmount(()=>{alive=false;++listSequence;++detailSequence;++historySequence})
</script>

<style scoped>
.knowledge-page{max-width:1440px;margin:0 auto}.heading{display:flex;align-items:center;justify-content:space-between;gap:18px;margin-bottom:20px}h2{margin:0 0 8px;font-size:22px}h3{margin:0 0 8px;font-size:20px}h4{margin:16px 0 8px}p{margin:4px 0;color:#606266;line-height:1.8}.body-text{white-space:pre-wrap;overflow-wrap:anywhere}.hint{font-size:13px;margin:12px 0}.review-panel{background:#f4f7fb;padding:12px 16px;margin-top:18px;border-radius:6px}.review-panel h4{margin-top:0}.two-columns{display:grid;grid-template-columns:1fr 1fr;gap:16px}.pagination{margin-top:20px;justify-content:flex-end}a{color:#337ecc}.el-alert{margin-bottom:16px}
</style>
