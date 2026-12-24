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
    'bg-glass text-ink border border-line shadow-[0_1px_2px_rgb(15_23_42/0.04)] hover:bg-hover hover:border-line-strong',
  ghost:
    'bg-transparent text-ink-secondary border border-transparent hover:bg-hover hover:text-ink',
  danger: 'bg-danger-soft text-danger border border-danger-line hover:border-danger',
  link: 'bg-transparent text-accent border border-transparent hover:text-accent-hover hover:underline'
}

const SIZES = {
  sm: 'h-[29px] px-2.5 text-xs gap-1.5 rounded-[8px]',
  md: 'h-[35px] px-3.5 text-[13px] gap-1.5 rounded-[9px]',
  lg: 'h-[42px] px-4 text-sm gap-2 rounded-[10px]'
}

const resolvedVariant = computed(() => VARIANT_ALIASES[props.variant] || props.variant)

const cls = computed(() => [
  'inline-flex items-center justify-center font-medium whitespace-nowrap select-none cursor-pointer',
  'transition-all duration-150 active:scale-[0.985]',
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
