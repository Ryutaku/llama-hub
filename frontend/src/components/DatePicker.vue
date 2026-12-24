<template>
  <div ref="root" class="relative inline-block">
    <input
      :value="modelValue"
      readonly
      class="ui-input dp-input"
      :placeholder="placeholder"
      @click="show"
      @focus="show"
      @keydown.esc.stop="doClose"
    />
    <i class="fa-regular fa-calendar dp-icon" aria-hidden="true"></i>

    <div v-if="open" class="dp-popover">
      <div class="dp-header">
        <button type="button" class="dp-nav" aria-label="上个月" @click="shiftMonth(-1)">‹</button>
        <div class="dp-title tnum">{{ viewYear }} 年 {{ viewMonth + 1 }} 月</div>
        <button type="button" class="dp-nav" aria-label="下个月" @click="shiftMonth(1)">›</button>
      </div>
      <div class="dp-weekdays">
        <span v-for="w in weekdayNames" :key="w">{{ w }}</span>
      </div>
      <div class="dp-grid">
        <button
          v-for="cell in cells"
          :key="cell.key"
          type="button"
          class="dp-day"
          :class="cellClass(cell)"
          @click="pick(cell)"
        >{{ cell.day }}</button>
      </div>
      <div class="dp-footer">
        <span class="dp-hint">选择日期</span>
        <button type="button" class="dp-today" @click="pickToday">今天</button>
      </div>
    </div>
  </div>
</template>

<script>
import { computed, onMounted, onUnmounted, ref } from 'vue'

function fmt(d) {
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return d.getFullYear() + '-' + m + '-' + day
}

function parseDate(s) {
  if (!s) return null
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(s))
  if (!m) return null
  const d = new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]))
  return isNaN(d.getTime()) ? null : d
}

function sameDate(a, b) {
  return a && b &&
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
}

let activePicker = null

export default {
  name: 'DatePicker',
  props: {
    modelValue: { type: String, default: '' },
    placeholder: { type: String, default: '选择日期' }
  },
  emits: ['update:modelValue'],
  setup(props, { emit }) {
    const now = new Date()
    const root = ref(null)
    const open = ref(false)
    const viewYear = ref(now.getFullYear())
    const viewMonth = ref(now.getMonth())

    function closeIfActive() {
      if (activePicker === doClose) {
        activePicker = null
      }
    }

    function doClose() {
      open.value = false
      closeIfActive()
    }

    const weekdayNames = ['日', '一', '二', '三', '四', '五', '六']

    const cells = computed(() => {
      const first = new Date(viewYear.value, viewMonth.value, 1)
      const start = new Date(viewYear.value, viewMonth.value, 1 - first.getDay())
      const out = []
      for (let i = 0; i < 42; i++) {
        const d = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i)
        out.push({
          date: d,
          day: d.getDate(),
          key: d.getTime(),
          inMonth: d.getMonth() === viewMonth.value
        })
      }
      return out
    })

    function cellClass(cell) {
      const date = cell.date
      const cls = []
      if (!cell.inMonth) {
        cls.push('muted')
      }
      if (sameDate(date, parseDate(props.modelValue))) {
        cls.push('selected')
      } else if (sameDate(date, new Date())) {
        cls.push('today')
      }
      return cls
    }

    function pick(cell) {
      emit('update:modelValue', fmt(cell.date))
      doClose()
    }

    function pickToday() {
      emit('update:modelValue', fmt(new Date()))
      doClose()
    }

    function shiftMonth(n) {
      const d = new Date(viewYear.value, viewMonth.value + n, 1)
      viewYear.value = d.getFullYear()
      viewMonth.value = d.getMonth()
    }

    function show() {
      if (activePicker && activePicker !== doClose) {
        activePicker()
      }
      open.value = true
      activePicker = doClose
      const d = parseDate(props.modelValue) || new Date()
      viewYear.value = d.getFullYear()
      viewMonth.value = d.getMonth()
    }

    function onDocMousedown(e) {
      if (root.value && !root.value.contains(e.target)) {
        doClose()
      }
    }

    function onDocKeydown(e) {
      if (e.key === 'Escape' && open.value) {
        e.stopPropagation()
        doClose()
      }
    }

    function onHide() {
      doClose()
    }

    onMounted(() => {
      document.addEventListener('mousedown', onDocMousedown)
      document.addEventListener('keydown', onDocKeydown)
      window.addEventListener('resize', onHide)
      window.addEventListener('scroll', onHide, true)
    })
    onUnmounted(() => {
      document.removeEventListener('mousedown', onDocMousedown)
      document.removeEventListener('keydown', onDocKeydown)
      window.removeEventListener('resize', onHide)
      window.removeEventListener('scroll', onHide, true)
    })

    return {
      root,
      open,
      viewYear,
      viewMonth,
      cells,
      weekdayNames,
      cellClass,
      pick,
      pickToday,
      shiftMonth,
      show,
      doClose
    }
  }
}
</script>

<style scoped>
.dp-input {
  width: 150px;
  padding-right: 28px;
  font-size: 12px;
  cursor: pointer;
}

.dp-icon {
  position: absolute;
  top: 50%;
  right: 9px;
  transform: translateY(-50%);
  font-size: 11px;
  color: var(--text-muted);
  pointer-events: none;
}

.dp-popover {
  position: absolute;
  z-index: 2000;
  left: 0;
  top: calc(100% + 6px);
  width: 276px;
  padding: 12px;
  background: var(--surface-glass-strong);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: 1px solid var(--border-default);
  border-radius: 14px;
  box-shadow: var(--shadow-pop), var(--surface-edge);
}

.dp-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.dp-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.dp-nav {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border: 1px solid var(--border-default);
  border-radius: 6px;
  background: var(--surface-glass);
  color: var(--text-secondary);
  font-size: 14px;
  line-height: 1;
  cursor: pointer;
}

.dp-nav:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.dp-weekdays,
.dp-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 2px;
}

.dp-weekdays {
  margin-bottom: 2px;
  color: var(--text-muted);
  font-size: 11px;
  text-align: center;
}

.dp-day {
  height: 30px;
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: var(--text-primary);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
}

.dp-day:hover {
  background: var(--bg-hover);
}

.dp-day.muted {
  color: var(--text-muted);
  opacity: 0.6;
}

.dp-day.today {
  border-color: var(--accent);
  color: var(--accent);
  font-weight: 600;
}

.dp-day.selected {
  border-color: transparent;
  background: var(--accent);
  color: var(--accent-contrast);
  font-weight: 600;
}

.dp-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--border-subtle);
}

.dp-hint {
  font-size: 11px;
  color: var(--text-muted);
}

.dp-today {
  height: 26px;
  padding: 0 10px;
  border: 1px solid var(--border-default);
  border-radius: 6px;
  background: var(--surface-glass);
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
}

.dp-today:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
}
</style>
