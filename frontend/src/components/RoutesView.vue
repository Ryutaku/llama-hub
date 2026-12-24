<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { api } from '../api'
import { toast } from '../ui'
import AppButton from './AppButton.vue'
import AppModal from './AppModal.vue'
import PageHeader from './PageHeader.vue'
import StatusBadge from './StatusBadge.vue'

const meta = ref({ defaultUpstream: '', defaultApiKeyMasked: null })
const routes = ref([])
const statuses = ref([])
const loading = ref(true)
const error = ref('')

const showCreate = ref(false)
const showEdit = ref(false)
const showDefaultEdit = ref(false)
const deleteTarget = ref(null)
const busy = ref(false)
const testingIds = ref([])
const testingDefault = ref(false)
let statusTimer = null

const EMPTY_FORM = { id: null, models: '', upstream: '', apiKey: '', keyMode: 'keep', remark: '' }
const form = ref({ ...EMPTY_FORM })
const defaultForm = ref({ upstream: '', keyMode: 'keep', apiKey: '' })

const STATUS_POLL_MS = 30000

const KEY_MODES = [
  { value: 'keep', label: '保持不变' },
  { value: 'set', label: '设置新 Key' },
  { value: 'clear', label: '清除' }
]

function splitModels(text) {
  return String(text || '')
    .split(/[,\n]/)
    .map(s => s.trim())
    .filter(Boolean)
}

async function load() {
  try {
    const [r, s] = await Promise.all([api.routes(), api.upstreamStatuses()])
    meta.value = {
      defaultUpstream: r.defaultUpstream,
      defaultApiKeyMasked: r.defaultApiKeyMasked,
      defaultUpdatedAt: r.defaultUpdatedAt
    }
    routes.value = r.routes || []
    statuses.value = s || []
    error.value = ''
  } catch (e) {
    error.value = e.message
  }
  loading.value = false
}

async function refreshStatuses() {
  try {
    statuses.value = await api.upstreamStatuses()
  } catch (e) {
    /* 状态条刷新失败不打扰，下次轮询补上 */
  }
}

function fmtTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

function statusOf(url) {
  return statuses.value.find(s => s.url === url) || null
}

function statusTitle(s) {
  if (!s) return '尚未探测'
  const latency = s.latencyMs >= 0 ? ` · ${s.latencyMs} ms` : ''
  const detail = s.message ? `（${s.message}）` : ''
  return `${s.url}${latency}${detail}`
}

function openCreate() {
  form.value = { ...EMPTY_FORM }
  showCreate.value = true
}

function openDefaultEdit() {
  defaultForm.value = { upstream: meta.value.defaultUpstream || '', keyMode: 'keep', apiKey: '' }
  showDefaultEdit.value = true
}

async function doDefaultEdit() {
  const upstream = defaultForm.value.upstream.trim()
  if (!upstream) {
    toast('默认上游地址不能为空', 'error')
    return
  }
  if (defaultForm.value.keyMode === 'set' && !defaultForm.value.apiKey.trim()) {
    toast('已选择设置新 Key，请填写 Key 内容', 'error')
    return
  }
  const body = { upstream }
  if (defaultForm.value.keyMode === 'set') body.upstreamApiKey = defaultForm.value.apiKey.trim()
  else if (defaultForm.value.keyMode === 'clear') body.upstreamApiKey = ''
  busy.value = true
  try {
    await api.updateDefaultUpstream(body)
    showDefaultEdit.value = false
    toast('默认上游已保存，转发即时生效', 'success')
    load()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    busy.value = false
  }
}

function openEdit(r) {
  form.value = {
    id: r.id,
    models: (r.models || []).join(', '),
    upstream: r.upstream,
    apiKey: '',
    keyMode: 'keep',
    remark: r.remark || ''
  }
  showEdit.value = true
}

