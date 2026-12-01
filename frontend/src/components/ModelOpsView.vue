<script setup>
import { ref, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { api } from '../api'
import { toast } from '../ui'
import AppButton from './AppButton.vue'
import AppModal from './AppModal.vue'
import PageHeader from './PageHeader.vue'
import StatusBadge from './StatusBadge.vue'

const status = ref(null)
const config = ref(null)
const argsText = ref('')
const envText = ref('')
const runtimeFacts = ref([])
const busy = ref('')
const logs = ref([])
const autoScroll = ref(true)
const filterText = ref('')
const showDiff = ref(false)
const pendingDiff = ref([])
const logBox = ref(null)
const paramTab = ref('args')
const unreadLogs = ref(0)
const presets = ref([])
const presetModal = ref({ show: false, mode: '', id: null, name: '', note: '', diff: [], viewArgs: '', viewEnv: '', createdAt: '', isCurrent: false, isRunning: false })

let eventsEs = null
let logsEs = null
let tickTimer = null
const MAX_LOGS = 2000
const UNREAD_DISPLAY_MAX = 99
const SECONDS_PER_MINUTE = 60
const SECONDS_PER_HOUR = 3600
const SECONDS_PER_DAY = 86400
const TICK_INTERVAL_MS = 1000
const START_BLOCKED_STATES = ['RUNNING', 'STARTING']
const STOP_BLOCKED_STATES = ['STOPPED', 'STOPPING', 'UNKNOWN']
const PULSE_STATES = ['RUNNING', 'STARTING', 'STOPPING']

const canStartModel = computed(() => !START_BLOCKED_STATES.includes(status.value?.state))

const nowTs = ref(Date.now())
const statusTs = ref(0)

const uptimeNow = computed(() => {
  const s = status.value
  if (!s || s.uptimeSec == null) return null
  return s.uptimeSec + Math.max(0, Math.floor((nowTs.value - statusTs.value) / 1000))
})

const STATE_META = {
  RUNNING: { label: '运行中', tone: 'success', icon: 'fa-solid fa-circle-play' },
  STARTING: { label: '加载中', tone: 'info', icon: 'fa-solid fa-spinner fa-spin' },
  STOPPING: { label: '停止中', tone: 'warning', icon: 'fa-solid fa-spinner fa-spin' },
  STOPPED: { label: '已停止', tone: 'neutral', icon: 'fa-solid fa-circle-stop' },
  ERROR: { label: '错误', tone: 'danger', icon: 'fa-solid fa-circle-exclamation' },
  UNKNOWN: { label: '未知', tone: 'neutral', icon: 'fa-solid fa-circle-question' }
}

const stateMeta = computed(() => STATE_META[status.value?.state] || STATE_META.UNKNOWN)
const statePulse = computed(() => PULSE_STATES.includes(status.value?.state))

const SOURCE_LABEL = { default: '内置默认', edited: '手工编辑', snapshot: '服务器快照', preset: '版本应用' }
const SOURCE_ICON = { default: 'fa-solid fa-box', edited: 'fa-solid fa-pen', snapshot: 'fa-solid fa-camera-alt' }

const sourceLabel = computed(() => SOURCE_LABEL[config.value?.source] || config.value?.source || '—')

function fmtUptime(sec) {
  const s = Number(sec)
  if (s >= SECONDS_PER_DAY) return (s / SECONDS_PER_DAY).toFixed(1) + ' 天'
  if (s >= SECONDS_PER_HOUR) return (s / SECONDS_PER_HOUR).toFixed(1) + ' 小时'
  if (s >= SECONDS_PER_MINUTE) return (s / SECONDS_PER_MINUTE).toFixed(1) + ' 分钟'
  return Math.round(s) + ' 秒'
}

function lineClass(line) {
  if (/error|fatal|fail/i.test(line)) return 'text-red-400'
  if (/warn/i.test(line)) return 'text-yellow-400'
  return ''
}

async function loadStatus() {
  try {
    status.value = await api.modelStatus()
    statusTs.value = Date.now()
  } catch (e) {
    /* ignore */
  }
}

async function loadConfig() {
  try {
    const c = await api.modelConfig()
    config.value = c
    argsText.value = formatArgsMultiline(c.args)
    envText.value = formatEnvMultiline(c.env)
  } catch (e) {
    toast(e.message || '加载参数失败', 'error')
  }
}

async function doStart() {
  busy.value = 'start'
  try {
    await api.modelStart()
    toast('启动任务已下发，模型加载中…', 'info')
    loadStatus()
  } catch (e) {
    toast(e.message || '启动失败', 'error')
  } finally {
    busy.value = ''
  }
}

async function doStop() {
  busy.value = 'stop'
  try {
    await api.modelStop()
    toast('停止任务已下发…', 'info')
    loadStatus()
  } catch (e) {
    toast(e.message || '停止失败', 'error')
  } finally {
    busy.value = ''
  }
}

function formatEnvMultiline(env) {
  return (env || '').trim().split(/\s+/).filter(Boolean).join('\n')
}

function formatArgsMultiline(args) {
  const tokens = (args || '').trim().split(/\s+/).filter(Boolean)
  const lines = []
  for (let i = 0; i < tokens.length; i++) {
    if (tokens[i].startsWith('-')) {
      if (i + 1 < tokens.length && !tokens[i + 1].startsWith('-')) {
        lines.push(tokens[i] + ' ' + tokens[i + 1])
        i++
      } else {
        lines.push(tokens[i])
      }
    }
  }
  return lines.join('\n')
}

async function doSnapshot() {
  busy.value = 'snap'
  try {
    const r = await api.modelSnapshot()
    runtimeFacts.value = r.runtimeFacts || []
    if (!r.diff || r.diff.length === 0) {
      toast('快照完成：服务器参数与环境变量与下次启动配置一致', 'success')
      await loadConfig()
    } else {
      pendingDiff.value = r.diff
      showDiff.value = true
    }
  } catch (e) {
    toast(e.message || '快照失败', 'error')
  } finally {
    busy.value = ''
  }
}

function closeDiff() {
  showDiff.value = false
}

watch(showDiff, (open, prevOpen) => {
  if (!open && prevOpen) loadConfig()
})

async function loadPresets() {
  try {
    presets.value = await api.modelPresets()
  } catch (e) {
    /* ignore */
  }
}

function openPresetModal(mode, p) {
  presetModal.value = {
    show: true,
    mode,
    id: p ? p.id : null,
    name: p ? p.name : '',
    note: p ? (p.note || '') : '',
    diff: [],
    viewArgs: mode === 'view' && p ? formatArgsMultiline(p.args) : '',
    viewEnv: mode === 'view' && p ? formatEnvMultiline(p.env) : '',
    createdAt: p ? (p.createdAt || '') : '',
    isCurrent: !!(p && p.isCurrent),
    isRunning: !!(p && p.isRunning)
  }
  if (mode === 'apply' || mode === 'start') {
    api.modelPresetDiff(p.id).then(r => {
      presetModal.value.diff = r || []
    }).catch(e => toast(e.message || '读取差异失败', 'error'))
  }
}

const PRESET_MODE_LABEL = {
  save: '保存为版本',
  rename: '修改版本',
  apply: '应用版本',
  start: '按此启动',
  delete: '删除版本'
}

const presetTitle = computed(() => {
  const m = presetModal.value
  if (m.mode === 'view') return `查看版本「${m.name}」`
  if (m.mode === 'apply') return `应用版本「${m.name}」`
  if (m.mode === 'start') return `按版本「${m.name}」启动`
  if (m.mode === 'delete') return `删除版本「${m.name}」`
  return PRESET_MODE_LABEL[m.mode] || '参数版本'
})

const presetSize = computed(() => (presetModal.value.mode === 'view' ? 'lg' : 'md'))

const presetConfirmLabel = computed(() => {
  const map = { save: '保存', rename: '保存', apply: '应用', start: '应用并启动' }
  return map[presetModal.value.mode] || '确定'
})

async function submitPresetModal() {
  const m = presetModal.value
  if (!m.name.trim()) {
    toast('请填写版本名', 'error')
    return
  }
  busy.value = 'preset'
  try {
    if (m.mode === 'save') {
      await api.modelPresetSave(m.name.trim(), m.note.trim(), argsText.value, envText.value)
      toast(`版本「${m.name.trim()}」已保存`, 'success')
    } else if (m.mode === 'rename') {
      await api.modelPresetUpdate(m.id, m.name.trim(), m.note.trim())
      toast('版本信息已更新', 'success')
    } else if (m.mode === 'apply') {
      const r = await api.modelPresetApply(m.id)
      toast(`版本「${m.name}」已应用（${r.diff.length} 项变更），重启后生效`, 'success')
      await loadConfig()
    } else if (m.mode === 'start') {
      await api.modelPresetStart(m.id)
      toast(`已按版本「${m.name}」启动，模型加载中…`, 'info')
      loadStatus()
    } else if (m.mode === 'delete') {
      await api.modelPresetDelete(m.id)
      toast(`版本「${m.name}」已删除`, 'success')
    }
    m.show = false
    loadPresets()
  } catch (e) {
    toast(e.message || '操作失败', 'error')
  } finally {
    busy.value = ''
  }
}

watch(paramTab, (t) => {
  if (t === 'logs') {
    unreadLogs.value = 0
    if (autoScroll.value) {
      nextTick(() => {
        if (logBox.value) logBox.value.scrollTop = logBox.value.scrollHeight
      })
    }
  }
})

function pushLog(line) {
  logs.value.push(line)
  if (paramTab.value !== 'logs') unreadLogs.value++
  if (logs.value.length > MAX_LOGS) {
    logs.value.splice(0, logs.value.length - MAX_LOGS)
  }
  if (autoScroll.value) {
    nextTick(() => {
      if (logBox.value) logBox.value.scrollTop = logBox.value.scrollHeight
    })
  }
}

function clearLogs() {
  logs.value = []
  unreadLogs.value = 0
}

const filteredLogs = computed(() => {
  if (!filterText.value) return logs.value
  const f = filterText.value.toLowerCase()
  return logs.value.filter(l => l.toLowerCase().includes(f))
})

function connectEvents() {
  eventsEs = new EventSource(api.modelEventsUrl())
  eventsEs.addEventListener('state', e => {
    try {
      status.value = JSON.parse(e.data)
      statusTs.value = Date.now()
    } catch (err) {
      /* ignore */
    }
  })
}

function connectLogs() {
  logsEs = new EventSource(api.modelLogsUrl())
  logsEs.addEventListener('log', e => pushLog(e.data))
}

onMounted(() => {
  loadStatus()
  loadConfig()
  loadPresets()
  connectEvents()
  connectLogs()
  tickTimer = setInterval(() => { nowTs.value = Date.now() }, TICK_INTERVAL_MS)
})
onUnmounted(() => {
  if (eventsEs) eventsEs.close()
  if (logsEs) logsEs.close()
  if (tickTimer) clearInterval(tickTimer)
})
</script>

<template>
  <div>
    <PageHeader
      title="模型运维"
      description="管理远端 llama-server 进程启停、启动参数、版本留档与实时日志"
    />

    <!-- 运行状态总控卡 -->
    <div class="ui-card mt-4 p-4">
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div class="min-w-0">
          <div class="flex flex-wrap items-center gap-2">
            <StatusBadge :tone="stateMeta.tone" :dot="true" :pulse="statePulse" size="md">
              <i :class="stateMeta.icon" aria-hidden="true"></i>
              {{ stateMeta.label }}
            </StatusBadge>
            <span v-if="status?.pid != null" class="text-[12px] text-ink-muted">
              PID <span class="tnum text-ink-secondary">{{ status.pid }}</span>
            </span>
          </div>

          <div class="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-5">
            <div class="rounded-lg border border-line-subtle bg-subtle px-3 py-2">
              <div class="text-[11px] text-ink-muted">PID</div>
              <div class="mt-0.5 text-[13px] font-medium tnum text-ink">{{ status?.pid ?? '—' }}</div>
            </div>
            <div class="rounded-lg border border-line-subtle bg-subtle px-3 py-2">
              <div class="text-[11px] text-ink-muted">运行时长</div>
              <div class="mt-0.5 text-[13px] font-medium tnum text-ink">
                {{ uptimeNow != null ? fmtUptime(uptimeNow) : '—' }}
              </div>
            </div>
            <div class="rounded-lg border border-line-subtle bg-subtle px-3 py-2">
              <div class="text-[11px] text-ink-muted">/health</div>
              <div class="mt-1">
                <StatusBadge :tone="status ? (status.healthOk ? 'success' : 'danger') : 'neutral'">
                  {{ status ? (status.healthOk ? '正常' : '不可达') : '—' }}
                </StatusBadge>
              </div>
            </div>
            <div class="rounded-lg border border-line-subtle bg-subtle px-3 py-2">
              <div class="text-[11px] text-ink-muted">端口监听</div>
              <div class="mt-1">
                <StatusBadge :tone="status ? (status.portListening ? 'success' : 'neutral') : 'neutral'">
                  {{ status ? (status.portListening ? '监听中' : '未监听') : '—' }}
                </StatusBadge>
              </div>
            </div>
            <div class="rounded-lg border border-line-subtle bg-subtle px-3 py-2">
              <div class="text-[11px] text-ink-muted">SSH 连接</div>
              <div class="mt-1">
                <StatusBadge :tone="status ? (status.sshAvailable ? 'success' : 'danger') : 'neutral'">
                  {{ status ? (status.sshAvailable ? '已连接' : '已断开') : '—' }}
                </StatusBadge>
              </div>
            </div>
          </div>
        </div>

        <div class="flex items-center gap-2">
          <AppButton
            variant="success"
            :loading="busy === 'start'"
            :disabled="!!busy || START_BLOCKED_STATES.includes(status?.state)"
            @click="doStart"
          >
            <i v-if="busy !== 'start'" class="fa-solid fa-play" aria-hidden="true"></i>
            启动
          </AppButton>
          <AppButton
            variant="danger"
            :loading="busy === 'stop'"
            :disabled="!!busy || STOP_BLOCKED_STATES.includes(status?.state)"
            @click="doStop"
          >
            <i v-if="busy !== 'stop'" class="fa-solid fa-stop" aria-hidden="true"></i>
            停止
          </AppButton>
        </div>
      </div>

      <div
        v-if="status?.message"
        class="mt-3 flex items-start gap-2 rounded-lg border border-danger-line bg-danger-soft px-3 py-2 text-[12px] text-danger"
      >
        <i class="fa-solid fa-circle-exclamation mt-0.5" aria-hidden="true"></i>
        <span class="break-all">{{ status.message }}</span>
      </div>
    </div>

    <!-- 内部导航 -->
    <div class="mt-4">
      <div class="ui-seg" role="tablist" aria-label="模型运维视图">
        <button
          type="button"
          role="tab"
          class="ui-seg-item"
          :class="{ 'ui-seg-active': paramTab === 'args' }"
          :aria-selected="paramTab === 'args'"
          @click="paramTab = 'args'"
        >
          <i class="fa-solid fa-sliders" aria-hidden="true"></i>
          启动参数
        </button>
        <button
          type="button"
          role="tab"
          class="ui-seg-item"
          :class="{ 'ui-seg-active': paramTab === 'presets' }"
          :aria-selected="paramTab === 'presets'"
          @click="paramTab = 'presets'"
        >
          <i class="fa-solid fa-bookmark" aria-hidden="true"></i>
          参数版本
        </button>
        <button
          type="button"
          role="tab"
          class="ui-seg-item"
          :class="{ 'ui-seg-active': paramTab === 'logs' }"
          :aria-selected="paramTab === 'logs'"
          @click="paramTab = 'logs'"
        >
          <i class="fa-solid fa-terminal" aria-hidden="true"></i>
          实时日志
          <span
            v-if="paramTab !== 'logs' && unreadLogs > 0"
            class="rounded-full bg-success-soft px-1.5 py-0.5 text-[10px] font-semibold tnum text-success"
          >{{ unreadLogs > UNREAD_DISPLAY_MAX ? '99+' : unreadLogs }}</span>
        </button>
      </div>
    </div>

    <!-- 启动参数 -->
    <div v-show="paramTab === 'args'" class="mt-3 space-y-4">
      <div class="ui-card p-4">
        <div class="flex flex-wrap items-center gap-2">
          <span class="text-[13px] font-medium text-ink">
            <i class="fa-solid fa-sliders mr-1 text-accent" aria-hidden="true"></i>启动参数
          </span>
          <span class="inline-flex items-center gap-1 rounded-full border border-line bg-subtle px-2 py-0.5 text-[11px] text-ink-secondary">
            <i :class="SOURCE_ICON[config?.source] || 'fa-solid fa-box'" aria-hidden="true"></i>
            来源：{{ sourceLabel }}
          </span>
          <span v-if="config?.updatedAt" class="text-[11px] tnum text-ink-muted">
            <i class="fa-solid fa-clock mr-1" aria-hidden="true"></i>更新于 {{ config.updatedAt.replace('T', ' ') }}
          </span>
          <span v-if="config?.drift" title="服务器运行进程的参数/环境变量与下次启动配置不一致，可用「从服务器快照」覆盖">
            <StatusBadge tone="warning" :dot="true">运行参数与配置不一致</StatusBadge>
          </span>
          <div class="ml-auto flex flex-wrap items-center gap-2">
            <AppButton
              variant="secondary"
              size="sm"
              :loading="busy === 'snap'"
              :disabled="!!busy"
              @click="doSnapshot"
            >
              <i v-if="busy !== 'snap'" class="fa-solid fa-camera-alt" aria-hidden="true"></i>
              从服务器快照
            </AppButton>
            <AppButton
              variant="success"
              size="sm"
              :disabled="!!busy"
              title="把当前文本框中的启动参数与环境变量存为参数版本，留档备用"
              @click="openPresetModal('save')"
            >
              <i class="fa-solid fa-bookmark" aria-hidden="true"></i>
              保存为版本
            </AppButton>
          </div>
        </div>
      </div>

      <div class="grid grid-cols-1 items-stretch gap-4 lg:grid-cols-2">
        <div class="ui-card flex flex-col p-4">
          <div class="mb-1 text-[13px] font-medium text-ink">
            <i class="fa-solid fa-sliders mr-1 text-accent" aria-hidden="true"></i>启动参数行
          </div>
          <p class="mb-2 text-[11px] leading-5 text-ink-muted">
            不含二进制路径，任意参数可自由增删改（每行一个参数或连续书写均可）。状态探测的端口跟随
            <code class="font-mono">--port</code>；保存为版本并应用后重启生效。
          </p>
          <textarea
            v-model="argsText"
            spellcheck="false"
            rows="18"
            class="ui-textarea mono-area flex-1 font-mono"
            aria-label="启动参数行"
          ></textarea>
        </div>

        <div class="ui-card flex flex-col p-4">
          <div class="mb-1 text-[13px] font-medium text-ink">
            <i class="fa-solid fa-envelope-open-text mr-1 text-accent" aria-hidden="true"></i>环境变量
          </div>
          <p class="mb-2 text-[11px] leading-5 text-ink-muted">
            每行一个 K=V，仅纳管白名单前缀：CUDA_VISIBLE_DEVICES / NVIDIA_* / GGML_* / LLAMA_* / OMP_* / MKL_*。
            网关启动时渲染为脚本 export 行；CUDA_VISIBLE_DEVICES 决定可用显卡，未配置时回退系统默认。
          </p>
          <textarea
            v-model="envText"
            spellcheck="false"
            rows="18"
            class="ui-textarea mono-area flex-1 font-mono"
            placeholder="CUDA_VISIBLE_DEVICES=0,1,2"
            aria-label="环境变量"
          ></textarea>
        </div>
      </div>

      <div
        v-if="config?.runningArgs || config?.runningEnv || runtimeFacts.length"
        class="ui-card space-y-3 p-4"
      >
        <div v-if="config?.runningArgs">
          <div class="mb-1 text-[11px] font-medium text-ink-muted">
            <i class="fa-solid fa-bolt-lightning mr-1" aria-hidden="true"></i>当前运行参数
          </div>
          <pre class="ui-code-block max-h-40">{{ config.runningArgs }}</pre>
        </div>
        <div v-if="config?.runningEnv">
          <div class="mb-1 text-[11px] font-medium text-ink-muted">
            <i class="fa-solid fa-bolt-lightning mr-1" aria-hidden="true"></i>当前运行环境变量
          </div>
          <pre class="ui-code-block max-h-40">{{ config.runningEnv }}</pre>
        </div>
        <div v-if="runtimeFacts.length">
          <div class="mb-1 text-[11px] font-medium text-ink-muted">
            <i class="fa-solid fa-magnifying-glass-chart mr-1" aria-hidden="true"></i>运行事实（只读，取自最近一次启动日志，点「从服务器快照」刷新）
          </div>
          <div class="ui-code-block max-h-40">
            <div v-for="(f, i) in runtimeFacts" :key="i" class="whitespace-pre-wrap break-all">{{ f }}</div>
          </div>
        </div>
      </div>

      <p class="text-[11px] text-ink-muted">
        <i class="fa-solid fa-circle-info mr-1" aria-hidden="true"></i>参数与环境变量需保存为版本、应用后重启模型才生效。
      </p>
    </div>

    <!-- 参数版本 -->
    <div v-show="paramTab === 'presets'" class="mt-3">
      <div class="mb-2 flex flex-wrap items-baseline gap-2">
        <span class="text-[13px] font-medium text-ink">
          <i class="fa-solid fa-bookmark mr-1 text-accent" aria-hidden="true"></i>参数版本
        </span>
        <span class="text-[11px] text-ink-muted">
          满意的一组参数存为版本，随时应用或直接按版本启动。「下次启动配置」= 下次启动模型将使用的参数；「运行中」= 服务器当前进程正在使用的参数
        </span>
      </div>

      <div
        v-if="presets.length === 0"
        class="ui-card px-4 py-10 text-center text-[12px] text-ink-muted"
      >
        还没有版本。在「启动参数」页编辑满意后，点「保存为版本」留档。
      </div>

      <div v-else class="ui-card divide-y divide-line-subtle">
        <div v-for="p in presets" :key="p.id" class="px-4 py-3">
          <div class="flex flex-wrap items-center gap-2">
            <span class="text-[13px] font-semibold text-ink">{{ p.name }}</span>
            <span v-if="p.isCurrent" title="保存在 model_config 中：下次启动模型将使用这组参数与环境变量">
              <StatusBadge tone="success">下次启动配置</StatusBadge>
            </span>
            <span v-if="p.isRunning" title="服务器当前运行中的模型进程，其参数/环境变量与该版本一致">
              <StatusBadge tone="info">运行中</StatusBadge>
            </span>
            <span class="ml-auto text-[11px] tnum text-ink-muted">{{ (p.createdAt || '').replace('T', ' ') }}</span>
            <div class="flex flex-wrap items-center gap-1">
              <AppButton
                variant="secondary"
                size="sm"
                title="查看该版本的完整参数行与环境变量"
                @click="openPresetModal('view', p)"
              >
                <i class="fa-solid fa-eye" aria-hidden="true"></i>查看
              </AppButton>
              <AppButton
                variant="secondary"
                size="sm"
                :disabled="!!busy || p.isCurrent"
                :title="p.isCurrent ? '与下次启动配置相同，无需应用' : '将该版本的完整参数行与环境变量行设为下次启动配置，不影响运行中的进程，重启模型后生效'"
                @click="openPresetModal('apply', p)"
              >
                <i class="fa-solid fa-paper-plane" aria-hidden="true"></i>应用
              </AppButton>
              <AppButton
                variant="success"
                size="sm"
                :disabled="!!busy || !canStartModel"
                :title="canStartModel ? '按此版本参数立即启动模型' : '模型运行中，需先停止'"
                @click="openPresetModal('start', p)"
              >
                <i class="fa-solid fa-play" aria-hidden="true"></i>按此启动
              </AppButton>
              <AppButton
                variant="ghost"
                size="sm"
                :disabled="!!busy"
                @click="openPresetModal('rename', p)"
              >
                <i class="fa-solid fa-pen" aria-hidden="true"></i>改名
              </AppButton>
              <AppButton
                variant="danger"
                size="sm"
                :disabled="!!busy"
                @click="openPresetModal('delete', p)"
              >
                <i class="fa-solid fa-trash" aria-hidden="true"></i>删除
              </AppButton>
            </div>
          </div>
          <p v-if="p.note" class="mt-1.5 break-all text-[12px] text-ink-muted">{{ p.note }}</p>
        </div>
      </div>
    </div>

    <!-- 实时日志 -->
    <div v-show="paramTab === 'logs'" class="mt-3">
      <div class="ui-card p-4">
        <div class="mb-3 flex flex-wrap items-center gap-3">
          <span class="text-[13px] font-medium text-ink">
            <i class="fa-solid fa-terminal mr-1 text-accent" aria-hidden="true"></i>实时日志
          </span>
          <label class="inline-flex items-center gap-1.5 text-[12px] text-ink-muted">
            <input v-model="autoScroll" type="checkbox" class="accent-accent" />
            <i class="fa-solid fa-arrows-down-to-line" aria-hidden="true"></i>自动滚动
          </label>
          <AppButton variant="ghost" size="sm" @click="clearLogs">
            <i class="fa-solid fa-eraser" aria-hidden="true"></i>清空视图
          </AppButton>
          <div class="relative ml-auto">
            <i class="fa-solid fa-search pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2 text-[11px] text-ink-muted" aria-hidden="true"></i>
            <div class="w-56">
              <input
                v-model="filterText"
                type="text"
                class="ui-input"
                style="padding-left: 30px;"
                placeholder="过滤（如 error / warn）"
                aria-label="过滤日志关键词"
              />
            </div>
          </div>
          <span class="text-[12px] tnum text-ink-muted">{{ filteredLogs.length }} 行</span>
        </div>

        <div
          ref="logBox"
          class="h-96 overflow-auto rounded-lg border border-code-line bg-code p-3 font-mono text-[12px] leading-5 text-code-fg"
          style="color-scheme: dark;"
        >
          <div v-if="filteredLogs.length === 0" class="text-[#8b949e]">
            <i class="fa-solid fa-satellite-dish mr-1.5" aria-hidden="true"></i>等待日志输出…
          </div>
          <div v-for="(line, i) in filteredLogs" :key="i" :class="lineClass(line)">{{ line }}</div>
        </div>
      </div>
    </div>

    <!-- 快照 diff -->
    <AppModal
      :open="showDiff"
      :title="`服务器参数快照（已应用，${pendingDiff.length} 项变更）`"
      size="lg"
      @close="closeDiff"
    >
      <div class="ui-table-wrap max-h-[55vh]" tabindex="0" role="region" aria-label="服务器参数快照差异">
        <table class="ui-table min-w-[560px]">
          <thead>
            <tr>
              <th>类型</th>
              <th>参数</th>
              <th>原值</th>
              <th>服务器值</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(d, i) in pendingDiff" :key="i">
              <td class="text-[12px] text-ink-muted">{{ d.kind === 'env' ? '环境变量' : '启动参数' }}</td>
              <td class="font-mono text-[12px]">{{ d.flag }}</td>
              <td class="font-mono text-[12px] text-ink-muted">{{ d.old ?? '—' }}</td>
              <td class="font-mono text-[12px]">{{ d.newVal ?? '—' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <template #footer>
        <AppButton variant="success" @click="closeDiff()">知道了</AppButton>
      </template>
    </AppModal>

    <!-- 参数版本操作 -->
    <AppModal
      :open="presetModal.show"
      :title="presetTitle"
      :size="presetSize"
      @close="presetModal.show = false"
    >
      <div v-if="presetModal.mode === 'save' || presetModal.mode === 'rename'" class="space-y-2">
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">版本名</label>
          <input
            v-model="presetModal.name"
            type="text"
            maxlength="64"
            class="ui-input"
            placeholder="如：ubatch2048+spec 稳定版"
          />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">备注（可选）</label>
          <textarea
            v-model="presetModal.note"
            rows="2"
            maxlength="500"
            class="ui-textarea"
            placeholder="为什么满意这版：吞吐、质量、稳定性…"
          ></textarea>
        </div>
        <p v-if="presetModal.mode === 'save'" class="text-[11px] leading-5 text-ink-muted">
          <i class="fa-solid fa-circle-info mr-1" aria-hidden="true"></i>保存的是「启动参数」页文本框当前内容（启动参数 + 环境变量，含未保存的修改），需应用后重启生效。
        </p>
      </div>

      <div v-if="presetModal.mode === 'view'">
        <div class="mb-2 flex flex-wrap items-center gap-2">
          <span class="text-[11px] tnum text-ink-muted">
            <i class="fa-solid fa-clock mr-1" aria-hidden="true"></i>创建 {{ (presetModal.createdAt || '').replace('T', ' ') }}
          </span>
          <span v-if="presetModal.isCurrent" title="保存在 model_config 中：下次启动模型将使用这组参数与环境变量">
            <StatusBadge tone="success">下次启动配置</StatusBadge>
          </span>
          <span v-if="presetModal.isRunning" title="服务器当前运行中的模型进程，其参数/环境变量与该版本一致">
            <StatusBadge tone="info">运行中</StatusBadge>
          </span>
        </div>
        <p v-if="presetModal.note" class="mb-3 text-[12px] text-ink-muted">{{ presetModal.note }}</p>
        <div class="mb-1 text-[11px] font-medium text-ink-muted">启动参数（完整参数行）</div>
        <pre class="ui-code-block max-h-56">{{ presetModal.viewArgs }}</pre>
        <div class="mb-1 mt-3 text-[11px] font-medium text-ink-muted">环境变量</div>
        <pre v-if="presetModal.viewEnv" class="ui-code-block">{{ presetModal.viewEnv }}</pre>
        <p v-else class="text-[12px] text-ink-muted">（无）</p>
      </div>

      <div v-if="presetModal.mode === 'apply' || presetModal.mode === 'start'">
        <p class="mb-2 text-[12px] text-ink-muted">
          相对下次启动配置的变更（{{ presetModal.diff.length }} 项）：
        </p>
        <div
          v-if="presetModal.diff.length === 0"
          class="rounded-lg border border-line-subtle bg-subtle py-4 text-center text-[13px] text-success"
        >
          与下次启动配置一致
        </div>
        <div v-else class="ui-table-wrap max-h-60" tabindex="0" role="region" aria-label="参数版本差异">
          <table class="ui-table min-w-[520px]">
            <thead>
              <tr>
                <th>类型</th>
                <th>参数</th>
                <th>当前值</th>
                <th>版本值</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(d, i) in presetModal.diff" :key="i">
                <td class="text-[12px] text-ink-muted">{{ d.kind === 'env' ? '环境变量' : '启动参数' }}</td>
                <td class="font-mono text-[12px]">{{ d.flag }}</td>
                <td class="font-mono text-[12px] text-ink-muted">{{ d.old ?? '—' }}</td>
                <td class="font-mono text-[12px]">{{ d.newVal ?? '—' }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-if="presetModal.mode === 'start'" class="mt-2 text-[11px] leading-5 text-ink-muted">
          <i class="fa-solid fa-circle-info mr-1" aria-hidden="true"></i>将覆盖下次启动配置并立即启动模型（约需数分钟加载）。
        </p>
      </div>

      <p v-if="presetModal.mode === 'delete'" class="text-[13px] leading-6 text-danger">
        <i class="fa-solid fa-triangle-exclamation mr-1.5" aria-hidden="true"></i>删除后不可恢复，确定要删除该版本吗？
      </p>

      <template #footer>
        <AppButton variant="secondary" @click="presetModal.show = false">
          {{ presetModal.mode === 'view' ? '关闭' : '取消' }}
        </AppButton>
        <AppButton
          v-if="presetModal.mode === 'delete'"
          variant="danger"
          :loading="busy === 'preset'"
          :disabled="!!busy"
          @click="submitPresetModal"
        >
          <i v-if="busy !== 'preset'" class="fa-solid fa-trash" aria-hidden="true"></i>
          删除
        </AppButton>
        <AppButton
          v-else-if="presetModal.mode !== 'view'"
          :loading="busy === 'preset'"
          :disabled="!!busy"
          @click="submitPresetModal"
        >
          <i v-if="busy !== 'preset'" class="fa-solid fa-check" aria-hidden="true"></i>
          {{ presetConfirmLabel }}
        </AppButton>
      </template>
    </AppModal>
  </div>
</template>

<style scoped>
.mono-area {
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 1.6;
}

:deep(th.text-right) {
  text-align: right;
}
</style>
