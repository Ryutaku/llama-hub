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

const BAR_TOP_RADIUS = [5, 5, 0, 0]
const BAR_WIDTH_WEEK = 32
const BAR_WIDTH_DEFAULT = 26
const BAR_WIDTH_DENSE = 18
const BAR_WEEK_MAX_DAYS = 7
const BAR_DEFAULT_MAX_DAYS = 14
const Y_AXIS_SPLIT_COUNT = 4
const ISO_YEAR_PREFIX = /^\d{4}-/
// 图表 tooltip 玻璃化：半透明底 + 背景模糊，与页面卡片同一套通透语言
const TOOLTIP_GLASS_CSS = 'border-radius: 10px; backdrop-filter: blur(10px);'

const CHART_THEME = {
  light: {
    axisLine: 'rgba(15, 23, 42, 0.08)',
    splitLine: 'rgba(15, 23, 42, 0.055)',
    axisLabel: '#64748b',
    axisPointerShadow: 'rgba(37, 99, 235, 0.045)',
    tooltipBg: 'rgba(255, 255, 255, 0.94)',
    tooltipBorder: 'rgba(15, 23, 42, 0.10)',
    tooltipText: '#0f172a',
    tooltipMuted: '#64748b',
    tooltipDivider: 'rgba(15, 23, 42, 0.07)',
    tooltipShadow: '0 14px 36px -8px rgba(15, 23, 42, 0.14), 0 2px 6px rgba(15, 23, 42, 0.05)',
    legend: '#475569',
    line: '#2563eb',
    areaTop: 'rgba(37, 99, 235, 0.22)',
    areaBottom: 'rgba(37, 99, 235, 0)',
    cached: '#bae6fd',
    cachedTop: '#7dd3fc',
    cachedBottom: '#bae6fd',
    prompt: '#3182ed',
    promptTop: '#60a5fa',
    promptBottom: '#2563eb',
    completion: '#4f46e5',
    completionTop: '#6366f1',
    completionBottom: '#4338ca'
  },
  dark: {
    axisLine: 'rgba(148, 163, 184, 0.12)',
    splitLine: 'rgba(148, 163, 184, 0.08)',
    axisLabel: '#748299',
    axisPointerShadow: 'rgba(56, 189, 248, 0.055)',
    tooltipBg: 'rgba(17, 22, 31, 0.92)',
    tooltipBorder: 'rgba(148, 163, 184, 0.22)',
    tooltipText: '#f1f5f9',
    tooltipMuted: '#94a3b8',
    tooltipDivider: 'rgba(148, 163, 184, 0.12)',
    tooltipShadow: '0 16px 38px rgba(0, 0, 0, 0.55)',
    legend: '#94a3b8',
    line: '#38bdf8',
    areaTop: 'rgba(56, 189, 248, 0.26)',
    areaBottom: 'rgba(56, 189, 248, 0)',
    cached: 'rgba(56, 189, 248, 0.34)',
    cachedTop: 'rgba(125, 211, 252, 0.42)',
    cachedBottom: 'rgba(56, 189, 248, 0.24)',
    prompt: '#60a5fa',
    promptTop: '#38bdf8',
    promptBottom: '#3182ed',
    completion: '#818cf8',
    completionTop: '#a5b4fc',
    completionBottom: '#6366f1'
  }
}

function verticalGradient(topColor, bottomColor) {
  return {
    type: 'linear',
    x: 0,
    y: 0,
    x2: 0,
    y2: 1,
    colorStops: [
      { offset: 0, color: topColor },
      { offset: 1, color: bottomColor }
    ]
  }
}

function fmtAxisDate(dateStr) {
  return String(dateStr || '').replace(ISO_YEAR_PREFIX, '')
}

