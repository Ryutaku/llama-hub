<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { api } from '../api'
import { fmtTok } from '../ui'
import { isDark } from '../theme'
import AppButton from './AppButton.vue'
import EChart from './EChart.vue'
import PageHeader from './PageHeader.vue'
import StatusBadge from './StatusBadge.vue'

const props = defineProps({
  upstream: { type: Object, default: () => ({ up: false, latencyMs: null }) },
  refresh: { type: Boolean, default: false }
})

const emit = defineEmits(['navigate'])

const loading = ref(true)
const error = ref('')
const data = ref(null)

const TREND_OPTIONS = [7, 14, 30, 90]
const trendDays = ref(14)

const UPSTREAM_PROBE_SECONDS = 30
const KPI_COUNT_UP_MS = 900
const REDUCED_MOTION_QUERY = '(prefers-reduced-motion: reduce)'
const prefersReducedMotion =
  typeof window !== 'undefined' && window.matchMedia(REDUCED_MOTION_QUERY).matches

function useCountUp(duration = KPI_COUNT_UP_MS) {
  const display = ref(0)
  let raf = null
  function to(target) {
    const from = display.value
    const t = Number(target) || 0
    if (from === t) {
      display.value = t
      return
    }
    if (prefersReducedMotion) {
      display.value = t
      return
    }
    const start = performance.now()
    cancelAnimationFrame(raf)
    const step = now => {
      const p = Math.min(1, (now - start) / duration)
      const e = 1 - Math.pow(1 - p, 3)
      display.value = from + (t - from) * e
      if (p < 1) raf = requestAnimationFrame(step)
    }
    raf = requestAnimationFrame(step)
  }
  function cancel() {
    cancelAnimationFrame(raf)
  }
  return { display, to, cancel }
}

const cuReq = useCountUp()
const cuTok = useCountUp()
const cuRate = useCountUp()
const cuKey = useCountUp()

watch(data, d => {
  if (!d) return
  cuReq.to(d.todayRequests)
  cuTok.to(d.todayTokens)
  cuRate.to(d.todayCacheHitRate)
  cuKey.to(d.activeKeys)
})

onBeforeUnmount(() => {
  ;[cuReq, cuTok, cuRate, cuKey].forEach(c => c.cancel())
})

const topMax = computed(() => {
  const keys = data.value?.topKeys || []
  return Math.max(1, ...keys.map(k => Number(k.count) || 0))
})

const barsIn = ref(false)

async function load() {
  loading.value = true
  try {
    data.value = await api.dashboard({ days: trendDays.value })
    error.value = ''
    barsIn.value = false
    await nextTick()
    barsIn.value = true
  } catch (e) {
    error.value = e.message
  }
  loading.value = false
}

function setTrendDays(n) {
  if (trendDays.value === n) return
  trendDays.value = n
  load()
}

onMounted(load)

function fmtInt(n) {
  return n == null ? '—' : Number(n).toLocaleString()
}

function barWidth(v) {
  if (v == null || v <= 0) return 0
  return Math.min(100, Math.round(v * 100))
}

const CHART_THEME = {
  light: {
    axisLine: 'rgba(17, 24, 39, 0.10)',
    splitLine: 'rgba(17, 24, 39, 0.07)',
    axisLabel: '#6b7280',
    tooltipBg: '#ffffff',
    tooltipBorder: '#e4e7ec',
    tooltipText: '#111827',
    legend: '#6b7280',
    line: '#2563eb',
    areaTop: 'rgba(37, 99, 235, 0.22)',
    areaBottom: 'rgba(37, 99, 235, 0)',
    cached: '#bbf7d0',
    prompt: '#16a34a',
    completion: '#2563eb'
  },
  dark: {
    axisLine: 'rgba(255, 255, 255, 0.10)',
    splitLine: 'rgba(255, 255, 255, 0.07)',
    axisLabel: '#788092',
    tooltipBg: '#13151a',
    tooltipBorder: '#353a49',
    tooltipText: '#f3f4f6',
    legend: '#788092',
    line: '#60a5fa',
    areaTop: 'rgba(96, 165, 250, 0.26)',
    areaBottom: 'rgba(96, 165, 250, 0)',
    cached: 'rgba(52, 211, 153, 0.35)',
    prompt: '#34d399',
    completion: '#60a5fa'
  }
}

const palette = computed(() => CHART_THEME[isDark.value ? 'dark' : 'light'])

const chartAxes = computed(() => {
  const p = palette.value
  return {
    xAxis: {
      type: 'category',
      axisLine: { lineStyle: { color: p.axisLine } },
      axisTick: { show: false },
      axisLabel: { color: p.axisLabel, fontSize: 10 }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: p.splitLine, type: 'dashed' } },
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: p.axisLabel, fontSize: 10 }
    },
    grid: { left: 4, right: 8, top: 14, bottom: 4, containLabel: true },
    dataZoom: [{ type: 'inside', filterMode: 'weakFilter' }]
  }
})

