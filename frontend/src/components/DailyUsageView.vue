<script setup>
import { ref, onMounted, computed, watch } from 'vue'
import { api } from '../api'
import { fmtTok } from '../ui'
import DatePicker from './DatePicker.vue'
import AppSelect from './AppSelect.vue'

const QUICK_RANGE_DAYS_WEEK = 7
const QUICK_RANGE_DAYS_MONTH = 30
const MIN_BAR_PERCENT = 1.5

const QUICK_RANGES = [
  { key: 'week', label: `近 ${QUICK_RANGE_DAYS_WEEK} 天` },
  { key: 'month', label: `近 ${QUICK_RANGE_DAYS_MONTH} 天` },
  { key: 'thisMonth', label: '本月' }
]

function fmtDate(d) {
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

function isoDaysAgo(n) {
  const d = new Date()
  d.setDate(d.getDate() - n)
  return fmtDate(d)
}

function monthStart() {
  const d = new Date()
  return fmtDate(new Date(d.getFullYear(), d.getMonth(), 1))
}

const keys = ref([])
const filterKey = ref('')

const keyOptions = computed(() => [
  { value: '', label: '全部' },
  ...keys.value.map((k) => ({ value: k.id, label: `${k.name}（${k.keyPrefix}…）` }))
])
const startAt = ref(isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1))
const endAt = ref(isoDaysAgo(0))
const result = ref(null)

// 每个预设的区间算法只写一处：点击填值与判态共用
function rangeFor(key) {
  const end = isoDaysAgo(0)
  if (key === 'week') return { start: isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1), end }
  if (key === 'month') return { start: isoDaysAgo(QUICK_RANGE_DAYS_MONTH - 1), end }
  return { start: monthStart(), end }
}

// 最近一次点击的预设：区间重合时（如每月 30 日「近 30 天」与「本月」同区间）以点击为准
const lastPreset = ref('week')

function matchesPreset(key) {
  const r = rangeFor(key)
  return r.start === startAt.value && r.end === endAt.value
}

const activeQuickRange = computed(() => {
  if (lastPreset.value && matchesPreset(lastPreset.value)) return lastPreset.value
  const hit = QUICK_RANGES.find((r) => matchesPreset(r.key))
  return hit ? hit.key : ''
})
const loading = ref(false)
const error = ref('')

const items = computed(() => result.value?.items || [])
const total = computed(() => result.value?.total || null)
const maxTokens = computed(() => Math.max(1, ...items.value.map(i => Number(i.totalTokens) || 0)))

async function loadKeys() {
  try {
    keys.value = await api.keys()
  } catch (e) {
    /* ignore */
  }
}

async function search() {
  loading.value = true
  error.value = ''
  try {
    result.value = await api.dailyStats({
      keyId: filterKey.value,
      startAt: startAt.value,
      endAt: endAt.value
    })
  } catch (e) {
    error.value = e.message
  }
  loading.value = false
}

onMounted(() => {
  loadKeys()
  search()
})

function applyQuickRange(key) {
  const r = rangeFor(key)
  startAt.value = r.start
  endAt.value = r.end
  lastPreset.value = key
}

// 筛选条件变化即时查询，无需查询按钮
watch([filterKey, startAt, endAt], search)

function barWidth(v) {
  const pct = (Number(v) || 0) / maxTokens.value * 100
  return `${Math.max(MIN_BAR_PERCENT, pct)}%`
}
function fmtInt(n) {
  return n == null ? '—' : Number(n).toLocaleString()
}
function fmtPct(v) {
  return v == null ? '—' : `${v}%`
}
</script>

