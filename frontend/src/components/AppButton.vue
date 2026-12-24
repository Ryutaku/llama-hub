<script setup>
import { computed } from 'vue'

const props = defineProps({
  variant: { type: String, default: 'primary' },
  size: { type: String, default: 'md' },
  loading: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  block: { type: Boolean, default: false },
  type: { type: String, default: 'button' }
})

const emit = defineEmits(['click'])

// 旧名兼容：primary-green -> success，primary-blue -> accent
const VARIANT_ALIASES = {
  'primary-green': 'success',
  'primary-blue': 'accent'
}

const VARIANTS = {
  primary: 'btn-sheen bg-primary text-primary-fg border border-transparent hover:bg-primary-hover',
  accent: 'btn-sheen bg-accent text-accent-contrast border border-transparent hover:bg-accent-hover',
  success: 'bg-success-soft text-success border border-success-line hover:border-success',
  secondary:
    'bg-glass text-ink border border-line shadow-sm hover:bg-hover hover:border-line-strong',
  ghost:
    'bg-transparent text-ink-secondary border border-transparent hover:bg-hover hover:text-ink',
  danger: 'bg-danger-soft text-danger border border-danger-line hover:border-danger',
  link: 'bg-transparent text-accent border border-transparent hover:text-accent-hover hover:underline'
}

const SIZES = {
  sm: 'h-7 px-2.5 text-xs gap-1.5',
  md: 'h-[34px] px-3 text-[13px] gap-1.5',
  lg: 'h-[38px] px-4 text-sm gap-2'
}

const resolvedVariant = computed(() => VARIANT_ALIASES[props.variant] || props.variant)

const cls = computed(() => [
  'inline-flex items-center justify-center rounded-[10px] font-medium whitespace-nowrap select-none',
  'transition-colors duration-150 active:opacity-90',
  'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent',
  'disabled:opacity-50 disabled:pointer-events-none disabled:cursor-not-allowed',
  SIZES[props.size] || SIZES.md,
  VARIANTS[resolvedVariant.value] || VARIANTS.primary,
  props.block ? 'w-full' : ''
])

function onClick(event) {
  if (props.disabled || props.loading) {
    event.preventDefault()
    return
  }
  emit('click', event)
}
</script>

<template>
  <button
    :type="type"
    :class="cls"
    :disabled="disabled || loading"
    :aria-busy="loading ? 'true' : undefined"
    @click="onClick"
  >
    <i v-if="loading" class="fa-solid fa-spinner fa-spin" aria-hidden="true"></i>
    <slot />
  </button>
</template>
