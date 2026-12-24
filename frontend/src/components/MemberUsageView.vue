<script setup>
import { ref, onMounted, computed } from 'vue'
import { api } from '../api'
import { fmtTok, fmtDuration } from '../ui'
import DatePicker from './DatePicker.vue'
import AppButton from './AppButton.vue'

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

const startAt = ref(isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1))
const endAt = ref(isoDaysAgo(0))
const result = ref(null)

const activeQuickRange = computed(() => {
  if (endAt.value !== isoDaysAgo(0)) return ''
  if (startAt.value === isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1)) return 'week'
  if (startAt.value === isoDaysAgo(QUICK_RANGE_DAYS_MONTH - 1)) return 'month'
  if (startAt.value === monthStart()) return 'thisMonth'
  return ''
})
const loading = ref(false)
const error = ref('')

const total = computed(() => result.value?.total || null)
const grandTokens = computed(() => Number(result.value?.total?.totalTokens) || 0)
const rankedErrors = computed(() =>
  (result.value?.items || []).reduce((s, i) => s + (Number(i.errors) || 0), 0))

// 成员 = API Key（Key 名称即成员名），按总 Token 降序生成排名
const ranked = computed(() => {
  const items = [...(result.value?.items || [])]
  items.sort((a, b) => Number(b.totalTokens) - Number(a.totalTokens))
  return items.map((i, idx) => ({
    ...i,
    rank: idx + 1,
    share: grandTokens.value > 0 ? Number(i.totalTokens) * 100 / grandTokens.value : 0
  }))
})

async function search() {
  loading.value = true
  error.value = ''
  try {
    result.value = await api.usageStats({
      startAt: startAt.value,
      endAt: endAt.value
    })
  } catch (e) {
    error.value = e.message
  }
  loading.value = false
}

onMounted(search)

function applyQuickRange(key) {
  endAt.value = isoDaysAgo(0)
  if (key === 'week') startAt.value = isoDaysAgo(QUICK_RANGE_DAYS_WEEK - 1)
  else if (key === 'month') startAt.value = isoDaysAgo(QUICK_RANGE_DAYS_MONTH - 1)
  else startAt.value = monthStart()
  search()
}

function fmtInt(n) {
  return n == null ? '—' : Number(n).toLocaleString()
}
function fmtPct(v) {
  return v == null ? '—' : `${v}%`
}
function fmtSpeed(v) {
  return v == null ? '—' : `${v} tok/s`
}
function fmtShare(v) {
  return `${Number(v).toFixed(1)}%`
}
</script>

<template>
  <div>
    <div class="mb-4 grid grid-cols-2 gap-3 lg:grid-cols-4">
      <div class="ui-card p-3">
        <div class="text-[11px] text-ink-muted">总请求次数</div>
        <div class="mt-1 text-[20px] font-semibold leading-tight tnum text-ink">
          {{ fmtInt(total?.count) }}
        </div>
      </div>
      <div class="ui-card p-3">
        <div class="text-[11px] text-ink-muted">总 Token</div>
        <div class="mt-1 text-[20px] font-semibold leading-tight tnum text-ink">
          {{ fmtTok(total?.totalTokens) }}
        </div>
      </div>
      <div class="ui-card p-3">
        <div class="text-[11px] text-ink-muted">缓存命中率</div>
        <div class="mt-1 text-[20px] font-semibold leading-tight tnum text-ink">
          {{ fmtPct(total?.cacheHitRate) }}
        </div>
      </div>
      <div class="ui-card p-3">
        <div class="text-[11px] text-ink-muted">错误数</div>
        <div
          class="mt-1 text-[20px] font-semibold leading-tight tnum"
          :class="rankedErrors > 0 ? 'text-danger' : 'text-ink'"
        >{{ fmtInt(rankedErrors) }}</div>
      </div>
    </div>

    <div class="ui-card ui-filter mb-4 p-3">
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

    <p
      v-if="error"
      class="mb-3 rounded-lg border border-danger-line bg-danger-soft px-3 py-2 text-[13px] text-danger"
    >{{ error }}</p>

    <div v-if="result" class="ui-table-wrap" tabindex="0" role="region" aria-label="成员用量统计表格">
      <table class="ui-table min-w-[1120px]">
        <thead>
          <tr>
            <th>排名</th>
            <th>成员名</th>
            <th class="text-right">请求次数</th>
            <th class="text-right">总 Token</th>
            <th class="text-right">输入 Token</th>
            <th class="text-right">输出 Token</th>
            <th class="text-right">缓存 Token</th>
            <th class="text-right">命中率</th>
            <th class="text-right">平均速度</th>
            <th class="text-right">平均耗时</th>
            <th class="text-right">错误数</th>
            <th class="w-48">占比</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="ranked.length === 0">
            <td colspan="12" class="px-4 py-10 text-center text-ink-muted">暂无数据</td>
          </tr>
          <tr v-for="i in ranked" :key="i.keyId">
            <td class="text-[12px] tnum" :class="i.rank <= 3 ? 'font-semibold text-accent' : 'text-ink-muted'">{{ i.rank }}</td>
            <td class="text-[13px] font-medium text-ink">{{ i.name }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtInt(i.count) }}</td>
            <td class="text-right text-[12px] font-semibold tnum">{{ fmtTok(i.totalTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(i.promptTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(i.completionTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(i.cachedTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtPct(i.cacheHitRate) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtSpeed(i.avgSpeed) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtDuration(i.avgDuration) }}</td>
            <td
              class="text-right text-[12px] tnum"
              :class="Number(i.errors) > 0 ? 'font-semibold text-danger' : 'text-ink-muted'"
            >{{ fmtInt(i.errors) }}</td>
            <td>
              <div class="flex items-center gap-2">
                <div class="h-1.5 flex-1 overflow-hidden rounded-full bg-subtle">
                  <div
                    class="bar-fill h-full rounded-full bg-accent transition-all duration-300"
                    :style="{ width: `${Math.max(MIN_BAR_PERCENT, i.share)}%` }"
                  />
                </div>
                <span class="w-12 text-right text-[11px] tnum text-ink-muted">{{ fmtShare(i.share) }}</span>
              </div>
            </td>
          </tr>
          <tr v-if="ranked.length > 0" class="total-row bg-subtle font-semibold">
            <td />
            <td class="text-[13px]">合计</td>
            <td class="text-right text-[12px] tnum">{{ fmtInt(total?.count) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.totalTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.promptTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.completionTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtTok(total?.cachedTokens) }}</td>
            <td class="text-right text-[12px] tnum">{{ fmtPct(total?.cacheHitRate) }}</td>
            <td class="text-right text-[12px] tnum">—</td>
            <td class="text-right text-[12px] tnum">—</td>
            <td
              class="text-right text-[12px] tnum"
              :class="Number(rankedErrors) > 0 ? 'text-danger' : 'text-ink-muted'"
            >{{ fmtInt(rankedErrors) }}</td>
            <td class="text-right text-[11px] tnum text-ink-muted">100%</td>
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
