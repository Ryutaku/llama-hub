<script setup>
import { ref, onMounted, onBeforeUnmount, computed } from 'vue'
import { api } from '../api'
import { toast, fmtTok } from '../ui'
import AppButton from './AppButton.vue'
import AppModal from './AppModal.vue'
import PageHeader from './PageHeader.vue'
import StatusBadge from './StatusBadge.vue'

const keys = ref([])
const loading = ref(true)
const error = ref('')

const showCreate = ref(false)
const showEdit = ref(false)
const showPlain = ref(false)
const plainKey = ref('')
const plainKeyCopied = ref(false)
const deleteTarget = ref(null)
let copyFeedbackTimer = null

const filterName = ref('')
const statusFilter = ref('all')

const form = ref({ name: '', number: 30, unit: 'day', tokenQuota: '', requestQuota: '' })
const editForm = ref({
  id: null, name: '', expiresText: '',
  expiryMode: 'keep', number: '', unit: 'day',
  tokenMode: 'keep', tokenQuota: '', tokensUsed: 0, tokenQuotaCurrent: null,
  requestMode: 'keep', requestQuota: '', requestsUsed: 0, requestQuotaCurrent: null
})
const busy = ref(false)
const editOriginal = ref({ name: '', tokenQuota: null, requestQuota: null })

const DEFAULT_EXPIRY_NUMBER = 30
const COPY_FEEDBACK_MS = 2000
const QUOTA_WARN_PERCENT = 70
const QUOTA_DANGER_PERCENT = 90
const MS_PER_MINUTE = 60000
const MS_PER_HOUR = 3600000
const MS_PER_DAY = 86400000

const UNITS = [
  { value: 'minute', label: '分钟' },
  { value: 'hour', label: '小时' },
  { value: 'day', label: '天' },
  { value: 'month', label: '月' },
  { value: 'year', label: '年' },
  { value: 'permanent', label: '永久' }
]

const EXPIRY_MODES = [
  { value: 'keep', label: '保持不变' },
  { value: 'permanent', label: '永久有效' },
  { value: 'relative', label: '重新设定' }
]

const QUOTA_MODES = [
  { value: 'keep', label: '保持不变' },
  { value: 'unlimited', label: '不限' },
  { value: 'custom', label: '设定上限' }
]

const STATUS_META = {
  active: { label: '正常', tone: 'success' },
  disabled: { label: '已禁用', tone: 'neutral' },
  expired: { label: '已过期', tone: 'danger' },
  exceeded: { label: '已超额', tone: 'warning' }
}

const STATUS_FILTERS = [
  { value: 'all', label: '全部' },
  { value: 'active', label: '正常' },
  { value: 'disabled', label: '已禁用' },
  { value: 'expired', label: '已过期' },
  { value: 'exceeded', label: '已超额' }
]

/** 编辑弹窗里「永久」由分段控件承担，单位下拉不再重复提供 */
const RELATIVE_UNITS = UNITS.filter(u => u.value !== 'permanent')

const filteredKeys = computed(() => {
  const keyword = filterName.value.trim().toLowerCase()
  return keys.value.filter(k => {
    const nameMatched = !keyword || String(k.name || '').toLowerCase().includes(keyword)
    const statusMatched = statusFilter.value === 'all' || k.status === statusFilter.value
    return nameMatched && statusMatched
  })
})

async function load() {
  try {
    keys.value = await api.keys()
    error.value = ''
  } catch (e) {
    error.value = e.message
  }
  loading.value = false
}

function fmtTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

function fmtExpiry(expiresAt) {
  if (!expiresAt) return '永久'
  const exp = fmtTime(expiresAt)
  const diff = new Date(String(expiresAt)).getTime() - Date.now()
  if (diff <= 0) return `已过期 · ${exp}`
  if (diff >= MS_PER_DAY) return `${Math.floor(diff / MS_PER_DAY)} 天 · ${exp}`
  if (diff >= MS_PER_HOUR) return `${Math.floor(diff / MS_PER_HOUR)} 小时 · ${exp}`
  return `${Math.max(0, Math.floor(diff / MS_PER_MINUTE))} 分钟 · ${exp}`
}

