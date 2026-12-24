<script setup>
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue'

const props = defineProps({
  total: { type: Number, default: 0 },
  page: { type: Number, default: 1 },
  size: { type: Number, default: 15 }
})

const emit = defineEmits(['update:page', 'update:size', 'change'])

const SIZES = [10, 15, 20, 50, 100]
const SIZE_MENU_HEIGHT_PX = 132

const totalPages = computed(() => Math.max(1, Math.ceil(props.total / props.size)))
const cur = computed(() => Math.min(Math.max(props.page, 1), totalPages.value))
const start = computed(() => (props.total === 0 ? 0 : (cur.value - 1) * props.size + 1))
const end = computed(() => (props.total === 0 ? 0 : Math.min(cur.value * props.size, props.total)))

watch([() => props.total, () => props.size], () => {
  if (props.page > totalPages.value) {
    emit('update:page', totalPages.value)
    emit('change')
  }
})

const pageItems = computed(() => {
  const c = cur.value
  const t = totalPages.value
  if (t <= 7) return Array.from({ length: t }, (_, i) => i + 1)
  const left = Math.max(1, Math.min(c - 2, t - 5))
  const right = Math.min(t, left + 4)
  const items = []
  if (left > 1) {
    items.push(1)
    if (left > 2) items.push('gap')
  }
  for (let p = left; p <= right; p++) items.push(p)
  if (right < t) {
    if (right < t - 1) items.push('gap')
    items.push(t)
  }
  return items
})

function fmt(n) {
  return Number(n).toLocaleString()
}

function go(p) {
  const n = Math.min(Math.max(p, 1), totalPages.value)
  if (n === props.page) return
  emit('update:page', n)
  emit('change')
}

function setSize(s) {
  if (s === props.size) return
  emit('update:size', s)
  emit('update:page', 1)
  emit('change')
}

const sizeOpen = ref(false)
const sizeUp = ref(false)
const sizeBox = ref(null)

function toggleSize() {
  if (sizeOpen.value) {
    sizeOpen.value = false
    return
  }
  const btn = sizeBox.value && sizeBox.value.querySelector('.page-size-btn')
  if (btn) {
    const rect = btn.getBoundingClientRect()
    sizeUp.value =
      window.innerHeight - rect.bottom < SIZE_MENU_HEIGHT_PX && rect.top > SIZE_MENU_HEIGHT_PX
  }
  sizeOpen.value = true
}

function pickSize(s) {
  sizeOpen.value = false
  setSize(s)
}

function onDocMouseDown(e) {
  if (sizeBox.value && !sizeBox.value.contains(e.target)) {
    sizeOpen.value = false
  }
}

function onKeydown(e) {
  if (e.key === 'Escape') sizeOpen.value = false
}

function onResize() {
  sizeOpen.value = false
}

onMounted(() => {
  document.addEventListener('mousedown', onDocMouseDown)
  document.addEventListener('keydown', onKeydown)
  window.addEventListener('resize', onResize)
})
onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocMouseDown)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('resize', onResize)
})
</script>

