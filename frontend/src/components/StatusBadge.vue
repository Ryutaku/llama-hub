<script setup>
import { computed } from 'vue'

const props = defineProps({
  tone: { type: String, default: 'neutral' },
  dot: { type: Boolean, default: false },
  pulse: { type: Boolean, default: false },
  size: { type: String, default: 'sm' }
})

const TONES = ['success', 'warning', 'danger', 'info', 'neutral']
const SIZES = ['sm', 'md']

const toneClass = computed(() => `badge--${TONES.includes(props.tone) ? props.tone : 'neutral'}`)
const sizeClass = computed(() => (SIZES.includes(props.size) ? props.size : 'sm'))
</script>

<template>
  <span class="badge" :class="[toneClass, `badge--${sizeClass}`]">
    <span v-if="dot" class="badge-dot" :class="{ 'badge-dot--pulse': pulse }" aria-hidden="true"></span>
    <slot />
  </span>
</template>

<style scoped>
.badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid transparent;
  border-radius: 9999px;
  font-weight: 600;
  letter-spacing: 0.01em;
  line-height: 1;
  white-space: nowrap;
}

.badge--sm {
  padding: 4px 8.5px;
  font-size: 11px;
}

.badge--md {
  padding: 5px 11px;
  font-size: 12px;
}

.badge--success {
  color: var(--success);
  background: var(--success-bg);
  border-color: var(--success-border);
}

.badge--warning {
  color: var(--warning);
  background: var(--warning-bg);
  border-color: var(--warning-border);
}

.badge--danger {
  color: var(--danger);
  background: var(--danger-bg);
  border-color: var(--danger-border);
}

.badge--info {
  color: var(--info);
  background: var(--info-bg);
  border-color: var(--info-border);
}

.badge--neutral {
  color: var(--text-secondary);
  background: var(--bg-subtle);
  border-color: var(--border-default);
}

.badge-dot {
  width: 6px;
  height: 6px;
  flex: 0 0 auto;
  border-radius: 9999px;
  background: currentColor;
}

.badge-dot--pulse {
  animation: badge-dot-pulse 1.8s ease-in-out infinite;
}

@keyframes badge-dot-pulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.4;
  }
}
</style>
