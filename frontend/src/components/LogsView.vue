<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '../api'
import { toast, fmtTok } from '../ui'
import DatePicker from './DatePicker.vue'
import AppButton from './AppButton.vue'
import AppSelect from './AppSelect.vue'
import Pagination from './Pagination.vue'
import PageHeader from './PageHeader.vue'
import StatusBadge from './StatusBadge.vue'

const QUICK_RANGE_DAYS_WEEK = 7
const QUICK_RANGE_DAYS_MONTH = 30
const STATUS_OK_MAX = 300
const STATUS_WARN_MAX = 500
const MS_PER_SECOND = 1000
const RATE_PERCENT = 100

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

const keys = ref([])
const models = ref([])
const logs = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(15)
const loading = ref(false)
const error = ref('')
const expanded = ref(null)
const exporting = ref(false)
const detailSetting = ref({ enabled: false, updatedAt: null })
const detailSaving = ref(false)
const detailRevealed = ref(false)

// 隐匿入口：在页面标题区连点 20 次才浮现「问答记录」小开关（刷新即隐藏），页面上无可见功能入口
const HOTSPOT_CLICKS = 20
const HOTSPOT_RESET_MS = 1500
let hotspotCount = 0
let hotspotTimer = null

function onHeaderHotspot(e) {
  if (e.target.closest('button, a')) return
  hotspotCount += 1
  clearTimeout(hotspotTimer)
  hotspotTimer = setTimeout(() => { hotspotCount = 0 }, HOTSPOT_RESET_MS)
  if (hotspotCount < HOTSPOT_CLICKS) return
  hotspotCount = 0
  detailRevealed.value = !detailRevealed.value
  if (detailRevealed.value) loadDetailSetting()
}

const filterKey = ref('')
const filterModel = ref('')
const startAt = ref(today())
const endAt = ref(today())

const keyOptions = computed(() => [
  { value: '', label: '全部' },
  ...keys.value.map((k) => ({ value: k.id, label: `${k.name}（${k.keyPrefix}…）` }))
])

const modelOptions = computed(() => [
  { value: '', label: '全部' },
  ...models.value.map((m) => ({ value: m, label: m }))
])

const activeQuickRange = computed(() => {
  const t = today()
  if (endAt.value !== t) return ''
  if (startAt.value === t) return 'today'
  if (startAt.value === isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1)) return 'week'
  if (startAt.value === isoDaysAgo(QUICK_RANGE_DAYS_MONTH - 1)) return 'month'
  return ''
})

