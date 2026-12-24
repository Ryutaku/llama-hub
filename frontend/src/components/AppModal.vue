<script>
// 模块级自增，保证每个实例的标题 ID 唯一
let dialogSeq = 0
</script>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  size: { type: String, default: 'md' },
  closedby: { type: String, default: 'any' }
})

const emit = defineEmits(['close', 'update:open'])

const dialogEl = ref(null)
const titleId = `app-modal-title-${++dialogSeq}`
const subtitleId = `app-modal-subtitle-${dialogSeq}`

const sizeClass = computed(() => {
  const map = { sm: 'is-sm', md: 'is-md', lg: 'is-lg' }
  return map[props.size] || map.md
})

const supportsClosedBy =
  typeof HTMLDialogElement !== 'undefined' && 'closedBy' in HTMLDialogElement.prototype

let unmounting = false

function openDialog() {
  const el = dialogEl.value
  if (!el || el.open) return
  el.returnValue = ''
  if (typeof el.showModal === 'function') {
    el.showModal()
  } else {
    el.setAttribute('open', '')
  }
}

function closeDialog() {
  const el = dialogEl.value
  if (!el || !el.open) return
  el.close()
}

watch(
  () => props.open,
  (value) => {
    if (value) openDialog()
    else closeDialog()
  },
  { flush: 'post' }
)

onMounted(() => {
  if (props.open) openDialog()
})

onBeforeUnmount(() => {
  unmounting = true
  const el = dialogEl.value
  if (el && el.open) el.close()
})

function onNativeClose() {
  const el = dialogEl.value
  if (el) el.returnValue = ''
  if (unmounting) return
  emit('update:open', false)
  emit('close')
}

function onCancel(event) {
  if (props.closedby === 'none') event.preventDefault()
}

// Safari 等不支持 closedby 的浏览器：仅 closedby="any" 时补回点击遮罩关闭
let pointerDownOutside = false

function isOutsideDialog(event) {
  const el = dialogEl.value
  if (!el) return false
  const rect = el.getBoundingClientRect()
  return (
    event.clientX < rect.left ||
    event.clientX > rect.right ||
    event.clientY < rect.top ||
    event.clientY > rect.bottom
  )
}

function onPointerDown(event) {
  if (supportsClosedBy || props.closedby !== 'any') {
    pointerDownOutside = false
    return
  }
  pointerDownOutside = isOutsideDialog(event)
}

function onPointerUp(event) {
  if (!pointerDownOutside) return
  pointerDownOutside = false
  if (isOutsideDialog(event)) closeDialog()
}
</script>

<template>
  <dialog
    ref="dialogEl"
    class="ui-dialog"
    :class="sizeClass"
    :aria-labelledby="titleId"
    :aria-describedby="subtitle ? subtitleId : undefined"
    :closedby="closedby"
    @close="onNativeClose"
    @cancel="onCancel"
    @pointerdown="onPointerDown"
    @pointerup="onPointerUp"
  >
    <div class="ui-dialog-panel">
      <header class="ui-dialog-header">
        <div class="min-w-0">
          <h2 :id="titleId" class="ui-dialog-title">{{ title }}</h2>
          <p v-if="subtitle" :id="subtitleId" class="ui-dialog-subtitle">{{ subtitle }}</p>
        </div>
        <button
          v-if="closedby !== 'none'"
          type="button"
          class="ui-dialog-close"
          aria-label="关闭"
          @click="closeDialog"
        >
          <i class="fa-solid fa-xmark" aria-hidden="true"></i>
        </button>
      </header>

      <div class="ui-dialog-body">
        <slot />
      </div>

      <footer v-if="$slots.footer" class="ui-dialog-footer">
        <slot name="footer" />
      </footer>
    </div>
  </dialog>
</template>

<style scoped>
.ui-dialog {
  width: min(calc(100vw - 2rem), var(--ui-dialog-width, 520px));
  max-width: none;
  max-height: calc(100dvh - 3rem);
  margin: auto;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--text-primary);
  overflow: visible;
}

.ui-dialog[open] {
  display: flex;
}

.ui-dialog.is-sm {
  --ui-dialog-width: 384px;
}

.ui-dialog.is-md {
  --ui-dialog-width: 520px;
}

.ui-dialog.is-lg {
  --ui-dialog-width: 720px;
}

.ui-dialog::backdrop {
  background:
    radial-gradient(900px 520px at 15% 0%, rgb(37 99 235 / 0.12), transparent 65%),
    rgb(15 23 42 / 0.2);
  backdrop-filter: blur(14px) saturate(125%);
  -webkit-backdrop-filter: blur(14px) saturate(125%);
}

.ui-dialog-panel {
  display: flex;
  flex-direction: column;
  width: 100%;
  max-height: calc(100dvh - 3rem);
  overflow: hidden;
  background: var(--surface-modal);
  backdrop-filter: blur(22px) saturate(150%);
  -webkit-backdrop-filter: blur(22px) saturate(150%);
  border: 1px solid color-mix(in srgb, var(--accent) 16%, var(--border-default));
  border-radius: 18px;
  box-shadow:
    0 30px 80px -30px color-mix(in srgb, var(--accent) 26%, rgba(15, 23, 42, 0.38)),
    0 10px 28px rgba(15, 23, 42, 0.08),
    var(--surface-edge);
  animation: ui-dialog-in 0.18s cubic-bezier(0.22, 1, 0.36, 1);
}

.ui-dialog-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 22px 16px;
  border-bottom: 1px solid color-mix(in srgb, var(--accent) 12%, var(--border-subtle));
}

.ui-dialog-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: -0.015em;
  color: var(--text-primary);
}

.ui-dialog-subtitle {
  margin: 4px 0 0;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--text-muted);
}

.ui-dialog-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  flex: 0 0 auto;
  border: 1px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: var(--text-muted);
  font-size: 13px;
  cursor: pointer;
}

.ui-dialog-close:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.ui-dialog-body {
  padding: 20px 22px;
  overflow-y: auto;
  overscroll-behavior: contain;
}

.ui-dialog-footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding: 14px 22px;
  border-top: 1px solid color-mix(in srgb, var(--accent) 12%, var(--border-subtle));
  background: linear-gradient(
    180deg,
    color-mix(in srgb, var(--accent-soft) 48%, transparent),
    color-mix(in srgb, var(--accent-soft) 28%, transparent)
  );
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
}
</style>