/** 校验公共字段，返回模型名数组；不通过返回 null */
function validateForm() {
  const models = splitModels(form.value.models)
  if (models.length === 0) {
    toast('请至少填写一个模型名', 'error')
    return null
  }
  if (!form.value.upstream.trim()) {
    toast('上游地址不能为空', 'error')
    return null
  }
  if (form.value.keyMode === 'set' && !form.value.apiKey.trim()) {
    toast('已选择设置新 Key，请填写 Key 内容', 'error')
    return null
  }
  return models
}

async function doCreate() {
  const models = validateForm()
  if (!models) return
  busy.value = true
  try {
    await api.createRoute({
      models,
      upstream: form.value.upstream.trim(),
      upstreamApiKey: form.value.apiKey.trim(),
      remark: form.value.remark.trim()
    })
    showCreate.value = false
    toast('路由已保存，转发即时生效', 'success')
    load()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    busy.value = false
  }
}

async function doEdit() {
  const models = validateForm()
  if (!models) return
  const body = {
    models,
    upstream: form.value.upstream.trim(),
    remark: form.value.remark.trim()
  }
  if (form.value.keyMode === 'set') body.upstreamApiKey = form.value.apiKey.trim()
  else if (form.value.keyMode === 'clear') body.upstreamApiKey = ''
  busy.value = true
  try {
    await api.updateRoute(form.value.id, body)
    showEdit.value = false
    toast('路由已保存，转发即时生效', 'success')
    load()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    busy.value = false
  }
}

async function confirmDelete() {
  if (!deleteTarget.value) return
  busy.value = true
  try {
    await api.deleteRoute(deleteTarget.value.id)
    toast('已删除，这些模型的请求即刻回落到默认上游', 'success')
    deleteTarget.value = null
    load()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    busy.value = false
  }
}

async function doTestDefault() {
  if (testingDefault.value) return
  testingDefault.value = true
  try {
    const res = await api.testDefaultUpstream()
    if (res.ok) {
      toast(`默认上游连通正常 · ${res.latencyMs} ms · ${res.message}`, 'success')
    } else {
      toast(`默认上游连接失败：${res.message}`, 'error')
    }
    refreshStatuses()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    testingDefault.value = false
  }
}

async function doTest(r) {
  if (testingIds.value.includes(r.id)) return
  testingIds.value = [...testingIds.value, r.id]
  try {
    const res = await api.testRoute(r.id)
    if (res.ok) {
      toast(`连通正常 · ${res.latencyMs} ms · ${res.message}`, 'success')
    } else {
      toast(`连接失败：${res.message}`, 'error')
    }
    refreshStatuses()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    testingIds.value = testingIds.value.filter(id => id !== r.id)
  }
}

onMounted(() => {
  load()
  statusTimer = setInterval(refreshStatuses, STATUS_POLL_MS)
})

onBeforeUnmount(() => {
  if (statusTimer) clearInterval(statusTimer)
})
</script>

