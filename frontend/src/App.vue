<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { api, setUnauthorizedHandler } from './api'
import { ui } from './ui'
import { initTheme, isDark, toggleTheme } from './theme'
import LoginView from './components/LoginView.vue'
import DashboardView from './components/DashboardView.vue'
import ApiKeysView from './components/ApiKeysView.vue'
import RoutesView from './components/RoutesView.vue'
import LogsView from './components/LogsView.vue'
import UsageStatsView from './components/UsageStatsView.vue'
import AuditLogsView from './components/AuditLogsView.vue'
import ChangePasswordModal from './components/ChangePasswordModal.vue'
import BrandLogo from './components/BrandLogo.vue'

const SIDEBAR_STORAGE_KEY = 'llama-hub-sidebar-collapsed'
const UPSTREAM_POLL_MS = 30000
const SIDEBAR_WIDTH_PX = 232
const SIDEBAR_COLLAPSED_WIDTH_PX = 64
const DESKTOP_BREAKPOINT_PX = 1024

const NAV_GROUPS = [
  {
    key: 'observe',
    label: '观测分析',
    items: [
      { key: 'dashboard', label: '仪表盘', icon: 'fa-solid fa-gauge-high' },
      { key: 'usage', label: '用量统计', icon: 'fa-solid fa-chart-column' },
      { key: 'logs', label: '调用日志', icon: 'fa-solid fa-table-list' }
    ]
  },
  {
    key: 'access',
    label: '网关接入',
    items: [
      { key: 'keys', label: 'API Keys', icon: 'fa-solid fa-key' },
      { key: 'routes', label: '路由管理', icon: 'fa-solid fa-diagram-project' },
      { key: 'audit', label: '审计日志', icon: 'fa-solid fa-shield-halved' }
    ]
  }
]

const NAV_ITEMS = NAV_GROUPS.flatMap(group =>
  group.items.map(item => ({ ...item, groupLabel: group.label }))
)

const tab = ref(tabFromHash())

const TOAST_META = {
  success: { icon: 'fa-circle-check', tone: 'success' },
  error: { icon: 'fa-circle-exclamation', tone: 'danger' },
  info: { icon: 'fa-circle-info', tone: 'info' }
}

const authed = ref(false)
const checking = ref(true)
const username = ref('')
const showChangePwd = ref(false)
const showUserMenu = ref(false)
const mobileNavOpen = ref(false)
const upstream = ref({ up: false, latencyMs: null })

const userMenuRef = ref(null)
const toastEl = ref(null)
let pollTimer = null
let stopTheme = null

function readSidebarCollapsed() {
  try {
    return localStorage.getItem(SIDEBAR_STORAGE_KEY) === '1'
  } catch (e) {
    return false
  }
}

const sidebarCollapsed = ref(readSidebarCollapsed())

const sidebarVars = {
  '--sidebar-expanded': `${SIDEBAR_WIDTH_PX}px`,
  '--sidebar-collapsed': `${SIDEBAR_COLLAPSED_WIDTH_PX}px`
}

watch(sidebarCollapsed, value => {
  try {
    localStorage.setItem(SIDEBAR_STORAGE_KEY, value ? '1' : '0')
  } catch (e) {
    /* 存储不可用时仅保留本次会话状态 */
  }
})

const currentItem = computed(
  () => NAV_ITEMS.find(item => item.key === tab.value) || NAV_ITEMS[0]
)
const currentGroupLabel = computed(() => currentItem.value.groupLabel)
const userInitial = computed(() => (username.value ? username.value.charAt(0).toUpperCase() : 'A'))

const toastMeta = computed(() => TOAST_META[ui.toastType] || TOAST_META.info)

const upstreamLatencyText = computed(() => {
  const latency = upstream.value.latencyMs
  return latency == null ? '延迟未知' : `${latency} ms`
})

const upstreamTitle = computed(() => {
  const status = upstream.value.up ? '上游正常' : '上游不可达'
  const latency = upstream.value.latencyMs
  return latency == null ? status : `${status} · ${latency} ms`
})

