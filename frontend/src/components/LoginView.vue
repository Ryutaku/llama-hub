<script setup>
import { ref } from 'vue'
import { api } from '../api'
import { isDark, toggleTheme } from '../theme'
import AppButton from './AppButton.vue'
import BrandLogo from './BrandLogo.vue'

const emit = defineEmits(['success'])

const username = ref('admin')
const password = ref('')
const showPassword = ref(false)
const error = ref('')
const loading = ref(false)

async function submit() {
  if (loading.value) return
  error.value = ''
  loading.value = true
  try {
    const r = await api.login(username.value, password.value)
    if (r.ok) {
      emit('success', r.username)
    } else {
      error.value = r.error || '登录失败，请检查账号和密码后重试。'
    }
  } catch (e) {
    error.value = e instanceof TypeError ? '无法连接控制台，请检查网络后重试。' : e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="login bg-surface text-ink">
    <header class="flex items-center justify-between">
      <div class="brand flex items-center gap-3">
        <BrandLogo :size="36" />
        <span class="font-mono text-xl font-semibold tracking-tight">llama-hub</span>
      </div>
      <button
        type="button"
        class="theme-button"
        :aria-label="isDark ? '切换到浅色主题' : '切换到深色主题'"
        :title="isDark ? '切换到浅色主题' : '切换到深色主题'"
        @click="toggleTheme"
      >
        <i :class="isDark ? 'fa-regular fa-sun' : 'fa-regular fa-moon'" aria-hidden="true"></i>
      </button>
    </header>

    <aside class="landscape">
      <div class="intro">
        <h2 class="font-semibold tracking-tight">模型网关控制台</h2>
        <p class="mt-3 leading-relaxed text-blue-50">管理 API 密钥与配额，查看模型用量和调用日志。</p>
      </div>
    </aside>

    <section class="workspace">
      <div class="w-full max-w-[384px]">
        <h1 class="text-[30px] font-semibold tracking-tight">欢迎回来</h1>
        <p class="mt-2 text-[15px] text-ink-secondary">使用管理员账号登录 llama-hub 控制台</p>

        <form class="mt-9" @submit.prevent="submit">
          <label for="username">用户名</label>
          <div class="relative mb-5">
            <i class="fa-regular fa-user prefix" aria-hidden="true"></i>
            <input
              id="username"
              v-model="username"
              required
              autocomplete="username"
              placeholder="请输入用户名"
              class="ui-input login-input"
            />
          </div>

          <label for="password">密码</label>
          <div class="relative">
            <i class="fa-solid fa-lock prefix" aria-hidden="true"></i>
            <input
              id="password"
              v-model="password"
              required
              :type="showPassword ? 'text' : 'password'"
              autocomplete="current-password"
              placeholder="请输入密码"
              class="ui-input login-input"
            />
            <button
              type="button"
              class="pwd-toggle"
              :aria-label="showPassword ? '隐藏密码' : '显示密码'"
              :title="showPassword ? '隐藏密码' : '显示密码'"
              @click="showPassword = !showPassword"
            >
              <i :class="showPassword ? 'fa-regular fa-eye-slash' : 'fa-regular fa-eye'" aria-hidden="true"></i>
            </button>
          </div>

          <p v-if="error" class="mt-4 flex items-baseline gap-2 text-sm text-danger" role="alert">
            <i class="fa-solid fa-circle-exclamation" aria-hidden="true"></i>
            {{ error }}
          </p>

          <AppButton type="submit" variant="accent" block class="login-submit" :loading="loading">
            {{ loading ? '正在登录…' : '登录控制台' }}
          </AppButton>
        </form>
        <p class="mt-6 flex items-center justify-center gap-2 text-[13px] text-ink-muted">
          <i class="fa-solid fa-shield-halved" aria-hidden="true"></i>
          登录和敏感操作将写入审计日志
        </p>
      </div>
    </section>
  </main>
</template>

<style scoped>
.login {
  display: grid;
  grid-template-columns: 1fr 1fr;
  min-height: 100vh;
  min-height: 100dvh;
  padding: 16px;
}

header {
  position: absolute;
  inset: 44px 44px auto calc(16px + 4vw);
  z-index: 1;
}

.brand { color: white; }

.landscape {
  border-radius: 22px;
  color: white;
  background:
    url('../assets/andes.svg') 62% bottom / max(100%, min(78vh, 71vw)) 66% no-repeat,
    linear-gradient(#102451, #2557b7 37%, #76baff 58%, #ffdfc1 73%);
}

.intro {
  padding: clamp(100px, 19vh, 24vw) 4vw 0;
  font-size: clamp(15px, 1.2vw, 18px);
}

.intro h2 {
  font-size: clamp(32px, min(3.2vw, 6vh), 58px);
  line-height: 1.3;
}

.workspace {
  display: grid;
  place-items: center;
  padding: 84px 32px;
}

.theme-button, .pwd-toggle {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  color: var(--text-secondary);
  cursor: pointer;
}

.theme-button { border: 1px solid var(--border-default); }

.pwd-toggle {
  position: absolute;
  inset: 5px 5px auto auto;
  font-size: 15px;
}

.theme-button:hover, .pwd-toggle:hover { background: var(--bg-hover); }

label {
  display: block;
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 500;
}

.prefix {
  position: absolute;
  top: 50%;
  left: 16px;
  transform: translateY(-50%);
  color: var(--text-muted);
  font-size: 14px;
  pointer-events: none;
}

.login-input, .login-submit {
  height: 48px;
  font-size: 15px;
  border-radius: 10px;
}

.login-input { padding: 0 44px; }
.login-input:not(:focus) { border-color: var(--border-strong); }
.login-submit { margin-top: 28px; }

@media (max-width: 900px) {
  .login {
    grid-template-columns: 1fr;
    grid-template-rows: auto 1fr;
    padding: 24px;
  }
  header { position: static; }
  .brand { color: inherit; }
  .landscape { display: none; }
  .workspace { padding: 48px 0 80px; }
  .login-input { font-size: 16px; }
}
</style>
