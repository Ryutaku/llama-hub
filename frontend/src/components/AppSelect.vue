<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: [String, Number], default: '' },
  // 选项数组：[{ value, label, disabled? }]
  options: { type: Array, default: () => [] },
  placeholder: { type: String, default: '全部' },
  ariaLabel: { type: String, default: '' },
  disabled: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue'])

const root = ref(null)
const open = ref(false)
const trigger = ref(null)
const listRef = ref(null)
const activeIndex = ref(-1)
const placement = ref('down')
const popoverStyle = ref({})
const popoverTarget = ref('body')

const selectedIndex = computed(() =>
  props.options.findIndex((o) => String(o.value) === String(props.modelValue))
)

const currentLabel = computed(() => {
  const i = selectedIndex.value
  return i >= 0 ? props.options[i].label : props.placeholder
})

// 单实例展开管理：展开一个时收起其它（与 DatePicker 一致）
let activeSelect = null

function closeIfActive() {
  if (activeSelect === close) {
    activeSelect = null
  }
}

function close() {
  open.value = false
  closeIfActive()
}

function openList() {
  if (props.disabled) return
  if (activeSelect && activeSelect !== close) activeSelect()
  open.value = true
  activeSelect = close
  const base = selectedIndex.value >= 0 ? selectedIndex.value : firstEnabledIndex()
  activeIndex.value = base
  nextTick(updatePlacement)
}

function toggle() {
  if (open.value) close()
  else openList()
}

function firstEnabledIndex() {
  const i = props.options.findIndex((o) => !o.disabled)
  return i
}

function moveActive(step) {
  const n = props.options.length
  if (!n) return
  let i = activeIndex.value
  for (let k = 0; k < n; k++) {
    i = (i + step + n) % n
    if (!props.options[i].disabled) {
      activeIndex.value = i
      nextTick(scrollActiveIntoView)
      return
    }
  }
}

function scrollActiveIntoView() {
  const el = listRef.value && listRef.value.querySelector('[data-active="true"]')
  if (el) el.scrollIntoView({ block: 'nearest' })
}

function choose(i) {
  const opt = props.options[i]
  if (!opt || opt.disabled) return
  emit('update:modelValue', opt.value)
  close()
}

function onTriggerKeydown(e) {
  if (props.disabled) return
  if (!open.value && (e.key === 'Enter' || e.key === ' ' || e.key === 'ArrowDown' || e.key === 'ArrowUp')) {
    e.preventDefault()
    openList()
    return
  }
  if (open.value) {
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      moveActive(1)
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      moveActive(-1)
    } else if (e.key === 'Home') {
      e.preventDefault()
      activeIndex.value = firstEnabledIndex()
      nextTick(scrollActiveIntoView)
    } else if (e.key === 'End') {
      e.preventDefault()
      for (let i = props.options.length - 1; i >= 0; i--) {
        if (!props.options[i].disabled) {
          activeIndex.value = i
          break
        }
      }
      nextTick(scrollActiveIntoView)
    } else if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault()
      if (activeIndex.value >= 0) choose(activeIndex.value)
    } else if (e.key === 'Escape') {
      e.preventDefault()
      e.stopPropagation()
      close()
    } else if (e.key === 'Tab') {
      close()
    }
  }
}

function onDocMousedown(e) {
  const insideTrigger = root.value && root.value.contains(e.target)
  const insidePopover = listRef.value && listRef.value.contains(e.target)
  if (open.value && !insideTrigger && !insidePopover) {
    close()
  }
}

function onDocKeydown(e) {
  if (e.key === 'Escape' && open.value) {
    e.stopPropagation()
    close()
  }
}

function onHide() {
  close()
}

function updatePlacement() {
  if (!open.value || !trigger.value || !listRef.value) return
  const triggerRect = trigger.value.getBoundingClientRect()
  const listHeight = Math.min(listRef.value.scrollHeight, 264) + 12
  const spaceBelow = window.innerHeight - triggerRect.bottom - 12
  const spaceAbove = triggerRect.top - 12
  placement.value = spaceBelow < listHeight && spaceAbove > spaceBelow ? 'up' : 'down'
  const availableHeight = Math.max(96, placement.value === 'up' ? spaceAbove - 6 : spaceBelow - 6)
  popoverStyle.value = {
    left: `${Math.max(8, Math.min(triggerRect.left, window.innerWidth - triggerRect.width - 8))}px`,
    minWidth: `${triggerRect.width}px`,
    maxHeight: `${Math.min(264, availableHeight)}px`,
    ...(placement.value === 'up'
      ? { bottom: `${window.innerHeight - triggerRect.top + 6}px` }
      : { top: `${triggerRect.bottom + 6}px` })
  }
}