function baseTooltip(unit, formatter) {
  const p = palette.value
  return {
    trigger: 'axis',
    backgroundColor: p.tooltipBg,
    borderColor: p.tooltipBorder,
    borderWidth: 1,
    padding: [6, 10],
    textStyle: { color: p.tooltipText, fontSize: 12 },
    valueFormatter: v => `${formatter(Number(v) || 0)}${unit ? ' ' + unit : ''}`
  }
}

const hasTrend = computed(() => (data.value?.trend || []).length > 0)

const reqChartOption = computed(() => {
  const trend = data.value?.trend || []
  const p = palette.value
  const axes = chartAxes.value
  return {
    ...axes,
    animationDuration: 1000,
    animationDelay: 250,
    animationEasing: 'cubicOut',
    xAxis: { ...axes.xAxis, data: trend.map(d => d.date) },
    tooltip: baseTooltip('', fmtInt),
    series: [
      {
        name: '请求数',
        type: 'line',
        data: trend.map(d => d.count),
        animationDuration: 1200,
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        lineStyle: { color: p.line, width: 2 },
        itemStyle: { color: p.line },
        areaStyle: {
          color: {
            type: 'linear',
            x1: 0,
            y1: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: p.areaTop },
              { offset: 1, color: p.areaBottom }
            ]
          }
        }
      }
    ]
  }
})

const tokChartOption = computed(() => {
  const trend = data.value?.trend || []
  const num = v => Math.max(0, Number(v) || 0)
  const p = palette.value
  const axes = chartAxes.value
  return {
    ...axes,
    animationDuration: 800,
    animationDelay: 320,
    animationEasing: 'cubicOut',
    grid: { left: 4, right: 8, top: 26, bottom: 4, containLabel: true },
    xAxis: { ...axes.xAxis, data: trend.map(d => d.date) },
    yAxis: {
      ...axes.yAxis,
      axisLabel: { ...axes.yAxis.axisLabel, formatter: v => fmtTok(v) }
    },
    tooltip: baseTooltip('', v => fmtTok(v)),
    legend: {
      top: 0,
      right: 0,
      itemWidth: 10,
      itemHeight: 8,
      itemGap: 12,
      textStyle: { color: p.legend, fontSize: 10 }
    },
    series: [
      {
        name: '缓存',
        type: 'bar',
        stack: 'tok',
        data: trend.map(d => num(d.cachedTokens)),
        barMaxWidth: 26,
        animationDelay: i => 320 + i * 40,
        itemStyle: { color: p.cached }
      },
      {
        name: '输入',
        type: 'bar',
        stack: 'tok',
        data: trend.map(d => num(d.promptTokens) - num(d.cachedTokens)),
        barMaxWidth: 26,
        animationDelay: i => 420 + i * 40,
        itemStyle: { color: p.prompt }
      },
      {
        name: '输出',
        type: 'bar',
        stack: 'tok',
        data: trend.map(d => num(d.completionTokens)),
        barMaxWidth: 26,
        animationDelay: i => 520 + i * 40,
        itemStyle: { color: p.completion, borderRadius: [4, 4, 0, 0] }
      }
    ]
  }
})
</script>

