import { ref } from 'vue'

/**
 * 主题方案与 <meta name="color-scheme"> 绑定：
 * - 'light dark' 表示跟随系统
 * - 'light' / 'dark' 表示用户显式覆盖
 */
export const THEME_STORAGE_KEY = 'color-scheme'
export const THEME_LIGHT = 'light'
export const THEME_DARK = 'dark'
export const THEME_SYSTEM = 'light dark'

const DARK_MEDIA_QUERY = '(prefers-color-scheme: dark)'
const META_SELECTOR = 'meta[name="color-scheme"]'

const darkMedia = window.matchMedia(DARK_MEDIA_QUERY)

function readStoredTheme() {
  try {
    const value = localStorage.getItem(THEME_STORAGE_KEY)
    return value === THEME_LIGHT || value === THEME_DARK ? value : null
  } catch (e) {
    return null
  }
}

function readMetaScheme() {
  const meta = document.querySelector(META_SELECTOR)
  return meta ? meta.getAttribute('content') : null
}

function applyMetaScheme(value) {
  const meta = document.querySelector(META_SELECTOR)
  if (meta) meta.setAttribute('content', value)
}

function resolveIsDark() {
  const scheme = readMetaScheme()
  if (scheme === THEME_DARK) return true
  if (scheme === THEME_LIGHT) return false
  return darkMedia.matches
}

/** 当前实际渲染是否为深色 */
export const isDark = ref(resolveIsDark())

/**
 * 两态切换：目标方案 = 当前渲染方案的反色。
 * 目标与系统偏好一致时清除存储、回到跟随系统；否则写入字面量覆盖。
 */
export function toggleTheme() {
  const target = isDark.value ? THEME_LIGHT : THEME_DARK
  const systemPrefersDark = darkMedia.matches
  const targetMatchesSystem = (target === THEME_DARK) === systemPrefersDark

  if (targetMatchesSystem) {
    try {
      localStorage.removeItem(THEME_STORAGE_KEY)
    } catch (e) {
      /* 隐私模式下 localStorage 不可用，仍按内存状态切换 */
    }
    applyMetaScheme(THEME_SYSTEM)
  } else {
    try {
      localStorage.setItem(THEME_STORAGE_KEY, target)
    } catch (e) {
      /* 同上 */
    }
    applyMetaScheme(target)
  }

  isDark.value = target === THEME_DARK
}

let listening = false

/** 同步外部变化，返回清理函数 */
export function initTheme() {
  if (listening) return () => {}
  listening = true

  const stored = readStoredTheme()
  if (stored) applyMetaScheme(stored)

  const sync = () => {
    isDark.value = resolveIsDark()
  }

  const onMediaChange = () => {
    // 只同步渲染结果，不清除用户已存储的覆盖值
    sync()
  }

  const onStorage = (event) => {
    if (event.key !== null && event.key !== THEME_STORAGE_KEY) return
    applyMetaScheme(readStoredTheme() || THEME_SYSTEM)
    sync()
  }

  window.addEventListener('storage', onStorage)
  darkMedia.addEventListener('change', onMediaChange)
  sync()

  return () => {
    window.removeEventListener('storage', onStorage)
    darkMedia.removeEventListener('change', onMediaChange)
    listening = false
  }
}