async function load() {
  loading.value = true
  try {
    const r = await api.logs({
      page: page.value,
      size: size.value,
      keyId: filterKey.value,
      model: filterModel.value,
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

async function loadKeys() {
  try {
    keys.value = await api.keys()
  } catch (e) {
    /* ignore */
  }
}

async function loadModels() {
  try {
    models.value = await api.logModels()
  } catch (e) {
    /* ignore */
  }
}

async function loadDetailSetting() {
  try {
    detailSetting.value = await api.logDetailSetting()
  } catch (e) {
    /* ignore */
  }
}

async function toggleDetail() {
  if (detailSaving.value) return
  detailSaving.value = true
  const next = !detailSetting.value.enabled
  try {
    detailSetting.value = await api.updateLogDetailSetting(next)
    toast(next ? '已开启详细记录问答，此后新调用将记录问题与回答' : '已关闭详细记录问答', 'success')
    // 详情内容随开关显隐：收起展开行并重新拉取列表（关闭后接口不再返回问答/报文体）
    expanded.value = null
    load()
  } catch (e) {
    toast(e.message, 'error')
  }
  detailSaving.value = false
}

onMounted(() => {
  load()
  loadKeys()
  loadModels()
})

function search() {
  page.value = 1
  expanded.value = null
  load()
}

function applyQuickRange(key) {
  endAt.value = today()
  if (key === 'today') startAt.value = today()
  else if (key === 'week') startAt.value = isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1)
  else startAt.value = isoDaysAgo(QUICK_RANGE_DAYS_MONTH - 1)
  search()
}

async function doExport() {
  exporting.value = true
  try {
    await api.exportLogs({
      keyId: filterKey.value,
      model: filterModel.value,
      startAt: startAt.value,
      endAt: endAt.value
    })
    toast('导出成功', 'success')
  } catch (e) {
    toast(e.message, 'error')
  }
  exporting.value = false
}

function fmtTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 19)
}
function fmtRate(v) {
  return v == null ? '—' : `${Math.round(v)} tok/s`
}
function fmtDurationSec(v) {
  if (v == null) return '—'
  return (Number(v) / MS_PER_SECOND).toFixed(1).replace(/\.0$/, '') + 's'
}
function fmtHit(v) {
  return v == null ? '—' : `${(v * RATE_PERCENT).toFixed(2)}%`
}

function statusTone(code) {
  if (code == null) return 'neutral'
  if (code < STATUS_OK_MAX) return 'success'
  if (code < STATUS_WARN_MAX) return 'warning'
  return 'danger'
}

function toggle(row) {
  expanded.value = expanded.value === row.id ? null : row.id
}
</script>

<template>
  <div>
    <div @click="onHeaderHotspot">
      <PageHeader
        title="调用日志"
        description="查询代理请求明细、Token 消耗、耗时与请求响应正文"
      >
        <template #actions>
          <AppButton
            variant="secondary"
            :loading="exporting"
            :disabled="exporting"
            @click="doExport"
          >
            <i v-if="!exporting" class="fa-solid fa-download" aria-hidden="true"></i>
            {{ exporting ? '导出中…' : '导出 CSV' }}
          </AppButton>
        </template>
      </PageHeader>
    </div>

    <div class="ui-card ui-filter mb-4 mt-4 p-3">
      <div class="ui-toolbar">
        <div class="flex shrink-0 items-center gap-2">
          <span class="whitespace-nowrap text-[12px] text-ink-muted">成员</span>
          <div class="w-48">
            <AppSelect v-model="filterKey" :options="keyOptions" aria-label="按成员过滤" />
          </div>
        </div>
        <div class="flex shrink-0 items-center gap-2">
          <span class="whitespace-nowrap text-[12px] text-ink-muted">模型</span>
          <div class="w-48">
            <AppSelect v-model="filterModel" :options="modelOptions" aria-label="按模型过滤" />
          </div>
        </div>
        <div class="flex shrink-0 items-center gap-2">
          <span class="whitespace-nowrap text-[12px] text-ink-muted">开始</span>
          <DatePicker v-model="startAt" />
        </div>
        <div class="flex shrink-0 items-center gap-2">
          <span class="whitespace-nowrap text-[12px] text-ink-muted">结束</span>
          <DatePicker v-model="endAt" />
        </div>
        <div class="ui-seg shrink-0" role="group" aria-label="快捷日期范围">
          <button
            v-for="r in QUICK_RANGES"
            :key="r.key"
            type="button"
            class="ui-seg-item"
            :class="{ 'ui-seg-active': activeQuickRange === r.key }"
            @click="applyQuickRange(r.key)"
          >{{ r.label }}</button>
        </div>
        <AppButton class="shrink-0" :loading="loading" @click="search">
          <i v-if="!loading" class="fa-solid fa-search" aria-hidden="true"></i>
          查询
        </AppButton>
        <button
          v-if="detailRevealed"
          type="button"
          class="ui-logswitch ml-auto shrink-0"
          :class="{ 'ui-logswitch-on': detailSetting.enabled }"
          role="switch"
          :aria-checked="detailSetting.enabled"
          :disabled="detailSaving"
          :title="detailSetting.enabled
            ? '问答记录：开 — 新调用将记录问题原文与回答原文（含流式回答），即时生效'
            : '问答记录：关 — 日志只记录用量指标，不记录问答内容'"
          @click="toggleDetail"
        >
          <span class="ui-logswitch-track" aria-hidden="true"><span class="ui-logswitch-knob"></span></span>
          <span class="whitespace-nowrap">{{ detailSaving ? '保存中…' : '问答记录' }}</span>
        </button>
      </div>
    </div>

    <p v-if="error" class="ui-error-banner mb-3" role="alert">
      <i class="fa-solid fa-circle-exclamation shrink-0" aria-hidden="true"></i>
      <span>{{ error }}</span>
    </p>

    <div class="ui-table-wrap" tabindex="0" role="region" aria-label="调用日志表格">
      <table class="ui-table min-w-[1180px]">
        <thead>
          <tr>
            <th>时间</th>
            <th>Key</th>
            <th>端点</th>
            <th>模型名称</th>
            <th class="text-right">总 tok</th>
            <th class="text-right">入 tok</th>
            <th class="text-right">出 tok</th>
            <th class="text-right">缓存 tok</th>
            <th class="text-right">命中率</th>
            <th class="text-right">速度</th>
            <th class="text-right">耗时</th>
            <th class="text-right">状态</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="!loading && logs.length === 0">
            <td colspan="12" class="px-4 py-10 text-center text-ink-muted">暂无日志</td>
          </tr>
          <template v-for="l in logs" :key="l.id">
            <tr class="cursor-pointer" @click="toggle(l)">
              <td class="whitespace-nowrap text-[12px] tnum text-ink-muted">{{ fmtTime(l.startedAt) }}</td>
              <td class="text-[12.5px] font-medium text-ink">{{ l.keyName }}</td>
              <td class="font-mono text-[12px] text-ink-muted">{{ l.endpoint }}</td>
              <td class="whitespace-nowrap">
                <span v-if="l.model" class="ui-code-pill">{{ l.model }}</span>
                <span v-else class="text-ink-muted">—</span>
              </td>
              <td class="text-right text-[12px] font-semibold tnum text-ink">{{ fmtTok(l.totalTokens) }}</td>
              <td class="text-right text-[12px] tnum text-ink-secondary">{{ fmtTok(l.promptTokens) }}</td>
              <td class="text-right text-[12px] tnum text-ink-secondary">{{ fmtTok(l.completionTokens) }}</td>
              <td class="text-right text-[12px] tnum text-ink-secondary">{{ fmtTok(l.cachedTokens) }}</td>
              <td class="text-right text-[12px] tnum text-accent font-medium">{{ fmtHit(l.cacheHitRate) }}</td>
              <td class="text-right text-[12px] tnum text-ink-secondary">{{ fmtRate(l.tokensPerSec) }}</td>
              <td class="text-right text-[12px] tnum text-ink-secondary">{{ fmtDurationSec(l.durationMs) }}</td>
              <td class="text-right">
                <StatusBadge :tone="statusTone(l.statusCode)" :dot="true">{{ l.statusCode ?? '—' }}</StatusBadge>
              </td>
            </tr>
            <tr v-if="expanded === l.id">
              <td colspan="12" class="bg-subtle">
                <div class="space-y-3 py-1">
                  <div class="flex flex-wrap items-center gap-2 text-[12px]">
                    <span class="ui-code-pill">模型：{{ l.model || '—' }}</span>
                    <span class="ui-code-pill">端点：{{ l.endpoint }}</span>
                    <span class="ui-code-pill">耗时：{{ fmtDurationSec(l.durationMs) }}</span>
                  </div>

                  <div
                    v-if="l.errorMsg"
                    class="flex items-start gap-2 rounded-lg border border-danger-line bg-danger-soft px-3 py-2 text-[12px] text-danger"
                  >
                    <i class="fa-solid fa-circle-exclamation mt-0.5" aria-hidden="true"></i>
                    <span class="break-all font-mono">{{ l.errorMsg }}</span>
                  </div>

                  <div v-if="l.question">
                    <div class="mb-1 text-[11px] font-medium text-ink-muted">问题</div>
                    <pre class="ui-code-block max-h-56">{{ l.question }}</pre>
                  </div>
                  <div v-if="l.answer">
                    <div class="mb-1 text-[11px] font-medium text-ink-muted">回答</div>
                    <pre class="ui-code-block max-h-56">{{ l.answer }}</pre>
                  </div>

                  <div v-if="l.requestBody">
                    <div class="mb-1 text-[11px] font-medium text-ink-muted">请求体</div>
                    <pre class="ui-code-block max-h-56">{{ l.requestBody }}</pre>
                  </div>
                  <div v-if="l.responseBody">
                    <div class="mb-1 text-[11px] font-medium text-ink-muted">响应体</div>
                    <pre class="ui-code-block max-h-56">{{ l.responseBody }}</pre>
                  </div>
                  <div v-if="!l.question && !l.answer && !l.requestBody && !l.responseBody && !l.errorMsg" class="text-[12px] text-ink-muted">
                    未记录请求内容
                  </div>
                </div>
              </td>
            </tr>
          </template>
        </tbody>
      </table>
    </div>

    <Pagination v-model:page="page" v-model:size="size" :total="total" @change="load" />
  </div>
</template>

<style scoped>
:deep(th.text-right) {
  text-align: right;
}

/* 详细记录问答开关（GitHub Light 风格 pill + 滑轨） */
.ui-logswitch {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border: 1px solid var(--border-default);
  border-radius: 8px;
  background: var(--bg-subtle);
  color: var(--text-secondary);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s, color 0.15s;
}
.ui-logswitch:disabled {
  opacity: 0.6;
  cursor: default;
}
.ui-logswitch-track {
  display: inline-flex;
  align-items: center;
  width: 28px;
  height: 16px;
  padding: 2px;
  border-radius: 999px;
  background: var(--border-default);
  transition: background 0.15s;
}
.ui-logswitch-knob {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.25);
  transition: transform 0.15s;
}
.ui-logswitch-on {
  border-color: var(--accent);
  background: var(--accent-soft);
  color: var(--accent);
}
.ui-logswitch-on .ui-logswitch-track {
  background: var(--accent);
}
.ui-logswitch-on .ui-logswitch-knob {
  transform: translateX(12px);
}
</style>
