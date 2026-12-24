<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  badge: { type: [String, Number], default: '' }
})
</script>

<template>
  <div class="flex flex-wrap items-end justify-between gap-3 pb-1">
    <div class="min-w-0">
      <div class="flex flex-wrap items-center gap-2.5">
        <h1 class="text-[23px] font-semibold leading-tight tracking-[-0.02em] text-ink">{{ title }}</h1>
        <span
          v-if="badge !== '' && badge !== null && badge !== undefined"
          class="inline-flex h-5 items-center rounded-full border border-line bg-surface/80 px-2 text-[11px] font-semibold text-ink-secondary tnum shadow-[inset_0_1px_0_rgb(255_255_255/0.5)]"
        >{{ badge }}</span>
      </div>
      <p v-if="description" class="mt-1.5 text-[13px] leading-5 text-ink-muted">{{ description }}</p>
    </div>

    <div v-if="$slots.actions" class="flex flex-wrap items-center gap-2">
      <slot name="actions" />
    </div>
  </div>
</template>