function escapeHtml(text) {
  return String(text ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

const palette = computed(() => CHART_THEME[isDark.value ? 'dark' : 'light'])

const chartAxes = computed(() => {
  const p = palette.value
  return {
    xAxis: {
      type: 'category',
      axisLine: { lineStyle: { color: p.axisLine } },
      axisTick: { show: false },
      axisLabel: {
        color: p.axisLabel,
        fontSize: 11,
        margin: 10,
        formatter: fmtAxisDate
      }
    },
    yAxis: {
      type: 'value',
      splitNumber: Y_AXIS_SPLIT_COUNT,
      splitLine: { lineStyle: { color: p.splitLine, type: 'dashed' } },
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: p.axisLabel, fontSize: 11 }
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
    padding: [8, 12],
    extraCssText: `${TOOLTIP_GLASS_CSS} box-shadow: ${p.tooltipShadow};`,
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
    animation: !prefersReducedMotion,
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

  const barMaxWidth =
    trend.length <= BAR_WEEK_MAX_DAYS
      ? BAR_WIDTH_WEEK
      : trend.length <= BAR_DEFAULT_MAX_DAYS
        ? BAR_WIDTH_DEFAULT
        : BAR_WIDTH_DENSE

  const rows = trend.map(d => {
    const cached = num(d.cachedTokens)
    const promptTotal = num(d.promptTokens)
    const prompt = Math.max(0, promptTotal - cached)
    const completion = num(d.completionTokens)
    // 顶部圆角动态落在当天最高的非零层，避免输出为 0 时出现生硬直角
    const topLayer = completion > 0 ? 'completion' : prompt > 0 ? 'prompt' : cached > 0 ? 'cached' : null
    return { date: d.date, cached, prompt, completion, promptTotal, total: cached + prompt + completion, topLayer }
  })

  const withTopRadius = (value, isTop) =>
    isTop ? { value, itemStyle: { borderRadius: BAR_TOP_RADIUS } } : value

  return {
    ...axes,
    animation: !prefersReducedMotion,
    animationDuration: 800,
    animationDelay: 320,
    animationEasing: 'cubicOut',
    grid: { left: 4, right: 8, top: 32, bottom: 4, containLabel: true },
    xAxis: { ...axes.xAxis, data: rows.map(r => r.date) },
    yAxis: {
      ...axes.yAxis,
      axisLabel: { ...axes.yAxis.axisLabel, formatter: v => fmtTok(v) }
    },
    tooltip: {
      trigger: 'axis',
      axisPointer: {
        type: 'shadow',
        shadowStyle: { color: p.axisPointerShadow }
      },
      backgroundColor: p.tooltipBg,
      borderColor: p.tooltipBorder,
      borderWidth: 1,
      padding: [10, 12],
      extraCssText: `${TOOLTIP_GLASS_CSS} box-shadow: ${p.tooltipShadow}; min-width: 176px;`,
      textStyle: { color: p.tooltipText, fontSize: 12 },
      formatter: params => {
        const idx = params?.[0]?.dataIndex
        const row = idx != null ? rows[idx] : null
        if (!row) return ''

        const items = [
          { label: '输出', value: row.completion, color: p.completion },
          { label: '输入', value: row.prompt, color: p.prompt },
          { label: '缓存', value: row.cached, color: p.cached }
        ]
        const hitRate = row.promptTotal > 0 ? ((row.cached / row.promptTotal) * 100).toFixed(1) : null
        const rowsHtml = items
          .map(
            item =>
              `<div style="display:flex;align-items:center;justify-content:space-between;gap:18px;margin-top:4px;">` +
              `<span style="display:inline-flex;align-items:center;gap:7px;color:${p.tooltipMuted};">` +
              `<span style="width:7px;height:7px;border-radius:9999px;background:${item.color};display:inline-block;"></span>` +
              `${escapeHtml(item.label)}` +
              `</span>` +
              `<span style="font-weight:600;font-variant-numeric:tabular-nums;color:${p.tooltipText};">${escapeHtml(fmtTok(item.value))}</span>` +
              `</div>`
          )
          .join('')
        const hitRateHtml =
          hitRate !== null
            ? `<div style="display:flex;align-items:center;justify-content:space-between;gap:18px;margin-top:7px;padding-top:6px;border-top:1px solid ${p.tooltipDivider};font-size:11px;">` +
              `<span style="color:${p.tooltipMuted};">缓存命中率</span>` +
              `<span style="font-weight:600;font-variant-numeric:tabular-nums;color:${p.prompt};">${escapeHtml(hitRate)}%</span>` +
              `</div>`
            : ''

        return (
          `<div style="display:flex;align-items:baseline;justify-content:space-between;gap:16px;padding-bottom:6px;border-bottom:1px solid ${p.tooltipDivider};">` +
          `<span style="font-weight:600;color:${p.tooltipText};">${escapeHtml(row.date)}</span>` +
          `<span style="font-size:11px;font-variant-numeric:tabular-nums;color:${p.tooltipMuted};">合计 ${escapeHtml(fmtTok(row.total))}</span>` +
          `</div>` +
          `<div style="padding-top:2px;">${rowsHtml}</div>` +
          hitRateHtml
        )
      }
    },
    legend: {
      top: 0,
      right: 0,
      icon: 'roundRect',
      itemWidth: 8,
      itemHeight: 8,
      itemGap: 14,
      textStyle: { color: p.legend, fontSize: 11 },
      data: [
        { name: '缓存', itemStyle: { color: p.cached } },
        { name: '输入', itemStyle: { color: p.prompt } },
        { name: '输出', itemStyle: { color: p.completion } }
      ]
    },
    series: [
      {
        name: '缓存',
        type: 'bar',
        stack: 'tok',
        barMaxWidth,
        barCategoryGap: '38%',
        data: rows.map(r => withTopRadius(r.cached, r.topLayer === 'cached')),
        animationDelay: i => 320 + i * 40,
        itemStyle: { color: verticalGradient(p.cachedTop, p.cachedBottom) },
        emphasis: { itemStyle: { opacity: 0.9 } }
      },
      {
        name: '输入',
        type: 'bar',
        stack: 'tok',
        barMaxWidth,
        barCategoryGap: '38%',
        data: rows.map(r => withTopRadius(r.prompt, r.topLayer === 'prompt')),
        animationDelay: i => 420 + i * 40,
        itemStyle: { color: verticalGradient(p.promptTop, p.promptBottom) },
        emphasis: { itemStyle: { opacity: 0.9 } }
      },
      {
        name: '输出',
        type: 'bar',
        stack: 'tok',
        barMaxWidth,
        barCategoryGap: '38%',
        data: rows.map(r => withTopRadius(r.completion, r.topLayer === 'completion')),
        animationDelay: i => 520 + i * 40,
        itemStyle: { color: verticalGradient(p.completionTop, p.completionBottom) },
        emphasis: { itemStyle: { opacity: 0.9 } }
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

    <p v-if="error" class="ui-error-banner mt-4" role="alert">
      <i class="fa-solid fa-circle-exclamation shrink-0" aria-hidden="true"></i>
      <span>{{ error }}</span>
    </p>

    <!-- KPI -->
    <div class="ui-card metrics mt-5 grid grid-cols-2 lg:grid-cols-4">
      <div class="metric">
        <div class="flex items-center gap-2">
          <span class="text-[13px] font-medium text-ink-secondary">今日请求数</span>
          <span class="ui-icon-well order-first h-6 w-6 bg-accent-soft text-accent border-accent/15">
            <i class="fa-solid fa-arrows-left-right text-[12px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-3 text-[clamp(22px,2.2vw,32px)] font-semibold leading-none tracking-[-0.03em] tnum text-ink">
          {{ loading ? '—' : fmtInt(Math.round(cuReq.display.value)) }}
        </div>
        <div class="mt-2.5 text-xs text-ink-muted">累计代理调用次数</div>
      </div>

      <div class="metric">
        <div class="flex items-center gap-2">
          <span class="text-[13px] font-medium text-ink-secondary">今日 Token 消耗</span>
          <span class="ui-icon-well order-first h-6 w-6 bg-info-soft text-info border-info-line">
            <i class="fa-solid fa-coins text-[12px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-3 text-[clamp(22px,2.2vw,32px)] font-semibold leading-none tracking-[-0.03em] tnum text-ink">
          {{ loading ? '—' : fmtTok(Math.round(cuTok.display.value)) }}
        </div>
        <div class="mt-2.5 text-xs text-ink-muted">输入 + 输出 Token 总量</div>
      </div>

      <div class="metric">
        <div class="flex items-center gap-2">
          <span class="text-[13px] font-medium text-ink-secondary">今日缓存命中率</span>
          <span class="ui-icon-well order-first h-6 w-6 bg-warning-soft text-warning border-warning-line">
            <i class="fa-solid fa-bolt-lightning text-[12px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-3 text-[clamp(22px,2.2vw,32px)] font-semibold leading-none tracking-[-0.03em] tnum text-ink">
          {{ loading ? '—' : `${Math.round(cuRate.display.value * 10) / 10}%` }}
        </div>
        <div class="mt-2.5 text-xs text-ink-muted">KV Cache 复用占比</div>
      </div>

      <div class="metric">
        <div class="flex items-center gap-2">
          <span class="text-[13px] font-medium text-ink-secondary">活跃 Key 数</span>
          <span class="ui-icon-well order-first h-6 w-6 bg-success-soft text-success border-success-line">
            <i class="fa-solid fa-key text-[12px]" aria-hidden="true"></i>
          </span>
        </div>
        <div class="mt-3 text-[clamp(22px,2.2vw,32px)] font-semibold leading-none tracking-[-0.03em] tnum text-ink">
          {{ loading ? '—' : fmtInt(Math.round(cuKey.display.value)) }}
        </div>
        <div class="mt-2.5 text-xs text-ink-muted">当前可用访问密钥</div>
      </div>
    </div>

    <!-- 趋势图 -->
    <div class="mt-4 grid grid-cols-1 gap-4 lg:grid-cols-2">
      <div class="ui-card p-5">
        <div class="mb-3 flex items-center justify-between gap-2">
          <div class="flex items-center gap-2.5">
            <span class="ui-icon-well h-7 w-7 bg-accent-soft text-accent">
              <i class="fa-solid fa-chart-line text-[11px]" aria-hidden="true"></i>
            </span>
            <div>
              <div class="text-[15px] font-semibold leading-tight text-ink">请求量趋势</div>
              <div class="mt-1 text-xs text-ink-muted">近 {{ trendDays }} 天每日请求次数</div>
            </div>
          </div>
        </div>
        <EChart v-if="hasTrend" :option="reqChartOption" height="220px" />
        <div v-else class="flex h-[220px] items-center justify-center text-[13px] text-ink-muted">
          近 {{ trendDays }} 天暂无数据
        </div>
      </div>

      <div class="ui-card p-5">
        <div class="mb-3 flex items-center justify-between gap-2">
          <div class="flex items-center gap-2.5">
            <span class="ui-icon-well h-7 w-7 bg-info-soft text-info">
              <i class="fa-solid fa-layer-group text-[11px]" aria-hidden="true"></i>
            </span>
            <div>
              <div class="text-[15px] font-semibold leading-tight text-ink">Tokens 消耗分布</div>
              <div class="mt-1 text-xs text-ink-muted">近 {{ trendDays }} 天缓存 / 输入 / 输出堆叠</div>
            </div>
          </div>
        </div>
        <EChart v-if="hasTrend" :option="tokChartOption" height="220px" />
        <div v-else class="flex h-[220px] items-center justify-center text-[13px] text-ink-muted">
          近 {{ trendDays }} 天暂无数据
        </div>
      </div>
    </div>

    <!-- 底部非对称区域 -->
    <div class="mt-4 grid grid-cols-1 gap-4 lg:grid-cols-12">
      <div class="ui-card p-5 lg:col-span-8">
        <div class="mb-4 flex items-center gap-2.5">
          <span class="ui-icon-well h-7 w-7 bg-accent-soft text-accent">
            <i class="fa-solid fa-ranking-star text-[11px]" aria-hidden="true"></i>
          </span>
          <div>
            <div class="text-[15px] font-semibold leading-tight text-ink">今日 Top 5 活跃 Key</div>
            <div class="mt-1 text-xs text-ink-muted">按当日请求次数排序</div>
          </div>
        </div>
        <div v-if="!data?.topKeys || data.topKeys.length === 0" class="py-8 text-center text-[13px] text-ink-muted">
          今日暂无调用
        </div>
        <div v-else class="space-y-3.5">
          <div v-for="(k, i) in data.topKeys" :key="k.keyId">
            <div class="mb-1.5 flex items-center justify-between gap-3">
              <div class="flex min-w-0 items-center gap-2.5">
                <span class="ui-rank" :class="i < 3 ? `is-${i + 1}` : ''">{{ i + 1 }}</span>
                <span class="truncate text-[13px] font-medium text-ink">{{ k.name }}</span>
              </div>
              <div class="flex shrink-0 items-center gap-2 text-[11.5px] tnum">
                <span class="font-semibold text-ink">{{ fmtInt(k.count) }} 次</span>
                <span class="rounded-md bg-subtle px-1.5 py-0.5 text-ink-muted">{{ fmtTok(k.tokens) }} tok</span>
              </div>
            </div>
            <div class="h-2 overflow-hidden rounded-full bg-subtle">
              <div
                class="topbar-fill bar-fill h-full rounded-full"
                :style="{ width: (barsIn ? barWidth(k.count / topMax) : 0) + '%' }"
              />
            </div>
          </div>
        </div>
      </div>

      <div class="ui-card flex flex-col p-5 lg:col-span-4">
        <div class="mb-4 flex items-center gap-2.5">
          <span
            class="ui-icon-well h-7 w-7"
            :class="props.upstream?.up ? 'bg-success-soft text-success' : 'bg-danger-soft text-danger'"
          >
            <i class="fa-solid fa-server text-[11px]" aria-hidden="true"></i>
          </span>
          <div>
            <div class="text-[15px] font-semibold leading-tight text-ink">默认上游状态</div>
            <div class="mt-1 text-xs text-ink-muted">实时探活摘要</div>
          </div>
        </div>

        <div
          class="flex items-center gap-3 rounded-xl border p-3.5"
          :class="props.upstream?.up ? 'border-success-line bg-success-soft' : 'border-danger-line bg-danger-soft'"
        >
          <span
            class="ui-dot h-2.5 w-2.5"
            :class="props.upstream?.up ? 'is-up' : 'is-down'"
            aria-hidden="true"
          ></span>
          <div class="min-w-0 flex-1">
            <div class="text-[14px] font-semibold" :class="props.upstream?.up ? 'text-success' : 'text-danger'">
              {{ props.upstream?.up ? '服务连接正常' : '上游不可达' }}
            </div>
            <div class="mt-0.5 text-[11.5px] text-ink-secondary">
              {{ props.upstream?.up ? '代理转发与流式输出就绪' : '请检查上游服务或网络连通性' }}
            </div>
          </div>
          <StatusBadge
            :tone="props.upstream?.up ? 'success' : 'danger'"
            :dot="true"
            :pulse="!!props.upstream?.up"
          >{{ props.upstream?.up ? '在线' : '离线' }}</StatusBadge>
        </div>

        <div class="mt-3.5 grid grid-cols-2 gap-2.5">
          <div class="rounded-xl border border-line-subtle bg-subtle px-3.5 py-2.5">
            <div class="mt-1 text-xs text-ink-muted">响应延迟</div>
            <div class="mt-1 text-[15px] font-semibold tnum text-ink">
              {{ props.upstream?.latencyMs != null && props.upstream.latencyMs >= 0
                ? `${props.upstream.latencyMs} ms`
                : '探测失败' }}
            </div>
          </div>
          <div class="rounded-xl border border-line-subtle bg-subtle px-3.5 py-2.5">
            <div class="mt-1 text-xs text-ink-muted">探测周期</div>
            <div class="mt-1 text-[15px] font-semibold tnum text-ink">每 {{ UPSTREAM_PROBE_SECONDS }}s</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.metrics {
  overflow: hidden;
}

.metric {
  min-width: 0;
  padding: clamp(14px, 1.6vw, 26px);
  overflow-wrap: anywhere;
}

.metric + .metric {
  border-left: 1px solid var(--border-subtle);
}

@media (max-width: 63.999rem) {
  .metric:nth-child(odd) {
    border-left: none;
  }

  .metric:nth-child(n + 3) {
    border-top: 1px solid var(--border-subtle);
  }
}


.topbar-fill {
  transition: width 0.9s cubic-bezier(0.22, 1, 0.36, 1);
}

@media (prefers-reduced-motion: reduce) {
  .topbar-fill {
    transition: none;
  }
}
</style>
