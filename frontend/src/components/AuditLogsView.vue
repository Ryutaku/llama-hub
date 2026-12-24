<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '../api'
import DatePicker from './DatePicker.vue'
import AppButton from './AppButton.vue'
import Pagination from './Pagination.vue'
import PageHeader from './PageHeader.vue'
import StatusBadge from './StatusBadge.vue'

const QUICK_RANGE_DAYS_WEEK = 7
const QUICK_RANGE_DAYS_MONTH = 30

const QUICK_RANGES = [
  { key: 'today', label: '今天' },
  { key: 'week', label: `近 ${QUICK_RANGE_DAYS_WEEK} 天` },
  { key: 'month', label: `近 ${QUICK_RANGE_DAYS_MONTH} 天` }
]

function fmtDate(d) {
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

function today() {
  return fmtDate(new Date())
}

function isoDaysAgo(n) {
  const d = new Date()
  d.setDate(d.getDate() - n)
  return fmtDate(d)
}

const startAt = ref(today())
const endAt = ref(today())
const logs = ref([])

const activeQuickRange = computed(() => {
  const t = today()
  if (endAt.value !== t) return ''
  if (startAt.value === t) return 'today'
  if (startAt.value === isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1)) return 'week'
  if (startAt.value === isoDaysAgo(QUICK_RANGE_DAYS_MONTH - 1)) return 'month'
  return ''
})
const total = ref(0)
const page = ref(1)
const size = ref(15)
const loading = ref(false)
const error = ref('')

const ACTIONS = {
  LOGIN_OK: { label: '登录成功', tone: 'success' },
  LOGIN_FAIL: { label: '登录失败', tone: 'danger' },
  LOGOUT: { label: '登出', tone: 'neutral' },
  PASSWORD_CHANGE: { label: '修改密码', tone: 'warning' },
  KEY_CREATE: { label: '创建 Key', tone: 'info' },
  KEY_UPDATE: { label: '更新 Key', tone: 'info' },
  KEY_DELETE: { label: '删除 Key', tone: 'danger' },
  KEY_REVEAL: { label: '查看 Key', tone: 'info' },
  KEY_RECOVER: { label: '恢复 Key', tone: 'warning' },
  ROUTE_CREATE: { label: '新增路由', tone: 'info' },
  ROUTE_UPDATE: { label: '更新路由', tone: 'warning' },
  ROUTE_DELETE: { label: '删除路由', tone: 'danger' },
  ROUTE_TEST: { label: '测试路由', tone: 'neutral' },
  DEFAULT_UPSTREAM_UPDATE: { label: '更新默认上游', tone: 'warning' },
  DEFAULT_UPSTREAM_TEST: { label: '测试默认上游', tone: 'neutral' },
  CONFIG_CHANGE: { label: '配置变更', tone: 'warning' },
  MODEL_START: { label: '启动模型', tone: 'success' },
  MODEL_STOP: { label: '停止模型', tone: 'warning' },
  MODEL_CONFIG_CHANGE: { label: '模型参数变更', tone: 'warning' },
  MODEL_SNAPSHOT: { label: '服务器快照', tone: 'info' }
}

const UNKNOWN_ACTION = { label: '—', tone: 'neutral' }

async function load() {
  loading.value = true
  try {
    const r = await api.auditLogs({
      page: page.value,
      size: size.value,
      startAt: startAt.value,
      endAt: endAt.value
    })
    logs.value = r.content
    total.value = r.total
    error.value = ''
  } catch (e) {
    error.value = e.message
  }
  loading.value = false
}
onMounted(load)

function search() {
  page.value = 1
  load()
}

function applyQuickRange(key) {
  endAt.value = today()
  if (key === 'today') startAt.value = today()
  else if (key === 'week') startAt.value = isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1)
  else startAt.value = isoDaysAgo(QUICK_RANGE_DAYS_MONTH - 1)
  search()
}

function fmtTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 19)
}

function actionInfo(a) {
  return ACTIONS[a] || { ...UNKNOWN_ACTION, label: a }
}
</script>

<template>
  <div>
    <PageHeader
      title="审计日志"
      description="记录登录、改密与 API Key 变更等管理端敏感操作"
    />

    <div class="ui-card ui-filter mb-4 mt-4 p-3">
      <div class="ui-toolbar">
        <div class="ui-seg" role="group" aria-label="快捷日期范围">
          <button
            v-for="r in QUICK_RANGES"
            :key="r.key"
            type="button"
            class="ui-seg-item"
            :class="{ 'ui-seg-active': activeQuickRange === r.key }"
            @click="applyQuickRange(r.key)"
          >{{ r.label }}</button>
        </div>
        <div class="flex items-center gap-2">
          <span class="text-[12px] text-ink-muted">开始</span>
          <DatePicker v-model="startAt" />
        </div>
        <div class="flex items-center gap-2">
          <span class="text-[12px] text-ink-muted">结束</span>
          <DatePicker v-model="endAt" />
        </div>
        <AppButton :loading="loading" @click="search">
          <i v-if="!loading" class="fa-solid fa-search" aria-hidden="true"></i>
          查询
        </AppButton>
      </div>
    </div>

    <p v-if="error" class="ui-error-banner mb-3" role="alert">
      <i class="fa-solid fa-circle-exclamation shrink-0" aria-hidden="true"></i>
      <span>{{ error }}</span>
    </p>

    <div class="ui-table-wrap" tabindex="0" role="region" aria-label="审计日志表格">
      <table class="ui-table min-w-[760px]">
        <thead>
          <tr>
            <th>时间</th>
            <th>用户</th>
            <th>动作</th>
            <th>目标</th>
            <th>详情</th>
            <th>来源 IP</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="!loading && logs.length === 0">
            <td colspan="6" class="px-4 py-10 text-center text-ink-muted">暂无记录</td>
          </tr>
          <tr v-for="l in logs" :key="l.id">
            <td class="whitespace-nowrap text-[12px] tnum text-ink-muted">{{ fmtTime(l.createdAt) }}</td>
            <td class="text-[12px]">{{ l.username }}</td>
            <td>
              <StatusBadge :tone="actionInfo(l.action).tone" :dot="true">{{ actionInfo(l.action).label }}</StatusBadge>
            </td>
            <td class="text-[12px] text-ink-muted">{{ l.target || '—' }}</td>
            <td class="break-all text-[12px] text-ink-muted">{{ l.detail || '—' }}</td>
            <td class="text-[12px] tnum text-ink-muted">{{ l.ip || '—' }}</td>
          </tr>
        </tbody>
      </table>
    </div>

    <Pagination v-model:page="page" v-model:size="size" :total="total" @change="load" />
  </div>
</template>
