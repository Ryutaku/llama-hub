import { reactive } from 'vue'

const TOAST_DURATION_MS = 3200
const COMPACT_THRESHOLD = 1000
const COMPACT_MILLION = 1000000
const COMPACT_ROUND_AT = 100
const MS_PER_SECOND = 1000
const MS_PER_MINUTE = 60000

export const ui = reactive({
  toastMsg: '',
  toastType: 'info',
  showToast: false,
  toastSeq: 0
})

export function toast(msg, type = 'info') {
  ui.toastMsg = msg
  ui.toastType = type
  ui.showToast = true
  ui.toastSeq += 1
  clearTimeout(toast._timer)
  toast._timer = setTimeout(() => {
    ui.showToast = false
  }, TOAST_DURATION_MS)
}

export function fmtTok(n) {
  if (n == null) return '—'
  const v = Number(n)
  if (v >= COMPACT_MILLION) {
    const x = v / COMPACT_MILLION
    return (x >= COMPACT_ROUND_AT ? Math.round(x) : x.toFixed(1).replace(/\.0$/, '')) + 'M'
  }
  if (v >= COMPACT_THRESHOLD) {
    const x = v / COMPACT_THRESHOLD
    return (x >= COMPACT_ROUND_AT ? Math.round(x) : x.toFixed(1).replace(/\.0$/, '')) + 'k'
  }
  return String(v)
}

export function fmtDuration(v) {
  if (v == null) return '—'
  const n = Number(v)
  if (n >= MS_PER_MINUTE) return (n / MS_PER_MINUTE).toFixed(1).replace(/\.0$/, '') + ' 分钟'
  if (n >= MS_PER_SECOND) return (n / MS_PER_SECOND).toFixed(1).replace(/\.0$/, '') + 's'
  return Math.round(n) + 'ms'
}
