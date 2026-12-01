<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  badge: { type: [String, Number], default: '' }
})
</script>

<template>
  <div class="flex flex-wrap items-start justify-between gap-3">
    <div class="min-w-0">
      <div class="flex flex-wrap items-center gap-2">
        <h1 class="text-lg font-semibold tracking-tight text-ink">{{ title }}</h1>
        <span
          v-if="badge !== '' && badge !== null && badge !== undefined"
          class="inline-flex items-center rounded-full border border-line bg-subtle px-2 py-0.5 text-[11px] font-medium text-ink-secondary tnum"
        >{{ badge }}</span>
      </div>
      <p v-if="description" class="mt-1 text-[13px] leading-5 text-ink-muted">{{ description }}</p>
    </div>

    <div v-if="$slots.actions" class="flex flex-wrap items-center gap-2">
      <slot name="actions" />
    </div>
  </div>
</template>