<template>
  <div>
    <PageHeader
      title="路由管理"
      description="模型到上游的转发规则，保存后即时生效，无需重启网关"
      :badge="routes.length"
    >
      <template #actions>
        <AppButton variant="primary" @click="openCreate">
          <i class="fa-solid fa-plus" aria-hidden="true"></i>
          新增路由
        </AppButton>
      </template>
    </PageHeader>

    <p v-if="error" class="ui-error-banner mb-3 mt-4" role="alert">
      <i class="fa-solid fa-circle-exclamation shrink-0" aria-hidden="true"></i>
      <span>{{ error }}</span>
    </p>

    <!-- 上游连通状态摘要（紧凑自适应网格） -->
    <div class="ui-card mb-4 mt-4 p-4 sm:p-5">
      <div class="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div class="flex flex-wrap items-center gap-2.5">
          <span class="ui-icon-well h-7 w-7 bg-accent-soft text-accent">
            <i class="fa-solid fa-heart-pulse text-[11px]" aria-hidden="true"></i>
          </span>
          <div>
            <h2 class="text-[13.5px] font-semibold leading-tight text-ink">上游连通状态</h2>
            <p class="text-[11px] text-ink-muted">每 30 秒自动探测 /health（不通时回落 /v1/models）</p>
          </div>
        </div>
        <AppButton variant="secondary" size="sm" title="编辑默认上游地址与 Key" @click="openDefaultEdit">
          <i class="fa-solid fa-pen" aria-hidden="true"></i>编辑默认上游
        </AppButton>
      </div>
      <div class="grid grid-cols-1 gap-2.5 md:grid-cols-2 xl:grid-cols-3">
        <div
          v-for="s in statuses"
          :key="s.url"
          class="flex items-center gap-2.5 rounded-xl border px-3 py-2.5 transition-colors"
          :class="s.up ? 'border-line bg-surface/60' : 'border-danger-line bg-danger-soft'"
          :title="statusTitle(s)"
        >
          <span class="ui-dot" :class="s.up ? 'is-up' : 'is-down'" aria-hidden="true"></span>
          <div class="min-w-0 flex-1">
            <div class="flex items-center gap-1.5">
              <span class="truncate font-mono text-[12px] font-medium text-ink">{{ s.url }}</span>
              <StatusBadge v-if="s.isDefault" tone="info">默认</StatusBadge>
            </div>
            <div class="mt-0.5 flex items-center gap-2 text-[11px] text-ink-muted tnum">
              <span :class="s.up ? 'text-success font-medium' : 'text-danger font-medium'">{{ s.up ? '正常' : '不可达' }}</span>
              <span>{{ s.latencyMs >= 0 ? `${s.latencyMs} ms` : '无响应' }}</span>
            </div>
          </div>
        </div>
      </div>
      <div v-if="!loading && statuses.length === 0" class="py-5 text-center text-[13px] text-ink-muted">
        暂无上游实例
      </div>
    </div>

    <!-- 路由表 -->
    <div class="ui-table-wrap" tabindex="0" role="region" aria-label="模型路由列表">
      <table class="ui-table min-w-[1080px]">
        <thead>
          <tr>
            <th>模型</th>
            <th>上游地址</th>
            <th>上游 Key</th>
            <th>备注</th>
            <th>更新时间</th>
            <th class="text-right">操作</th>
          </tr>
        </thead>
        <tbody>
          <!-- 默认上游作为首行：未命中任何路由的模型（如 qwen3）的发向，不可删除，只能编辑 -->
          <tr class="is-default-route">
            <td>
              <div class="flex flex-wrap items-center gap-2">
                <StatusBadge tone="info" :dot="true">默认</StatusBadge>
                <span class="text-[12px] text-ink-secondary">未命中下方路由的模型（如 qwen3）</span>
              </div>
            </td>
            <td>
              <div class="flex items-center gap-2">
                <span
                  class="ui-dot"
                  :class="statusOf(meta.defaultUpstream)?.up ? 'is-up' : (statusOf(meta.defaultUpstream) ? 'is-down' : 'is-unknown')"
                  :title="statusOf(meta.defaultUpstream) ? (statusOf(meta.defaultUpstream).up ? '上游正常' : '上游不可达') : '尚未探测'"
                  aria-hidden="true"
                ></span>
                <span class="font-mono text-[12px] font-medium text-ink">{{ meta.defaultUpstream }}</span>
              </div>
            </td>
            <td>
              <span class="ui-code-pill">{{ meta.defaultApiKeyMasked || '无' }}</span>
            </td>
            <td class="text-[12px] text-ink-muted">默认上游（兜底）</td>
            <td class="text-[12px] tnum text-ink-muted">{{ fmtTime(meta.defaultUpdatedAt) }}</td>
            <td>
              <div class="flex items-center justify-end gap-1">
                <AppButton
                  variant="ghost"
                  size="sm"
                  title="立即探测默认上游连通性"
                  :disabled="testingDefault"
                  @click="doTestDefault"
                >
                  <i
                    :class="testingDefault ? 'fa-solid fa-spinner fa-spin' : 'fa-solid fa-plug'"
                    aria-hidden="true"
                  ></i>
                  {{ testingDefault ? '探测中' : '测试' }}
                </AppButton>
                <AppButton variant="ghost" size="sm" title="编辑默认上游地址与 Key" @click="openDefaultEdit">
                  <i class="fa-solid fa-pen" aria-hidden="true"></i>编辑
                </AppButton>
              </div>
            </td>
          </tr>
          <tr v-if="!loading && routes.length === 0">
            <td colspan="6" class="px-4 py-10 text-center text-ink-muted">
              暂无自定义路由，点击右上角“新增路由”创建
            </td>
          </tr>
          <tr v-for="r in routes" :key="r.id">
            <td>
              <div class="flex flex-wrap gap-1.5">
                <span
                  v-for="m in r.models"
                  :key="m"
                  class="ui-code-pill"
                >{{ m }}</span>
              </div>
            </td>
            <td>
              <div class="flex items-center gap-2">
                <span
                  class="ui-dot"
                  :class="statusOf(r.upstream)?.up ? 'is-up' : (statusOf(r.upstream) ? 'is-down' : 'is-unknown')"
                  :title="statusOf(r.upstream) ? (statusOf(r.upstream).up ? '上游正常' : '上游不可达') : '尚未探测'"
                  aria-hidden="true"
                ></span>
                <span class="font-mono text-[12px] text-ink">{{ r.upstream }}</span>
              </div>
            </td>
            <td>
              <span class="ui-code-pill">{{ r.apiKeyMasked || '无' }}</span>
            </td>
            <td class="text-[12px] text-ink-muted">{{ r.remark || '—' }}</td>
            <td class="text-[12px] tnum text-ink-muted">{{ fmtTime(r.updatedAt) }}</td>
            <td>
              <div class="flex items-center justify-end gap-1">
                <AppButton
                  variant="ghost"
                  size="sm"
                  title="立即探测该上游连通性"
                  :disabled="testingIds.includes(r.id)"
                  @click="doTest(r)"
                >
                  <i
                    :class="testingIds.includes(r.id) ? 'fa-solid fa-spinner fa-spin' : 'fa-solid fa-plug'"
                    aria-hidden="true"
                  ></i>
                  {{ testingIds.includes(r.id) ? '探测中' : '测试' }}
                </AppButton>
                <AppButton variant="ghost" size="sm" title="编辑模型、上游与 Key" @click="openEdit(r)">
                  <i class="fa-solid fa-pen" aria-hidden="true"></i>编辑
                </AppButton>
                <AppButton variant="danger" size="sm" title="删除该路由" @click="deleteTarget = r">
                  <i class="fa-solid fa-trash-can" aria-hidden="true"></i>删除
                </AppButton>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 新增 -->
    <AppModal
      :open="showCreate"
      title="新增路由"
      subtitle="保存后即时生效：命中模型名的请求将转发到该上游，其余仍走默认上游"
      size="md"
      @close="showCreate = false"
    >
      <div class="space-y-3">
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">模型名（多个用逗号分隔）</label>
          <input v-model="form.models" type="text" class="ui-input" placeholder="如：glimmer, glimmer-lite" />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">上游地址</label>
          <input v-model="form.upstream" type="text" class="ui-input" placeholder="如：http://192.168.2.185:18086" />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">上游 Key（可选，转发时替换为 Bearer 鉴权）</label>
          <input v-model="form.apiKey" type="text" class="ui-input" placeholder="留空表示该上游不带鉴权" />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">备注（可选）</label>
          <input v-model="form.remark" type="text" class="ui-input" placeholder="如：185 GPU1 llama.cpp 实例" />
        </div>
      </div>
      <template #footer>
        <AppButton variant="secondary" @click="showCreate = false">取消</AppButton>
        <AppButton :loading="busy" :disabled="busy" @click="doCreate">保存并生效</AppButton>
      </template>
    </AppModal>

    <!-- 编辑 -->
    <AppModal
      :open="showEdit"
      title="编辑路由"
      subtitle="保存后即时生效，进行中的请求不受影响"
      size="md"
      @close="showEdit = false"
    >
      <div class="space-y-3">
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">模型名（多个用逗号分隔）</label>
          <input v-model="form.models" type="text" class="ui-input" placeholder="如：glimmer, glimmer-lite" />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">上游地址</label>
          <input v-model="form.upstream" type="text" class="ui-input" placeholder="如：http://192.168.2.185:18086" />
        </div>
        <div>
          <div class="mb-1 flex items-baseline justify-between gap-2">
            <label class="text-[12px] text-ink-muted">上游 Key</label>
          </div>
          <div class="ui-seg w-full">
            <button
              v-for="m in KEY_MODES"
              :key="m.value"
              type="button"
              class="ui-seg-item flex-1 justify-center"
              :class="{ 'ui-seg-active': form.keyMode === m.value }"
              @click="form.keyMode = m.value"
            >{{ m.label }}</button>
          </div>
          <input
            v-if="form.keyMode === 'set'"
            v-model="form.apiKey"
            type="text"
            class="ui-input mt-2"
            placeholder="新的上游 Key"
          />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">备注（可选）</label>
          <input v-model="form.remark" type="text" class="ui-input" placeholder="如：185 GPU1 llama.cpp 实例" />
        </div>
      </div>
      <template #footer>
        <AppButton variant="secondary" @click="showEdit = false">取消</AppButton>
        <AppButton :loading="busy" :disabled="busy" @click="doEdit">保存并生效</AppButton>
      </template>
    </AppModal>

    <!-- 编辑默认上游 -->
    <AppModal
      :open="showDefaultEdit"
      title="编辑默认上游"
      subtitle="未命中路由的模型都发往默认上游；保存后即时生效，无需重启"
      size="md"
      @close="showDefaultEdit = false"
    >
      <div class="space-y-3">
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">上游地址</label>
          <input v-model="defaultForm.upstream" type="text" class="ui-input" placeholder="如：http://192.168.2.185:18082" />
        </div>
        <div>
          <label class="mb-1 block text-[12px] text-ink-muted">上游 Key</label>
          <div class="ui-seg w-full">
            <button
              v-for="m in KEY_MODES"
              :key="m.value"
              type="button"
              class="ui-seg-item flex-1 justify-center"
              :class="{ 'ui-seg-active': defaultForm.keyMode === m.value }"
              @click="defaultForm.keyMode = m.value"
            >{{ m.label }}</button>
          </div>
          <input
            v-if="defaultForm.keyMode === 'set'"
            v-model="defaultForm.apiKey"
            type="text"
            class="ui-input mt-2"
            placeholder="新的上游 Key"
          />
        </div>
      </div>
      <template #footer>
        <AppButton variant="secondary" @click="showDefaultEdit = false">取消</AppButton>
        <AppButton :loading="busy" :disabled="busy" @click="doDefaultEdit">保存并生效</AppButton>
      </template>
    </AppModal>

    <!-- 删除确认 -->
    <AppModal
      :open="!!deleteTarget"
      title="删除路由"
      size="sm"
      @close="deleteTarget = null"
    >
      <p class="text-[13px] leading-6 text-ink-secondary">
        确认删除
        <span class="font-mono text-[12px] font-medium text-ink">{{ (deleteTarget?.models || []).join(', ') }}</span>
        指向 <span class="font-mono text-[12px] font-medium text-ink">{{ deleteTarget?.upstream }}</span> 的路由？
        删除后这些模型的请求立即回落到默认上游。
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