function statusMeta(status) {
  return STATUS_META[status] || { label: status || '—', tone: 'neutral' }
}

function openCreate() {
  form.value = { name: '', number: DEFAULT_EXPIRY_NUMBER, unit: 'day', tokenQuota: '', requestQuota: '' }
  showCreate.value = true
}

function openEdit(k) {
  editOriginal.value = {
    name: k.name || '',
    tokenQuota: k.tokenQuota ?? null,
    requestQuota: k.requestQuota ?? null
  }
  editForm.value = {
    id: k.id,
    name: k.name || '',
    expiresText: fmtExpiry(k.expiresAt),
    expiryMode: 'keep',
    number: '',
    unit: 'day',
    tokenMode: 'keep',
    tokenQuota: k.tokenQuota == null ? '' : String(k.tokenQuota),
    tokensUsed: k.tokensUsed,
    requestMode: 'keep',
    requestQuota: k.requestQuota == null ? '' : String(k.requestQuota),
    requestsUsed: k.requestsUsed
  }
  showEdit.value = true
}

function fmtNum(v) {
  if (v == null || v === '') return '—'
  return Number(v).toLocaleString('en-US')
}

function quotaHint(quota, used) {
  const head = quota == null ? '当前不限' : `当前 ${fmtNum(quota)}`
  return `${head} · 已用 ${fmtNum(used || 0)}`
}

/** 把配额选择写进请求体：保持不变则不写，不限写 null，设定上限则校验后写数值 */
function applyQuota(mode, raw, current, body, field, label) {
  if (mode === 'keep') return true
  if (mode === 'unlimited') {
    if (current !== null) body[field] = null
    return true
  }
  const n = Number(raw)
  if (raw === '' || !Number.isInteger(n) || n < 0) {
    toast(`${label}需为不小于 0 的整数`, 'error')
    return false
  }
  if (n !== current) body[field] = n
  return true
}

async function doCreate() {
  busy.value = true
  try {
    const body = {
      name: form.value.name,
      number: Number(form.value.number),
      unit: form.value.unit
    }
    if (form.value.tokenQuota !== '') body.tokenQuota = Number(form.value.tokenQuota)
    if (form.value.requestQuota !== '') body.requestQuota = Number(form.value.requestQuota)
    const r = await api.createKey(body)
    resetPlainCopyState()
    plainKey.value = r.key
    showCreate.value = false
    showPlain.value = true
    toast('Key 创建成功', 'success')
    load()
  } catch (e) {
    toast(e.message, 'error')
  }
  busy.value = false
}

async function doEdit() {
  const f = editForm.value
  const o = editOriginal.value
  const name = f.name.trim()
  if (!name) {
    toast('名称不能为空', 'error')
    return
  }
  const body = {}
  if (name !== o.name) body.name = name
  if (f.expiryMode === 'permanent') {
    body.unit = 'permanent'
  } else if (f.expiryMode === 'relative') {
    const n = Number(f.number)
    if (f.number === '' || !Number.isInteger(n) || n < 1) {
      toast('有效期数量需为不小于 1 的整数', 'error')
      return
    }
    body.number = n
    body.unit = f.unit
  }
  if (!applyQuota(f.tokenMode, f.tokenQuota, o.tokenQuota, body, 'tokenQuota', 'Tokens 上限')) return
  if (!applyQuota(f.requestMode, f.requestQuota, o.requestQuota, body, 'requestQuota', '请求上限')) return
  if (Object.keys(body).length === 0) {
    toast('没有需要修改的内容', 'info')
    return
  }
  busy.value = true
  try {
    await api.updateKey(f.id, body)
    showEdit.value = false
    toast('保存成功', 'success')
    load()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    busy.value = false
  }
}

