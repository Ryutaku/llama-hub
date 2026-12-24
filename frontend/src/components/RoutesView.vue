<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { api } from '../api'
import { toast } from '../ui'
import AppButton from './AppButton.vue'
import AppModal from './AppModal.vue'
import AppSelect from './AppSelect.vue'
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

const CUSTOM_UPSTREAM = '__custom__'
const EMPTY_FORM = { id: null, models: '', upstream: '', upstreamChoice: CUSTOM_UPSTREAM, customUpstream: '', apiKey: '', keyMode: 'keep', remark: '' }
const form = ref({ ...EMPTY_FORM })
const defaultForm = ref({ upstream: '', upstreamChoice: CUSTOM_UPSTREAM, customUpstream: '', keyMode: 'keep', apiKey: '' })

const STATUS_POLL_MS = 30000

const KEY_MODES = [
  { value: 'keep', label: '保持不变' },
  { value: 'set', label: '设置新 Key' },
  { value: 'clear', label: '清除' }
]

const upstreamOptions = computed(() => {
  const urls = statuses.value.map(s => s.url).filter(Boolean)
  const current = [meta.value.defaultUpstream, ...routes.value.map(r => r.upstream)]
  return [...new Set([...urls, ...current].filter(Boolean))].map(url => ({ value: url, label: url }))
})

const upstreamChoiceOptions = computed(() => [
  ...upstreamOptions.value,
  { value: CUSTOM_UPSTREAM, label: '自定义上游地址…' }
])

const healthyCount = computed(() => statuses.value.filter(s => s.up).length)

function isKnownUpstream(url) {
  return upstreamOptions.value.some(option => option.value === url)
}

function choiceFor(url) {
  return isKnownUpstream(url) ? url : CUSTOM_UPSTREAM
}

function selectedUpstream(choice, custom) {
  return choice === CUSTOM_UPSTREAM ? String(custom || '').trim() : String(choice || '').trim()
}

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
  const upstream = meta.value.defaultUpstream || ''
  defaultForm.value = {
    upstream,
    upstreamChoice: choiceFor(upstream),
    customUpstream: isKnownUpstream(upstream) ? '' : upstream,
    keyMode: 'keep',
    apiKey: ''
  }
  showDefaultEdit.value = true
}