<template>
  <div v-if="total === 0" class="pagination-stats">共 0 条</div>
  <div v-else class="pagination-bar">
    <div class="pagination-left">
      <span class="pagination-stats">显示第 {{ fmt(start) }} 到 {{ fmt(end) }} 条，共 {{ fmt(total) }} 条</span>
      <div ref="sizeBox" class="size-dropdown">
        <div class="size-anchor">
          <button type="button" class="page-size-btn" :class="{ open: sizeOpen }" @click="toggleSize">
            {{ size }}
            <i class="fa-solid fa-chevron-down size-caret" aria-hidden="true"></i>
          </button>
          <ul v-if="sizeOpen" class="size-menu" :class="{ up: sizeUp }" role="listbox" aria-label="每页条数">
            <li
              v-for="s in SIZES"
              :key="s"
              class="size-option"
              :class="{ active: s === size }"
              role="option"
              :aria-selected="s === size"
              @click="pickSize(s)"
            >
              <span>{{ s }}</span>
              <i v-if="s === size" class="fa-solid fa-check text-[10px]" aria-hidden="true"></i>
            </li>
          </ul>
        </div>
        <span class="size-hint">条 / 页</span>
      </div>
    </div>

    <nav class="page-nav" aria-label="分页导航">
      <button type="button" class="page-item" title="上一页" aria-label="上一页" :disabled="cur <= 1" @click="go(cur - 1)">
        <i class="fa-solid fa-chevron-left" aria-hidden="true"></i>
      </button>
      <template v-for="(it, i) in pageItems" :key="`${i}-${it}`">
        <span v-if="it === 'gap'" class="page-item page-ellipsis">…</span>
        <button
          v-else
          type="button"
          class="page-item"
          :class="{ 'page-active': it === cur }"
          :aria-current="it === cur ? 'page' : undefined"
          @click="go(it)"
        >{{ it }}</button>
      </template>
      <button type="button" class="page-item" title="下一页" aria-label="下一页" :disabled="cur >= totalPages" @click="go(cur + 1)">
        <i class="fa-solid fa-chevron-right" aria-hidden="true"></i>
      </button>
    </nav>
  </div>
</template>

<style scoped>
.pagination-bar {
  margin-top: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.pagination-left {
  display: flex;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
}

.pagination-stats {
  font-size: 12px;
  color: var(--text-muted);
  font-variant-numeric: tabular-nums;
}

.size-dropdown {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.size-anchor {
  position: relative;
  display: inline-flex;
}

.page-size-btn {
  height: 32px;
  min-width: 62px;
  padding: 0 9px;
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border: 1px solid var(--border-default);
  border-radius: 8px;
  background: var(--surface-glass);
  color: var(--text-primary);
  font-size: 12px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
}

.page-size-btn:hover,
.page-size-btn.open {
  border-color: var(--border-strong);
  background: var(--bg-hover);
}

.size-caret {
  font-size: 9px;
  color: var(--text-muted);
  transition: transform 0.15s ease;
}

.page-size-btn.open .size-caret {
  transform: rotate(180deg);
}

.size-hint {
  font-size: 12px;
  color: var(--text-muted);
  white-space: nowrap;
}

.size-menu {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  z-index: 30;
  min-width: 100%;
  width: max-content;
  margin: 0;
  padding: 4px;
  list-style: none;
  display: flex;
  flex-direction: column;
  background: var(--surface-glass-strong);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: 1px solid var(--border-default);
  border-radius: 10px;
  box-shadow: var(--shadow-pop), var(--surface-edge);
}

.size-menu.up {
  top: auto;
  bottom: calc(100% + 6px);
}

.size-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 6px 10px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  color: var(--text-secondary);
  white-space: nowrap;
  cursor: pointer;
}

.size-option:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.size-option.active {
  color: var(--accent);
  font-weight: 600;
}

.size-option.active .fa-check {
  color: var(--accent);
}

.page-nav {
  display: inline-flex;
  align-items: center;
  overflow: hidden;
  background: var(--surface-glass);
  border: 1px solid var(--border-default);
  border-radius: 10px;
  box-shadow: var(--shadow-card), var(--surface-edge);
}

.page-item {
  height: 33px;
  min-width: 33px;
  padding: 0 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  border: 0;
  border-right: 1px solid var(--border-subtle);
  background: transparent;
  color: var(--text-secondary);
  font-size: 12px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
  user-select: none;
}

.page-item:last-child {
  border-right: 0;
}

.page-item i {
  font-size: 10px;
}

.page-item:hover:not(:disabled):not(.page-active) {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.page-item:disabled {
  color: var(--text-muted);
  opacity: 0.5;
  cursor: not-allowed;
}

.page-item.page-active {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}

.page-ellipsis {
  min-width: 28px;
  color: var(--text-muted);
  cursor: default;
}
</style>