async function toggleActive(k) {
  try {
    await api.updateKey(k.id, { isActive: !k.isActive })
    toast(k.isActive ? 'Key 已禁用' : 'Key 已启用', 'success')
    load()
  } catch (e) {
    toast(e.message, 'error')
  }
}

function askDelete(k) {
  deleteTarget.value = k
}

async function confirmDelete() {
  if (!deleteTarget.value) return
  busy.value = true
  try {
    await api.deleteKey(deleteTarget.value.id)
    toast('已删除', 'success')
    deleteTarget.value = null
    load()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    busy.value = false
  }
}

function resetPlainCopyState() {
  clearTimeout(copyFeedbackTimer)
  copyFeedbackTimer = null
  plainKeyCopied.value = false
}

function closePlainModal() {
  showPlain.value = false
  resetPlainCopyState()
}

function fallbackCopy(text) {
  // 原生 <dialog>.showModal() 会把弹窗外 DOM 置为 inert，临时节点必须挂入当前打开的 dialog 内
  const container =
    document.activeElement?.closest?.('dialog[open]') ||
    document.querySelector('dialog[open]') ||
    document.body
  const prevFocus = document.activeElement
  const ta = document.createElement('textarea')
  ta.value = text
  ta.setAttribute('readonly', '')
  ta.style.position = 'fixed'
  ta.style.top = '0'
  ta.style.left = '0'
  ta.style.width = '1px'
  ta.style.height = '1px'
  ta.style.padding = '0'
  ta.style.border = '0'
  ta.style.opacity = '0'
  ta.style.pointerEvents = 'none'
  container.appendChild(ta)
  let ok = false
  try {
    ta.focus({ preventScroll: true })
    ta.select()
    ta.setSelectionRange(0, text.length)
    ok = document.execCommand('copy')
  } catch {
    ok = false
  } finally {
    ta.remove()
  }
  if (prevFocus instanceof HTMLElement && prevFocus.isConnected) {
    prevFocus.focus({ preventScroll: true })
  }
  return ok
}

async function copyText(text) {
  let ok = false
  if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
    try {
      await navigator.clipboard.writeText(text)
      ok = true
    } catch {
      ok = fallbackCopy(text)
    }
  } else {
    ok = fallbackCopy(text)
  }
  if (ok) {
    toast('已复制', 'success')
  } else {
    toast('复制失败，请手动选中复制', 'error')
  }
  return ok
}

async function copyPlainKey() {
  const ok = await copyText(plainKey.value)
  if (!ok) return
  plainKeyCopied.value = true
  clearTimeout(copyFeedbackTimer)
  copyFeedbackTimer = setTimeout(() => {
    plainKeyCopied.value = false
    copyFeedbackTimer = null
  }, COPY_FEEDBACK_MS)
}

async function doReveal(k) {
  try {
    const r = await api.revealKey(k.id)
    await copyText(r.key)
  } catch (e) {
    toast(e.message, 'error')
  }
}

onMounted(load)
onBeforeUnmount(resetPlainCopyState)

function pctText(cur, quota) {
  const used = fmtTok(cur || 0)
  if (quota == null) return `${used} · 不限`
  return `${used} / ${fmtTok(quota)}`
}
function pctBar(cur, quota) {
  if (quota == null || quota <= 0) return 0
  return Math.min(100, Math.round((cur / quota) * 100))
}
function barColor(bar) {
  if (bar >= QUOTA_DANGER_PERCENT) return 'bg-danger'
  if (bar >= QUOTA_WARN_PERCENT) return 'bg-warning'
  return 'bg-accent'
}
</script>