<template>
  <div>
    <PageHeader
      title="用量仪表盘"
      description="网关请求量、Token 消耗与上游服务健康概览"
    >
      <template #actions>
        <div class="ui-seg" role="group" aria-label="趋势时间范围">
          <button
            v-for="n in TREND_OPTIONS"
            :key="n"
            type="button"
            class="ui-seg-item"
            :class="{ 'ui-seg-active': trendDays === n }"
            @click="setTrendDays(n)"
          >近 {{ n }} 天</button>
        </div>
        <AppButton variant="secondary" size="sm" :loading="loading" @click="load">
          <i v-if="!loading" class="fa-solid fa-rotate-right" aria-hidden="true"></i>
          刷新
        </AppButton>
      </template>
    </PageHeader>

    <p
      v-if="error"
      class="mt-4 rounded-lg border border-danger-line bg-danger-soft px-3 py-2 text-[13px] text-danger"
    >{{ error }}</p>

    <!-- KPI -->
    <div class="mt-4 grid grid-cols-2 gap-3 lg:grid-cols-4">
      <div class="ui-card p-4">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] text-ink-muted">今日请求数</span>
          <span class="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-accent-soft text-accent">
            <i class="fa-solid fa-left-right text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-2 text-[26px] font-semibold leading-tight tnum text-ink">
          {{ loading ? '—' : fmtInt(Math.round(cuReq.display.value)) }}
        </div>
      </div>

      <div class="ui-card p-4">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] text-ink-muted">今日 Tokens 消耗</span>
          <span class="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-success-soft text-success">
            <i class="fa-solid fa-coins text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-2 text-[26px] font-semibold leading-tight tnum text-ink">
          {{ loading ? '—' : fmtTok(Math.round(cuTok.display.value)) }}
        </div>
      </div>

      <div class="ui-card p-4">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] text-ink-muted">今日缓存命中率</span>
          <span class="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-warning-soft text-warning">
            <i class="fa-solid fa-bolt-lightning text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-2 text-[26px] font-semibold leading-tight tnum text-ink">
          {{ loading ? '—' : `${Math.round(cuRate.display.value * 10) / 10}%` }}
        </div>
      </div>

      <div class="ui-card p-4">
        <div class="flex items-start justify-between gap-2">
          <span class="text-[12px] text-ink-muted">活跃 Key 数</span>
          <span class="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-info-soft text-info">
            <i class="fa-solid fa-key text-[11px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-2 text-[26px] font-semibold leading-tight tnum text-ink">
          {{ loading ? '—' : fmtInt(Math.round(cuKey.display.value)) }}
        </div>
      </div>
    </div>

    <!-- 趋势图 -->
    <div class="mt-4 grid grid-cols-1 gap-4 lg:grid-cols-2">
      <div class="ui-card p-4">
        <div class="mb-2 flex items-center gap-2 text-[13px] font-medium text-ink">
          <i class="fa-solid fa-chart-line text-accent" aria-hidden="true"></i>
          近 {{ trendDays }} 天请求量
        </div>
        <EChart v-if="hasTrend" :option="reqChartOption" height="200px" />
        <div v-else class="flex h-[200px] items-center justify-center text-[13px] text-ink-muted">
          近 {{ trendDays }} 天暂无数据
        </div>
      </div>

      <div class="ui-card p-4">
        <div class="mb-2 flex items-center gap-2 text-[13px] font-medium text-ink">
          <i class="fa-solid fa-coins text-success" aria-hidden="true"></i>
          近 {{ trendDays }} 天 Tokens 消耗
        </div>
        <EChart v-if="hasTrend" :option="tokChartOption" height="200px" />
        <div v-else class="flex h-[200px] items-center justify-center text-[13px] text-ink-muted">
          近 {{ trendDays }} 天暂无数据
        </div>
      </div>
    </div>

    <!-- 底部非对称区域 -->
    <div class="mt-4 grid grid-cols-1 gap-4 lg:grid-cols-12">
      <div class="ui-card p-4 lg:col-span-8">
        <div class="mb-3 flex items-center gap-2 text-[13px] font-medium text-ink">
          <i class="fa-solid fa-ranking-star text-accent" aria-hidden="true"></i>
          今日 Top 5 活跃 Key
        </div>
        <div v-if="!data?.topKeys || data.topKeys.length === 0" class="py-6 text-center text-[13px] text-ink-muted">
          今日暂无调用
        </div>
        <div v-else class="space-y-3">
          <div v-for="(k, i) in data.topKeys" :key="k.keyId">
            <div class="mb-1.5 flex items-baseline justify-between gap-3">
              <div class="flex min-w-0 items-center gap-2">
                <span class="w-5 shrink-0 text-[11px] font-medium tnum text-ink-muted">{{ String(i + 1).padStart(2, '0') }}</span>
                <span class="truncate text-[13px] text-ink">{{ k.name }}</span>
              </div>
              <span class="whitespace-nowrap text-[11px] tnum text-ink-muted">
                {{ k.count }} 次 · {{ fmtTok(k.tokens) }} tok
              </span>
            </div>
            <div class="h-1.5 overflow-hidden rounded-full bg-subtle">
              <div
                class="topbar-fill h-full rounded-full bg-accent"
                :style="{ width: (barsIn ? barWidth(k.count / topMax) : 0) + '%' }"
              />
            </div>
          </div>
        </div>
      </div>

      <div class="ui-card p-4 lg:col-span-4">
        <div class="mb-3 flex items-center gap-2 text-[13px] font-medium text-ink">
          <i class="fa-solid fa-server text-success" aria-hidden="true"></i>
          上游服务状态
        </div>

        <StatusBadge
          :tone="props.upstream?.up ? 'success' : 'danger'"
          :dot="true"
          :pulse="!!props.upstream?.up"
          size="md"
        >{{ props.upstream?.up ? '正常' : '不可达' }}</StatusBadge>

        <div class="mt-3 grid grid-cols-2 gap-2">
          <div class="rounded-lg border border-line-subtle bg-subtle px-3 py-2">
            <div class="text-[11px] text-ink-muted">响应延迟</div>
            <div class="mt-0.5 text-[13px] font-medium tnum text-ink">
              {{ props.upstream?.latencyMs != null && props.upstream.latencyMs >= 0
                ? `${props.upstream.latencyMs} ms`
                : '最近探测失败' }}
            </div>
          </div>
          <div class="rounded-lg border border-line-subtle bg-subtle px-3 py-2">
            <div class="text-[11px] text-ink-muted">自动探测</div>
            <div class="mt-0.5 text-[13px] font-medium tnum text-ink">每 {{ UPSTREAM_PROBE_SECONDS }}s</div>
          </div>
        </div>

        <AppButton
          class="mt-3"
          variant="secondary"
          size="sm"
          @click="emit('navigate', 'ops')"
        >
          <i class="fa-solid fa-arrow-right-long" aria-hidden="true"></i>
          前往模型运维
        </AppButton>
      </div>
    </div>
  </div>
</template>

<style scoped>
.topbar-fill {
  transition: width 0.9s cubic-bezier(0.22, 1, 0.36, 1);
}

@media (prefers-reduced-motion: reduce) {
  .topbar-fill {
    transition: none;
  }
}
</style>