<template>
  <div>
    <div class="mb-4 grid grid-cols-2 gap-3.5 lg:grid-cols-4">
      <div class="ui-card ui-kpi p-4" style="--kpi-accent: var(--accent);">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] font-medium text-ink-muted">总请求次数</span>
          <span class="ui-icon-well h-7 w-7 bg-accent-soft text-accent">
            <i class="fa-solid fa-arrows-left-right text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-2.5 text-[24px] font-semibold leading-none tracking-[-0.025em] tnum text-ink">
          {{ fmtInt(total?.count) }}
        </div>
      </div>
      <div class="ui-card ui-kpi p-4" style="--kpi-accent: var(--accent-secondary);">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] font-medium text-ink-muted">总 Token</span>
          <span class="ui-icon-well h-7 w-7 bg-info-soft text-info">
            <i class="fa-solid fa-coins text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-2.5 text-[24px] font-semibold leading-none tracking-[-0.025em] tnum text-ink">
          {{ fmtTok(total?.totalTokens) }}
        </div>
      </div>
      <div class="ui-card ui-kpi p-4" style="--kpi-accent: var(--warning);">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] font-medium text-ink-muted">缓存命中率</span>
          <span class="ui-icon-well h-7 w-7 bg-warning-soft text-warning">
            <i class="fa-solid fa-bolt-lightning text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-2.5 text-[24px] font-semibold leading-none tracking-[-0.025em] tnum text-ink">
          {{ fmtPct(total?.cacheHitRate) }}
        </div>
      </div>
      <div class="ui-card ui-kpi p-4" :style="{ '--kpi-accent': Number(total?.errors) > 0 ? 'var(--danger)' : 'var(--success)' }">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] font-medium text-ink-muted">错误数</span>
          <span
            class="ui-icon-well h-7 w-7"
            :class="Number(total?.errors) > 0 ? 'bg-danger-soft text-danger' : 'bg-success-soft text-success'"
          >
            <i :class="Number(total?.errors) > 0 ? 'fa-solid fa-triangle-exclamation' : 'fa-solid fa-circle-check'" class="text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div
          class="mt-2.5 text-[24px] font-semibold leading-none tracking-[-0.025em] tnum"
          :class="Number(total?.errors) > 0 ? 'text-danger' : 'text-ink'"
        >{{ fmtInt(total?.errors) }}</div>
      </div>
    </div>

    <div class="ui-card ui-filter mb-4 p-3">
      <div class="ui-toolbar">
        <div class="flex shrink-0 items-center gap-2">
          <span class="whitespace-nowrap text-[12px] text-ink-muted">成员</span>
          <div class="w-48">
            <AppSelect v-model="filterKey" :options="keyOptions" aria-label="按成员过滤" />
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
      </div>
    </div>

    <p v-if="error" class="ui-error-banner mb-3" role="alert">
      <i class="fa-solid fa-circle-exclamation shrink-0" aria-hidden="true"></i>
      <span>{{ error }}</span>
    </p>

    <div v-if="result" class="ui-table-wrap" tabindex="0" role="region" aria-label="每日用量统计表格">
      <table class="ui-table min-w-[960px]">
        <thead>
          <tr>
            <th>日期</th>
            <th class="text-right">请求次数</th>
            <th class="text-right">总 Token</th>
            <th class="text-right">输入 Token</th>
            <th class="text-right">输出 Token</th>
            <th class="text-right">缓存 Token</th>
            <th class="text-right">命中率</th>
            <th class="text-right">错误数</th>
            <th class="w-44">Token 趋势</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="items.length === 0">
            <td colspan="9" class="px-4 py-10 text-center text-ink-muted">暂无数据</td>
          </tr>
          <tr v-for="i in items" :key="i.date">
            <td class="text-[12px] tnum">{{ i.date }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtInt(i.count) }}</td>
            <td class="text-right text-[12px] font-semibold tnum">{{ fmtTok(i.totalTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(i.promptTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(i.completionTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(i.cachedTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtPct(i.cacheHitRate) }}</td>
            <td
              class="text-right text-[12px] tnum"
              :class="Number(i.errors) > 0 ? 'font-semibold text-danger' : 'text-ink-muted'"
            >{{ fmtInt(i.errors) }}</td>
            <td>
              <div class="h-2 overflow-hidden rounded-full bg-subtle">
                <div
                  class="bar-fill h-full rounded-full transition-all duration-300"
                  :style="{ width: barWidth(i.totalTokens) }"
                />
              </div>
            </td>
          </tr>
          <tr v-if="items.length > 0" class="total-row bg-subtle font-semibold">
            <td class="text-[13px]">合计</td>
            <td class="text-right text-[12px] tnum">{{ fmtInt(total?.count) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.totalTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.promptTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.completionTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.cachedTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtPct(total?.cacheHitRate) }}</td>
            <td
              class="text-right text-[12px] tnum"
              :class="Number(total?.errors) > 0 ? 'text-danger' : 'text-ink-muted'"
            >{{ fmtInt(total?.errors) }}</td>
            <td />
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<style scoped>
.total-row {
  background: var(--bg-subtle);
}

.total-row:hover {
  background: var(--bg-subtle);
}

:deep(th.text-right) {
  text-align: right;
}
</style>