setUnauthorizedHandler(() => {
  authed.value = false
})

function tabFromHash() {
  const h = location.hash.replace(/^#\/?/, '')
  return NAV_ITEMS.some(item => item.key === h) ? h : 'dashboard'
}

watch(tab, value => {
  const target = '#/' + value
  if (location.hash !== target) location.hash = target
})

function onHashChange() {
  const t = tabFromHash()
  if (t !== tab.value) tab.value = t
}

function go(key) {
  tab.value = key
  mobileNavOpen.value = false
  showUserMenu.value = false
}

async function pollUpstream() {
  try {
    upstream.value = await api.upstreamStatus()
  } catch (e) {
    upstream.value = { up: false, latencyMs: null }
  }
}

async function checkAuth() {
  try {
    const me = await api.me()
    if (me.ok) {
      authed.value = true
      username.value = me.username
      pollUpstream()
    }
  } catch (e) {
    /* 未登录 */
  }
  checking.value = false
}

function onLogined(name) {
  username.value = name
  authed.value = true
  pollUpstream()
}

async function doLogout() {
  try {
    await api.logout()
  } catch (e) {
    /* ignore */
  }
  authed.value = false
  username.value = ''
  tab.value = 'dashboard'
  upstream.value = { up: false, latencyMs: null }
  showUserMenu.value = false
  mobileNavOpen.value = false
}

function onPasswordChanged() {
  showChangePwd.value = false
  doLogout()
}

function onDocumentPointerDown(event) {
  if (!showUserMenu.value) return
  const root = userMenuRef.value
  if (root && !root.contains(event.target)) showUserMenu.value = false
}

function onGlobalKeydown(event) {
  if (event.key !== 'Escape') return
  if (showUserMenu.value) showUserMenu.value = false
  if (mobileNavOpen.value) mobileNavOpen.value = false
}

function onWindowResize() {
  if (window.innerWidth >= DESKTOP_BREAKPOINT_PX && mobileNavOpen.value) {
    mobileNavOpen.value = false
  }
}

watch(
  [() => ui.showToast, () => ui.toastSeq],
  ([visible]) => {
    const el = toastEl.value
    if (!el || typeof el.showPopover !== 'function') return
    if (visible) {
      try {
        // 先关闭再开启，确保在模态 <dialog> 打开后也能提升至 Top Layer 栈顶
        if (el.matches(':popover-open')) el.hidePopover()
        el.showPopover()
      } catch {
        /* 忽略并发或卸载态异常 */
      }
    } else {
      try {
        if (el.matches(':popover-open')) el.hidePopover()
      } catch {
        /* 忽略已卸载状态 */
      }
    }
  },
  { flush: 'post' }
)

onMounted(() => {
  stopTheme = initTheme()
  checkAuth()
  window.addEventListener('hashchange', onHashChange)
  document.addEventListener('pointerdown', onDocumentPointerDown)
  window.addEventListener('keydown', onGlobalKeydown)
  window.addEventListener('resize', onWindowResize)
  pollTimer = setInterval(() => {
    if (authed.value) pollUpstream()
  }, UPSTREAM_POLL_MS)
})

onUnmounted(() => {
  clearInterval(pollTimer)
  window.removeEventListener('hashchange', onHashChange)
  document.removeEventListener('pointerdown', onDocumentPointerDown)
  window.removeEventListener('keydown', onGlobalKeydown)
  window.removeEventListener('resize', onWindowResize)
  if (stopTheme) stopTheme()
})
</script>

<template>
  <div class="min-h-screen text-ink">
    <!-- Toast -->
    <div
      v-if="ui.showToast"
      ref="toastEl"
      popover="manual"
      role="status"
      aria-live="polite"
      class="toast-host"
    >
      <div :key="ui.toastSeq" class="ui-card toast-card toast-enter flex items-center gap-2 px-3.5 py-2 text-[13px]">
        <i
          :class="`fa-solid ${toastMeta.icon}`"
          class="shrink-0"
          :style="{ color: `var(--${toastMeta.tone})` }"
          aria-hidden="true"
        ></i>
        <span class="text-ink">{{ ui.toastMsg }}</span>
      </div>
    </div>

    <!-- Login -->
    <LoginView v-if="!checking && !authed" @success="onLogined" />

    <!-- Main -->
    <div v-else-if="authed" class="flex min-h-screen">
      <!-- 移动端抽屉遮罩 -->
      <div
        v-if="mobileNavOpen"
        class="fixed inset-0 z-40 bg-black/40 lg:hidden"
        aria-hidden="true"
        @click="mobileNavOpen = false"
      ></div>

      <!-- 侧边栏 -->
      <aside
        class="app-sidebar fixed inset-y-0 left-0 z-50 flex flex-col border-r border-line bg-sidebar lg:sticky lg:top-0 lg:h-dvh"
        :class="[sidebarCollapsed ? 'is-collapsed' : '', mobileNavOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0']"
        :style="sidebarVars"
        aria-label="主导航"
      >
        <div class="brand-row flex h-[56px] shrink-0 items-center gap-2.5 border-b border-line-subtle px-4">
          <BrandLogo :size="30" />
          <div class="sb-label min-w-0">
            <div class="text-[14px] font-semibold leading-tight tracking-[-0.02em] text-ink">llama-hub</div>
            <div class="mt-0.5 text-[10.5px] font-medium leading-tight text-ink-muted">API Gateway Console</div>
          </div>
        </div>

        <nav class="flex-1 overflow-y-auto px-2.5 py-4">
          <div v-for="group in NAV_GROUPS" :key="group.key" class="mb-5 last:mb-0">
            <div class="sb-label px-2.5 pb-1.5 text-[11px] font-medium tracking-[0.02em] text-ink-muted">
              {{ group.label }}
            </div>
            <div class="space-y-0.5">
              <button
                v-for="item in group.items"
                :key="item.key"
                type="button"
                class="sb-item"
                :class="{ 'is-active': tab === item.key }"
                :title="item.label"
                :aria-current="tab === item.key ? 'page' : undefined"
                @click="go(item.key)"
              >
                <i :class="item.icon" class="sb-icon" aria-hidden="true"></i>
                <span class="sb-label truncate">{{ item.label }}</span>
              </button>
            </div>
          </div>
        </nav>

        <div class="shrink-0 border-t border-line-subtle p-2.5">
          <button
            type="button"
            class="upstream-card"
            :title="`${upstreamTitle}（点击查看路由）`"
            @click="go('routes')"
          >
            <span class="ui-dot" :class="upstream.up ? 'is-up' : 'is-down'" aria-hidden="true"></span>
            <span class="sb-label min-w-0 flex-1 text-left">
              <span class="flex items-center justify-between gap-2">
                <span class="text-[12px] font-semibold leading-tight" :class="upstream.up ? 'text-success' : 'text-danger'">
                  {{ upstream.up ? '上游正常' : '上游不可达' }}
                </span>
                <span class="rounded bg-subtle px-1.5 py-0.5 font-mono text-[10px] leading-none text-ink-muted tnum">
                  {{ upstream.latencyMs == null ? '—' : `${upstream.latencyMs}ms` }}
                </span>
              </span>
              <span class="mt-1 block truncate text-[10.5px] leading-tight text-ink-muted">默认上游 · 点击管理路由</span>
            </span>
          </button>
        </div>
      </aside>

      <!-- 右侧主区域 -->
      <div class="flex min-w-0 flex-1 flex-col">
        <header class="app-header sticky top-0 z-30 flex h-[56px] shrink-0 items-center gap-2.5 border-b border-line px-3.5 sm:px-5">
          <button
            type="button"
            class="topbar-btn inline-flex lg:hidden"
            aria-label="打开导航菜单"
            @click="mobileNavOpen = true"
          >
            <i class="fa-solid fa-bars" aria-hidden="true"></i>
          </button>
          <button
            type="button"
            class="topbar-btn hidden lg:inline-flex"
            :aria-label="sidebarCollapsed ? '展开侧边栏' : '收起侧边栏'"
            :title="sidebarCollapsed ? '展开侧边栏' : '收起侧边栏'"
            @click="sidebarCollapsed = !sidebarCollapsed"
          >
            <i :class="sidebarCollapsed ? 'fa-solid fa-angles-right' : 'fa-solid fa-angles-left'" aria-hidden="true"></i>
          </button>

          <div class="h-4 w-px bg-line-subtle hidden sm:block" aria-hidden="true"></div>

          <div class="flex min-w-0 items-center gap-1.5 text-[13px]">
            <span class="hidden truncate text-ink-muted sm:inline">{{ currentGroupLabel }}</span>
            <i class="fa-solid fa-chevron-right hidden text-[9px] text-ink-muted/70 sm:inline" aria-hidden="true"></i>
            <span class="truncate font-semibold text-ink">{{ currentItem.label }}</span>
          </div>

          <div class="ml-auto flex items-center gap-1.5">
            <!-- 移动端/窄屏顶部状态胶囊 -->
            <button
              type="button"
              class="upstream-pill inline-flex lg:hidden"
              :title="upstreamTitle"
              @click="go('routes')"
            >
              <span class="ui-dot" :class="upstream.up ? 'is-up' : 'is-down'" aria-hidden="true"></span>
              <span class="text-[11px] font-medium tnum" :class="upstream.up ? 'text-success' : 'text-danger'">
                {{ upstream.up ? upstreamLatencyText : '离线' }}
              </span>
            </button>

            <button
              type="button"
              class="topbar-btn inline-flex"
              :aria-label="isDark ? '切换到浅色主题' : '切换到深色主题'"
              :title="isDark ? '切换到浅色主题' : '切换到深色主题'"
              @click="toggleTheme"
            >
              <i :class="isDark ? 'fa-solid fa-sun' : 'fa-solid fa-moon'" aria-hidden="true"></i>
            </button>

            <div ref="userMenuRef" class="relative">
              <button
                type="button"
                class="topbar-btn topbar-user inline-flex"
                aria-haspopup="menu"
                :aria-expanded="showUserMenu ? 'true' : 'false'"
                @click="showUserMenu = !showUserMenu"
              >
                <span class="avatar" aria-hidden="true">{{ userInitial }}</span>
                <span class="hidden max-w-[120px] truncate text-[13px] font-medium text-ink-secondary sm:inline">{{ username }}</span>
                <i class="fa-solid fa-chevron-down hidden text-[9px] text-ink-muted sm:inline" aria-hidden="true"></i>
              </button>

              <div
                v-if="showUserMenu"
                class="ui-card user-menu absolute right-0 top-[calc(100%+8px)] z-50 w-44 p-1.5"
                role="menu"
              >
                <div class="px-2.5 py-1.5 text-[11px] text-ink-muted border-b border-line-subtle mb-1">
                  当前管理员：<span class="font-semibold text-ink">{{ username }}</span>
                </div>
                <button
                  type="button"
                  class="menu-item"
                  role="menuitem"
                  @click="showUserMenu = false; showChangePwd = true"
                >
                  <i class="fa-solid fa-lock w-3.5 text-center text-[11px]" aria-hidden="true"></i>
                  修改密码
                </button>
                <div class="my-1 h-px bg-line-subtle"></div>
                <button
                  type="button"
                  class="menu-item is-danger"
                  role="menuitem"
                  @click="doLogout()"
                >
                  <i class="fa-solid fa-right-from-bracket w-3.5 text-center text-[11px]" aria-hidden="true"></i>
                  退出登录
                </button>
              </div>
            </div>
          </div>
        </header>

        <main class="flex-1 min-w-0 px-4 sm:px-6 lg:px-8 py-6">
          <div :key="tab" class="page-enter max-w-[1440px] mx-auto">
            <DashboardView
              v-if="tab === 'dashboard'"
              :upstream="upstream"
              :refresh="tab === 'dashboard'"
            />
            <ApiKeysView v-else-if="tab === 'keys'" />
            <RoutesView v-else-if="tab === 'routes'" />
            <LogsView v-else-if="tab === 'logs'" />
            <UsageStatsView v-else-if="tab === 'usage'" />
            <AuditLogsView v-else-if="tab === 'audit'" />
          </div>
        </main>
      </div>
    </div>

    <!-- loading -->
    <div v-else class="flex min-h-screen items-center justify-center text-sm text-ink-muted">
      加载中…
    </div>

    <ChangePasswordModal v-if="showChangePwd" @close="showChangePwd = false" @changed="onPasswordChanged" />
  </div>
</template>

<style scoped>
.app-sidebar {
  width: var(--sidebar-expanded);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  transition: width 0.18s ease, transform 0.2s ease;
}

.sb-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  height: 36px;
  padding: 0 11px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 13px;
  font-weight: 500;
  text-align: left;
  cursor: pointer;
}