function onWindowScroll(e) {
  // 监听了捕获阶段的 scroll，因此下拉列表自身滚动时也会触发这里。
  // 只有滚动组件外部的页面容器才需要收起下拉。
  if ((root.value && root.value.contains(e.target)) || (listRef.value && listRef.value.contains(e.target))) return
  close()
}

// 打开时把当前项滚动到可见区域
watch(open, (v) => {
  if (v) nextTick(() => {
    updatePlacement()
    scrollActiveIntoView()
  })
})

onMounted(() => {
  const dialog = root.value && root.value.closest('dialog')
  if (dialog) popoverTarget.value = dialog
  document.addEventListener('mousedown', onDocMousedown)
  document.addEventListener('keydown', onDocKeydown)
  window.addEventListener('resize', onHide)
  window.addEventListener('scroll', onWindowScroll, true)
})

onUnmounted(() => {
  closeIfActive()
  document.removeEventListener('mousedown', onDocMousedown)
  document.removeEventListener('keydown', onDocKeydown)
  window.removeEventListener('resize', onHide)
  window.removeEventListener('scroll', onWindowScroll, true)
})

const listId = 'app-select-list-' + Math.random().toString(36).slice(2, 9)
</script>

<template>
  <div ref="root" class="as-root">
    <button
      ref="trigger"
      type="button"
      class="ui-select as-trigger"
      :class="{ 'as-open': open }"
      :disabled="disabled"
      :aria-label="ariaLabel"
      aria-haspopup="listbox"
      :aria-expanded="open ? 'true' : 'false'"
      :aria-controls="open ? listId : undefined"
      @click="toggle"
      @keydown="onTriggerKeydown"
    >
      <span class="as-value">{{ currentLabel }}</span>
      <i
        class="fa-solid fa-chevron-down as-caret"
        :class="{ 'as-caret-open': open }"
        aria-hidden="true"
      ></i>
    </button>

    <Teleport v-if="open" :to="popoverTarget">
      <div
        :id="listId"
        ref="listRef"
        class="as-popover"
        :style="popoverStyle"
        role="listbox"
        :aria-label="ariaLabel"
        tabindex="-1"
      >
        <button
          v-for="(opt, i) in options"
          :key="opt.value"
          type="button"
          class="as-option"
          :class="{
            'as-selected': i === selectedIndex,
            'as-active': i === activeIndex,
            'as-disabled': opt.disabled
          }"
          :data-active="i === activeIndex ? 'true' : undefined"
          role="option"
          :aria-selected="i === selectedIndex ? 'true' : 'false'"
          :disabled="opt.disabled"
          @click="choose(i)"
          @mouseenter="activeIndex = i"
        >
          <span class="as-opt-label">{{ opt.label }}</span>
          <i v-if="i === selectedIndex" class="fa-solid fa-check as-check" aria-hidden="true"></i>
        </button>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.as-root {
  position: relative;
  display: block;
  width: 100%;
}

.as-trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  text-align: left;
  cursor: pointer;
}

.as-value {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.as-caret {
  flex: 0 0 auto;
  font-size: 10px;
  color: var(--text-muted);
  transition: transform 0.15s ease;
}

.as-caret-open {
  transform: rotate(180deg);
}

.as-popover {
  position: fixed;
  z-index: 2000;
  box-sizing: border-box;
  width: max-content;
  max-width: 340px;
  max-height: 264px;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 5px;
  background: var(--surface-glass-strong);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: 1px solid var(--border-default);
  border-radius: 11px;
  box-shadow: var(--shadow-pop), var(--surface-edge);
}

.as-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  padding: 7px 10px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--text-primary);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
}

.as-opt-label {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.as-option.as-active {
  background: var(--bg-hover);
}

.as-option.as-selected {
  color: var(--accent);
  font-weight: 600;
}

.as-option.as-selected.as-active {
  background: var(--accent-soft);
}

.as-check {
  flex: 0 0 auto;
  font-size: 11px;
  color: var(--accent);
}

.as-option.as-disabled {
  color: var(--text-muted);
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