<template>
  <div>
    <PageHeader
      title="API Keys"
      description="管理网关访问密钥、有效期与用量限额"
      :badge="keys.length"
    >
      <template #actions>
        <AppButton variant="primary" @click="openCreate">
          <i class="fa-solid fa-plus" aria-hidden="true"></i>
          新建 Key
        </AppButton>
      </template>
    </PageHeader>

    <div class="ui-card mb-4 mt-4 p-3">
      <div class="ui-toolbar">
        <div class="relative">
          <i class="fa-solid fa-magnifying-glass pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2 text-[11px] text-ink-muted" aria-hidden="true"></i>
          <div class="w-64">
            <input
              v-model="filterName"
              type="text"
              class="ui-input"
              style="padding-left: 30px;"
              placeholder="按名称筛选"
              aria-label="按名称筛选 API Key"
            />
          </div>
        </div>
        <div class="ui-seg" role="group" aria-label="按状态筛选">
          <button
            v-for="s in STATUS_FILTERS"
            :key="s.value"
            type="button"
            class="ui-seg-item"
            :class="{ 'ui-seg-active': statusFilter === s.value }"
            @click="statusFilter = s.value"
          >{{ s.label }}</button>
        </div>
        <span class="ml-auto text-[12px] tnum text-ink-muted">共 {{ filteredKeys.length }} 个</span>
      </div>
    </div>

    <p
      v-if="error"
      class="mb-3 rounded-lg border border-danger-line bg-danger-soft px-3 py-2 text-[13px] text-danger"
    >{{ error }}</p>

    <div class="ui-table-wrap" tabindex="0" role="region" aria-label="API Key 列表">
      <table class="ui-table min-w-[1180px]">
        <thead>
          <tr>
            <th>名称</th>
            <th>Key</th>
            <th>有效期</th>
            <th>Tokens 用量</th>
            <th>请求用量</th>
            <th>状态</th>
            <th>创建时间</th>
            <th>最后使用</th>
            <th class="text-right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="!loading && filteredKeys.length === 0">
            <td colspan="9" class="px-4 py-10 text-center text-ink-muted">
              {{ keys.length === 0 ? '暂无 API Key，点击右上角“新建 Key”创建' : '没有符合筛选条件的 Key' }}
            </td>
          </tr>
          <tr v-for="k in filteredKeys" :key="k.id">
            <td class="text-[13px] font-medium text-ink">{{ k.name }}</td>
            <td>
              <span class="inline-block rounded border border-line bg-subtle px-1.5 py-0.5 font-mono text-[11px] text-ink-secondary">{{ k.keyPrefix }}…</span>
            </td>
            <td class="text-[12px] text-ink-muted">{{ fmtExpiry(k.expiresAt) }}</td>
            <td class="w-44">
              <div class="mb-1 text-[12px] tnum text-ink-muted">{{ pctText(k.tokensUsed, k.tokenQuota) }}</div>
              <div v-if="k.tokenQuota != null" class="h-1.5 overflow-hidden rounded-full bg-subtle">
                <div
                  class="h-full rounded-full transition-all"
                  :class="barColor(pctBar(k.tokensUsed, k.tokenQuota))"
                  :style="{ width: pctBar(k.tokensUsed, k.tokenQuota) + '%' }"
                />
              </div>
            </td>
            <td class="w-40">
              <div class="mb-1 text-[12px] tnum text-ink-muted">{{ pctText(k.requestsUsed, k.requestQuota) }}</div>
              <div v-if="k.requestQuota != null" class="h-1.5 overflow-hidden rounded-full bg-subtle">
                <div
                  class="h-full rounded-full transition-all"
                  :class="barColor(pctBar(k.requestsUsed, k.requestQuota))"
                  :style="{ width: pctBar(k.requestsUsed, k.requestQuota) + '%' }"
                />
              </div>
            </td>
            <td>
              <StatusBadge :tone="statusMeta(k.status).tone">{{ statusMeta(k.status).label }}</StatusBadge>
            </td>
            <td class="text-[12px] text-ink-muted">{{ fmtTime(k.createdAt) }}</td>
            <td class="text-[12px] text-ink-muted">{{ fmtTime(k.lastUsedAt) }}</td>
            <td>
              <div class="flex items-center justify-end gap-1">
                <AppButton variant="ghost" size="sm" title="编辑名称、有效期与配额" @click="openEdit(k)">
                  <i class="fa-solid fa-pen" aria-hidden="true"></i>编辑
                </AppButton>
                <AppButton variant="ghost" size="sm" title="复制 Key 明文" @click="doReveal(k)">
                  <i class="fa-solid fa-copy" aria-hidden="true"></i>复制
                </AppButton>
                <AppButton
                  variant="ghost"
                  size="sm"
                  :title="k.isActive ? '禁用该 Key' : '启用该 Key'"
                  @click="toggleActive(k)"
                >
                  <i :class="k.isActive ? 'fa-solid fa-circle-pause' : 'fa-solid fa-circle-check'" aria-hidden="true"></i>
                  {{ k.isActive ? '禁用' : '启用' }}
                </AppButton>
                <AppButton variant="danger" size="sm" title="删除该 Key" @click="askDelete(k)">
                  <i class="fa-solid fa-trash-can" aria-hidden="true"></i>删除
                </AppButton>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 新建 -->
    <AppModal
      :open="showCreate"
      title="新建 API Key"
      subtitle="名称用于区分调用方，有效期与配额留空表示不限制"
      size="md"
      @close="showCreate = false"
    >
      <div class="space-y-3">
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">名称</label>
          <input v-model="form.name" type="text" class="ui-input" placeholder="如：vscode-claude" />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">有效期</label>
          <div class="flex gap-2">
            <div v-if="form.unit !== 'permanent'" class="w-28">
              <input v-model="form.number" type="number" min="1" class="ui-input" placeholder="数量" />
            </div>
            <div class="w-40">
              <select v-model="form.unit" class="ui-select" aria-label="有效期单位">
                <option v-for="u in UNITS" :key="u.value" :value="u.value">{{ u.label }}</option>
              </select>
            </div>
          </div>
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">Tokens 配额（留空 = 不限）</label>
          <input v-model="form.tokenQuota" type="number" min="0" class="ui-input" placeholder="如 1000000" />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">请求配额（留空 = 不限）</label>
          <input v-model="form.requestQuota" type="number" min="0" class="ui-input" placeholder="如 10000" />
        </div>
      </div>
      <template #footer>
        <AppButton variant="secondary" @click="showCreate = false">取消</AppButton>
        <AppButton :loading="busy" :disabled="busy || !form.name.trim()" @click="doCreate">创建</AppButton>
      </template>
    </AppModal>

    <!-- 编辑 -->
    <AppModal
      :open="showEdit"
      title="编辑 API Key"
      subtitle="只提交发生变化的字段，其余保持原值"
      size="md"
      @close="showEdit = false"
    >
      <div class="space-y-3">
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">名称</label>
          <input v-model="editForm.name" type="text" class="ui-input" placeholder="如：vscode-claude" />
        </div>

        <div>
          <div class="mb-1 flex items-baseline justify-between gap-2">
            <label class="text-[12px] text-ink-muted">有效期</label>
            <span class="text-[11px] text-ink-muted">当前：{{ editForm.expiresText }}</span>
          </div>
          <div class="ui-seg w-full">
            <button
              v-for="m in EXPIRY_MODES"
              :key="m.value"
              type="button"
              class="ui-seg-item flex-1 justify-center"
              :class="{ 'ui-seg-active': editForm.expiryMode === m.value }"
              @click="editForm.expiryMode = m.value"
            >{{ m.label }}</button>
          </div>
          <div v-if="editForm.expiryMode === 'relative'" class="mt-2 flex gap-2">
            <div class="w-28">
              <input v-model="editForm.number" type="number" min="1" class="ui-input" placeholder="数量" />
            </div>
            <div class="w-40">
              <select v-model="editForm.unit" class="ui-select" aria-label="有效期单位">
                <option v-for="u in RELATIVE_UNITS" :key="u.value" :value="u.value">{{ u.label }}</option>
              </select>
            </div>
          </div>
          <p v-if="editForm.expiryMode === 'relative'" class="mt-1 text-[11px] text-ink-muted">到期时间自保存时刻重新计算</p>
        </div>

        <div>
          <div class="mb-1 flex items-baseline justify-between gap-2">
            <label class="text-[12px] text-ink-muted">Tokens 配额</label>
            <span class="text-[11px] tnum text-ink-muted">{{ quotaHint(editOriginal.tokenQuota, editForm.tokensUsed) }}</span>
          </div>
          <div class="ui-seg w-full">
            <button
              v-for="m in QUOTA_MODES"
              :key="m.value"
              type="button"
              class="ui-seg-item flex-1 justify-center"
              :class="{ 'ui-seg-active': editForm.tokenMode === m.value }"
              @click="editForm.tokenMode = m.value"
            >{{ m.label }}</button>
          </div>
          <input
            v-if="editForm.tokenMode === 'custom'"
            v-model="editForm.tokenQuota"
            type="number"
            min="0"
            class="ui-input mt-2"
            placeholder="如 1000000"
          />
        </div>

        <div>
          <div class="mb-1 flex items-baseline justify-between gap-2">
            <label class="text-[12px] text-ink-muted">请求配额</label>
            <span class="text-[11px] tnum text-ink-muted">{{ quotaHint(editOriginal.requestQuota, editForm.requestsUsed) }}</span>
          </div>
          <div class="ui-seg w-full">
            <button
              v-for="m in QUOTA_MODES"
              :key="m.value"
              type="button"
              class="ui-seg-item flex-1 justify-center"
              :class="{ 'ui-seg-active': editForm.requestMode === m.value }"
              @click="editForm.requestMode = m.value"
            >{{ m.label }}</button>
          </div>
          <input
            v-if="editForm.requestMode === 'custom'"
            v-model="editForm.requestQuota"
            type="number"
            min="0"
            class="ui-input mt-2"
            placeholder="如 10000"
          />
        </div>
      </div>
      <template #footer>
        <AppButton variant="secondary" @click="showEdit = false">取消</AppButton>
        <AppButton :loading="busy" :disabled="busy" @click="doEdit">保存</AppButton>
      </template>
    </AppModal>

    <!-- 创建后明文 -->
    <AppModal
      :open="showPlain"
      title="Key 已创建"
      subtitle="请复制保存，之后可在列表点击“复制”再次查看明文"
      size="md"
      @close="closePlainModal"
    >
      <div class="ui-code-block">
        <code class="block break-all font-mono text-[13px] text-code-fg">{{ plainKey }}</code>
      </div>
      <template #footer>
        <AppButton variant="secondary" @click="closePlainModal">关闭</AppButton>
        <AppButton variant="success" @click="copyPlainKey">
          <i :class="plainKeyCopied ? 'fa-solid fa-check' : 'fa-solid fa-copy'" aria-hidden="true"></i>
          {{ plainKeyCopied ? '已复制' : '复制 Key' }}
        </AppButton>
      </template>
    </AppModal>

    <!-- 删除确认 -->
    <AppModal
      :open="!!deleteTarget"
      title="删除 API Key"
      size="sm"
      @close="deleteTarget = null"
    >
      <p class="text-[13px] leading-6 text-ink-secondary">
        确认删除 Key
        <span class="font-medium text-ink">“{{ deleteTarget?.name }}”</span>？
        删除后该 Key 立即失效，且操作不可恢复。
      </p>
      <template #footer>
        <AppButton variant="secondary" @click="deleteTarget = null">取消</AppButton>
        <AppButton variant="danger" :loading="busy" :disabled="busy" @click="confirmDelete">删除</AppButton>
      </template>
    </AppModal>
  </div>
</template>

<style scoped>
:deep(th.text-right) {
  text-align: right;
}
</style>
