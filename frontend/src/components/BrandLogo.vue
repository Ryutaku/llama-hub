<script>
let logoIdSeq = 0
</script>

<script setup>
defineProps({
  size: {
    type: [Number, String],
    default: 28
  }
})

const uid = `lh-logo-${++logoIdSeq}`
const bgId = `${uid}-bg`
const glowId = `${uid}-glow`
const markId = `${uid}-mark`
const busId = `${uid}-bus`
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 32 32"
    class="shrink-0 block"
    aria-hidden="true"
  >
    <defs>
      <linearGradient :id="bgId" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="#182032" />
        <stop offset="100%" stop-color="#0c1018" />
      </linearGradient>
      <radialGradient :id="glowId" cx="25%" cy="15%" r="75%">
        <stop offset="0%" stop-color="#3b82f6" stop-opacity="0.3" />
        <stop offset="100%" stop-color="#3b82f6" stop-opacity="0" />
      </radialGradient>
      <linearGradient :id="markId" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="#ffffff" />
        <stop offset="100%" stop-color="#e2e8f0" />
      </linearGradient>
      <linearGradient :id="busId" x1="0" y1="0" x2="1" y2="0">
        <stop offset="0%" stop-color="#38bdf8" />
        <stop offset="100%" stop-color="#2563eb" />
      </linearGradient>
    </defs>
    <rect width="32" height="32" rx="8" :fill="`url(#${bgId})`" />
    <rect width="32" height="32" rx="8" :fill="`url(#${glowId})`" />
    <rect
      x="0.6"
      y="0.6"
      width="30.8"
      height="30.8"
      rx="7.4"
      fill="none"
      stroke="#ffffff"
      stroke-opacity="0.14"
      stroke-width="1"
    />
    <path
      d="M8.5 21.0 V7.2 A1.5 1.5 0 0 1 11.5 7.2 V10.6 A1.25 1.25 0 0 0 14.0 10.6 V7.2 A1.5 1.5 0 0 1 17.0 7.2 V10.6 A1.4 1.4 0 0 0 18.4 12.0 H22.3 A2.0 2.0 0 0 1 24.3 14.0 V15.0 A2.0 2.0 0 0 1 22.3 17.0 H17.2 A1.4 1.4 0 0 0 15.8 18.4 V21.0 A1.2 1.2 0 0 1 14.6 22.2 H9.7 A1.2 1.2 0 0 1 8.5 21.0 Z"
      :fill="`url(#${markId})`"
    />
    <rect x="7.5" y="23.8" width="12.2" height="2.8" rx="1.4" :fill="`url(#${busId})`" />
    <circle cx="23.0" cy="25.2" r="1.5" fill="#60a5fa" />
  </svg>
</template>
