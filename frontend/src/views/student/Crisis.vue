<template>
  <div class="crisis-page">
    <el-card>
      <h3 class="title">危机求助资源</h3>
      <p class="intro">如果你或身边的人正处于心理危机之中，请立即寻求帮助。你并不孤单，有人愿意倾听和支持你。</p>

      <div class="resources">
        <el-card v-for="r in resources" :key="r.name" class="res" shadow="hover">
          <h4>{{ r.name }}</h4>
          <p class="phone">{{ r.phone }}</p>
          <p class="desc">{{ r.desc }}</p>
        </el-card>
      </div>

      <el-alert
        class="urgent"
        type="error"
        :closable="false"
        show-icon
        title="紧急情况"
        description="如果你正处于危险之中，或担心自己/他人可能立即受到伤害，请立刻拨打 110（报警）或 120（急救），或立即联系身边的家人、老师、辅导员。"
      />
    </el-card>
  </div>
</template>

<script setup>
const resources = [
  {
    name: '全国心理援助热线',
    phone: '12356',
    desc: '全国统一心理援助热线，提供 24 小时心理支持与危机干预服务。'
  },
  {
    name: '北京心理危机研究与干预中心',
    phone: '010-82951332',
    desc: '提供专业心理危机干预与咨询服务。'
  },
  {
    name: '学校心理中心',
    phone: '请咨询辅导员',
    desc: '学校心理健康教育与咨询中心，可预约一对一面谈（开放时间以学校通知为准）。'
  },
  {
    name: '紧急求助',
    phone: '110 / 120',
    desc: '遇到危及生命或人身安全的紧急情况，请立即拨打报警或急救电话。'
  }
]
</script>

<style scoped>
.crisis-page {
  max-width: 860px;
  margin: 0 auto;
}
.title {
  text-align: center;
  margin-bottom: 8px;
}
.intro {
  text-align: center;
  color: #606266;
  margin-bottom: 24px;
}
.resources {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 16px;
}
.res h4 {
  margin-bottom: 8px;
}
.phone {
  color: #409eff;
  font-size: 18px;
  font-weight: 600;
  margin-bottom: 8px;
}
.desc {
  color: #909399;
  font-size: 13px;
  line-height: 1.6;
}
.urgent {
  margin-top: 24px;
}
</style>