async function doDefaultEdit() {
  const upstream = selectedUpstream(defaultForm.value.upstreamChoice, defaultForm.value.customUpstream)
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
  const upstream = r.upstream || ''
  form.value = {
    id: r.id,
    models: (r.models || []).join(', '),
    upstream,
    upstreamChoice: choiceFor(upstream),
    customUpstream: isKnownUpstream(upstream) ? '' : upstream,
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
  form.value.upstream = selectedUpstream(form.value.upstreamChoice, form.value.customUpstream)
  if (!form.value.upstream) {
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
      description="把模型请求送到正确的推理服务，保存后立即生效"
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

    <section class="route-overview mb-4 mt-4">
      <div class="route-default-panel">
        <div class="flex items-start justify-between gap-4">
          <div>
            <div class="route-eyebrow"><i class="fa-solid fa-route" aria-hidden="true"></i>默认转发</div>
            <h2 class="mt-2 text-[20px] font-semibold tracking-[-0.03em] text-ink">默认上游</h2>
            <p class="mt-1 max-w-[520px] text-[12px] leading-5 text-ink-secondary">没有命中模型路由的请求都会来到这里。它是网关的最后一跳，建议优先选择当前在线的上游。</p>
          </div>
          <StatusBadge :tone="statusOf(meta.defaultUpstream)?.up ? 'success' : 'danger'" :dot="true">
            {{ statusOf(meta.defaultUpstream)?.up ? '在线' : '不可达' }}
          </StatusBadge>
        </div>
        <div class="mt-5 flex flex-wrap items-end justify-between gap-4">
          <div class="min-w-0">
            <div class="text-[11px] text-ink-muted">当前地址</div>
            <div class="mt-1 truncate font-mono text-[14px] font-semibold text-ink">{{ meta.defaultUpstream || '尚未配置' }}</div>
            <div class="mt-1 text-[11px] text-ink-muted">{{ meta.defaultApiKeyMasked ? `Key ${meta.defaultApiKeyMasked}` : '未配置上游 Key' }}</div>
          </div>
          <div class="flex shrink-0 gap-2">
            <AppButton variant="secondary" size="sm" :disabled="testingDefault" @click="doTestDefault">
              <i :class="testingDefault ? 'fa-solid fa-spinner fa-spin' : 'fa-solid fa-plug'" aria-hidden="true"></i>
              {{ testingDefault ? '探测中' : '测试连接' }}
            </AppButton>
            <AppButton variant="primary" size="sm" @click="openDefaultEdit">
              <i class="fa-solid fa-sliders" aria-hidden="true"></i>更换上游
            </AppButton>
          </div>
        </div>
      </div>
      <div class="route-health-panel">
        <div class="flex items-center justify-between gap-3">
          <div>
            <div class="route-eyebrow"><i class="fa-solid fa-heart-pulse" aria-hidden="true"></i>上游池</div>
            <div class="mt-1 text-[13px] font-semibold text-ink">{{ healthyCount }} / {{ statuses.length }} 个上游在线</div>
          </div>
          <span class="text-[11px] text-ink-muted">每 30 秒探测</span>
        </div>
        <div class="mt-4 grid gap-2">
        <div
          v-for="s in statuses"
          :key="s.url"
          class="route-health-item"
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
        <div v-if="!loading && statuses.length === 0" class="py-5 text-center text-[12px] text-ink-muted">暂无上游实例</div>
      </div>
    </section>

    <!-- 路由表 -->
    <div class="route-list-heading">
      <div>
        <h2 class="text-[16px] font-semibold tracking-[-0.02em] text-ink">模型路由</h2>
        <p class="mt-1 text-[12px] text-ink-muted">命中模型名后，优先使用指定上游；没有命中的请求回到默认上游。</p>
      </div>
      <span class="route-count">{{ routes.length }} 条自定义规则</span>
    </div>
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
            <td class="text-[12px] text-ink-muted">默认上游</td>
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
          <AppSelect v-model="form.upstreamChoice" :options="upstreamChoiceOptions" aria-label="选择上游" />
          <input
            v-if="form.upstreamChoice === CUSTOM_UPSTREAM"
            v-model="form.customUpstream"
            type="url"
            class="ui-input mt-2"
            placeholder="输入完整地址，如：http://192.168.2.185:18086"
          />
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
          <AppSelect v-model="form.upstreamChoice" :options="upstreamChoiceOptions" aria-label="选择上游" />
          <input
            v-if="form.upstreamChoice === CUSTOM_UPSTREAM"
            v-model="form.customUpstream"
            type="url"
            class="ui-input mt-2"
            placeholder="输入完整地址，如：http://192.168.2.185:18086"
          />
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
          <AppSelect v-model="defaultForm.upstreamChoice" :options="upstreamChoiceOptions" aria-label="选择默认上游" />
          <input
            v-if="defaultForm.upstreamChoice === CUSTOM_UPSTREAM"
            v-model="defaultForm.customUpstream"
            type="url"
            class="ui-input mt-2"
            placeholder="输入完整地址，如：http://192.168.2.185:18082"
          />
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
:deep(.ui-dialog-body) {
  background: linear-gradient(180deg, color-mix(in srgb, var(--bg-subtle) 48%, transparent), transparent 28%);
}

.route-overview {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(280px, 0.65fr);
  gap: 12px;
}

.route-default-panel,
.route-health-panel {
  min-width: 0;
  border: 1px solid var(--border-default);
  border-radius: 16px;
  background: var(--surface-glass-strong);
  box-shadow: var(--shadow-card), var(--surface-edge);
}

.route-default-panel {
  padding: 22px 24px;
  background:
    radial-gradient(420px 180px at 100% 0%, var(--accent-soft), transparent 72%),
    var(--surface-glass-strong);
}

.route-health-panel {
  padding: 18px;
}

.route-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: var(--accent);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.route-health-item {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 9px 10px;
  border: 1px solid var(--border-subtle);
  border-radius: 10px;
  background: var(--bg-subtle);
}

.route-list-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 16px;
  margin: 22px 2px 10px;
}

.route-count {
  flex: 0 0 auto;
  padding: 5px 9px;
  border: 1px solid var(--border-subtle);
  border-radius: 999px;
  color: var(--text-muted);
  font-size: 11px;
  background: var(--bg-subtle);
}

@media (max-width: 900px) {
  .route-overview {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .route-default-panel {
    padding: 18px;
  }

  .route-list-heading {
    align-items: flex-start;
    flex-direction: column;
    gap: 8px;
  }
}

:deep(th.text-right) {
  text-align: right;
}
</style>