.sb-item:hover:not(.is-active) {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.sb-item.is-active {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}

.sb-item.is-active::before {
  content: "";
  position: absolute;
  left: 0;
  top: 7px;
  bottom: 7px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--accent);
}

.sb-icon {
  width: 16px;
  flex: 0 0 auto;
  text-align: center;
  font-size: 13px;
  opacity: 0.85;
}

.sb-item.is-active .sb-icon {
  color: var(--accent);
  opacity: 1;
}

.upstream-card {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 11px;
  border: 1px solid var(--border-default);
  border-radius: 11px;
  background: var(--surface-glass-strong);
  box-shadow: var(--surface-edge);
  text-align: left;
  cursor: pointer;
}

.upstream-card:hover {
  border-color: var(--border-strong);
  background: var(--bg-surface);
}

.upstream-pill {
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 10px;
  border: 1px solid var(--border-default);
  border-radius: 9999px;
  background: var(--surface-glass);
  cursor: pointer;
}

.topbar-btn {
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 34px;
  min-width: 34px;
  padding: 0 9px;
  border: 1px solid transparent;
  border-radius: 9px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 13px;
  cursor: pointer;
}

.topbar-user {
  padding: 0 10px 0 6px;
}

.app-header {
  background: var(--bg-header);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
}

.topbar-btn:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 9999px;
  background: linear-gradient(135deg, var(--accent), var(--accent-secondary));
  color: #ffffff;
  font-size: 11px;
  font-weight: 700;
  line-height: 1;
  box-shadow: 0 1px 4px rgb(15 23 42 / 0.16);
}

.menu-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 7px 9px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
}

.menu-item:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.menu-item.is-danger {
  color: var(--danger);
}

.menu-item.is-danger:hover {
  background: var(--danger-bg);
  color: var(--danger);
}

.toast-host {
  position: fixed;
  inset: 1rem auto auto 50%;
  transform: translateX(-50%);
  width: max-content;
  max-width: calc(100vw - 2rem);
  height: fit-content;
  margin: 0;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  overflow: visible;
  z-index: 90;
}

.toast-card {
  box-shadow: var(--shadow-pop), var(--surface-edge);
}

.user-menu {
  box-shadow: var(--shadow-pop), var(--surface-edge);
}

@media (min-width: 1024px) {
  .app-sidebar.is-collapsed {
    width: var(--sidebar-collapsed);
  }

  .app-sidebar.is-collapsed .sb-label {
    display: none;
  }

  .app-sidebar.is-collapsed .brand-row {
    justify-content: center;
    padding-inline: 0;
  }

  .app-sidebar.is-collapsed .sb-item {
    justify-content: center;
    padding: 0;
  }

  .app-sidebar.is-collapsed .upstream-card {
    justify-content: center;
    padding: 8px 0;
  }
}
</style>
