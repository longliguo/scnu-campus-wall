<script setup lang="ts">
import type { View } from '../navigation'

type IconName = View | 'send' | 'logout' | 'fold' | 'fullscreen' | 'exitFullscreen' | 'chevron' | 'close' | 'plus'
  | 'refresh' | 'phone' | 'eye' | 'eyeOff' | 'lock' | 'edit' | 'settings' | 'queue' | 'detail' | 'clock' | 'left' | 'right' | 'user' | 'calendar' | 'check'
defineProps<{ name: IconName }>()
</script>

<template>
  <svg class="wall-icon" aria-hidden="true" :viewBox="name === 'send' ? '0 0 28 26' : '0 0 24 24'"
    fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">
    <g v-if="name === 'audits'">
      <path fill="var(--icon-paper, #fff)" d="M12 2.4c2.25 1.7 5.13 2.7 8.1 3.18v5.6c0 5.44-3.82 8.32-8.1 10.4-4.28-2.08-8.1-4.96-8.1-10.4v-5.6C6.87 5.1 9.75 4.1 12 2.4Z" />
      <path fill="var(--icon-fill, #c7dfed)" stroke="none" d="M12 4v16.1c2.85-1.61 6.8-3.85 6.8-8.82V6.75A24 24 0 0 1 12 4Z" />
      <path d="m8 11.55 2.67 2.67 5.4-5.51" stroke-width="2.1" />
    </g>
    <g v-else-if="name === 'reports'">
      <path fill="var(--icon-fill, #c7dfed)" d="M4.75 4.4C9.7 0 15 8.2 20.5 4.05l-.02 10c-5.2 4-10.85-3.9-15.73.18Z" />
      <path fill="var(--icon-paper, #fff)" d="M4.75 4.4v9.83c2.05-1.7 4.2-1.4 6.5-.8V3.58c-2.58-.87-4.2-1.02-6.5.82Z" stroke="none" />
      <path d="M4.75 3v18.2" stroke-width="2.1" />
      <path d="M8.5 7.35v2.4" stroke-width="1.9" />
    </g>
    <g v-else-if="name === 'posts'">
      <path fill="var(--icon-paper, #fff)" d="M5 4.9a2.6 2.6 0 0 1 2.6-2.5h6.5l5.5 5.5v10.9a2.6 2.6 0 0 1-2.6 2.6H7.6A2.6 2.6 0 0 1 5 18.8Z" />
      <path fill="var(--icon-fill, #c7dfed)" d="M13.25 2.9v3.7a1.9 1.9 0 0 0 1.9 1.9h3.95" />
      <path d="M8.65 12.2H16m-7.35 4.05h4.7" />
    </g>
    <g v-else-if="name === 'comments'">
      <path fill="var(--icon-fill, #c7dfed)" d="M20.8 10.25a5.24 5.24 0 0 1 1 3.55 5.73 5.73 0 0 1-1.65 4.15l.9 3.32-4.03-1.74c-2.95.8-5.23.28-6.97-1.44" />
      <path fill="var(--icon-paper, #fff)" d="M18.68 10.04c0 3.95-3.67 7.04-8.22 7.04-.89 0-1.7-.12-2.5-.34l-4.77 2.12 1.15-4.05a6.3 6.3 0 0 1-2.1-4.77C2.24 6.18 5.9 3 10.46 3s8.22 3.18 8.22 7.04Z" />
      <path d="M6.96 10h.05m3.4 0h.05m3.4 0h.05" stroke-width="2.15" />
    </g>
    <g v-else-if="name === 'users'">
      <circle cx="9.19" cy="7.44" r="4.1" fill="var(--icon-paper, #fff)" />
      <path d="M2.2 20.1c.13-3.78 3.04-6.5 7-6.5s6.79 2.72 6.96 6.5" fill="var(--icon-fill, #c7dfed)" />
      <path d="M16.15 3.8a3.85 3.85 0 0 1 0 7.4m1.62 2.95c2.25.85 3.78 2.7 4 5.59" />
    </g>
    <g v-else-if="name === 'categories'">
      <rect x="3" y="3.45" width="7.05" height="7.05" rx="1.92" fill="var(--icon-paper, #fff)" />
      <rect x="13.95" y="13.65" width="7.05" height="7.05" rx="1.92" fill="var(--icon-paper, #fff)" />
      <rect x="3" y="13.65" width="7.05" height="7.05" rx="1.92" fill="var(--icon-fill, #c7dfed)" />
      <rect transform="rotate(45 17.37 6.72)" x="14.02" y="3.37" width="6.7" height="6.7" rx="1.76" fill="var(--icon-fill, #c7dfed)" />
    </g>
    <g v-else-if="name === 'feedback'">
      <rect x="2.25" y="4.58" width="19.5" height="15.1" rx="3" fill="var(--icon-fill, #c7dfed)" />
      <path d="M3.1 6.12 10.23 12a2.85 2.85 0 0 0 3.54 0l7.13-5.88" fill="var(--icon-paper, #fff)" />
      <path d="m3.6 18.42 4.3-4.02M20.4 18.42l-4.27-4" stroke-width="1.45" />
    </g>
    <g v-else-if="name === 'assistant'">
      <path d="m4.4 8.8.9-5.44 5.18 3.1h3.03l5.14-3.1.95 5.4" fill="var(--icon-fill, #c7dfed)" />
      <rect x="3" y="6.49" width="18" height="13.48" rx="5.71" fill="var(--icon-paper, #fff)" />
      <path d="M8.7 11.52v.97m6.6-.97v.97" stroke-width="2" />
      <path d="M10.02 15.45q2 1.84 3.98 0M1.4 12v2.6M22.6 12v2.6" stroke-width="1.6" />
    </g>
    <g v-else-if="name === 'send'">
      <path d="M2 10.5 26.2 2 20 24l-6.65-6.15-5 2.1.75-6.22Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" fill="#fff" />
      <path d="m8.9 19.04.25-5.42 16-10.52-11.62 14.75Z" fill="#66b8f8" stroke="currentColor" stroke-linejoin="round" stroke-width="1.25" />
    </g>
    <g v-else-if="name === 'logout'">
      <path d="M11 3.5H5.8a2.2 2.2 0 0 0-2.2 2.2v12.6a2.2 2.2 0 0 0 2.2 2.2H11M8.8 12h12m-4.5-4.4 4.5 4.4-4.5 4.4" />
    </g>
    <g v-else-if="name === 'fold'">
      <path d="M3.5 4.6h17M3.5 19.4h17M3.5 9.4h8m-8 5.2h8M20 8.7 16.5 12l3.5 3.3" />
    </g>
    <g v-else-if="name === 'fullscreen'">
      <path d="M4 9V4h5m6 0h5v5M4 15v5h5m6 0h5v-5" />
    </g>
    <g v-else-if="name === 'chevron'">
      <path d="m6 9 6 6 6-6" />
    </g>
    <g v-else-if="name === 'close'">
      <path d="M6 6l12 12M18 6 6 18" />
    </g>
    <g v-else-if="name === 'plus'">
      <path d="M12 4.5v15M4.5 12h15" />
    </g>
    <g v-else-if="name === 'refresh'">
      <path d="M20.2 11a8.2 8.2 0 1 0-2.5 7M20.5 5.2v6.1h-6.1" />
    </g>
    <g v-else-if="name === 'phone'">
      <rect x="5.3" y="2.3" width="13.4" height="19.4" rx="2.5" />
      <path d="M10 5h4M11 18.7h2" />
    </g>
    <g v-else-if="name === 'eye'">
      <path d="M2 12s3.3-6.6 10-6.6S22 12 22 12s-3.4 6.6-10 6.6S2 12 2 12Z" />
      <circle cx="12" cy="12" r="3.1" />
    </g>
    <g v-else-if="name === 'eyeOff'">
      <path d="m3 3 18 18M9 5.8a11 11 0 0 1 3-.4c6.7 0 10 6.6 10 6.6a16 16 0 0 1-3.1 4M6.1 7.1A16 16 0 0 0 2 12s3.4 6.6 10 6.6c1.8 0 3.5-.5 4.9-1.3M9.8 9.8a3.1 3.1 0 0 0 4.4 4.4" />
    </g>
    <g v-else-if="name === 'lock'">
      <rect x="4.5" y="10" width="15" height="11" rx="2.5" />
      <path d="M7.5 10V7a4.5 4.5 0 0 1 9 0v3M12 14.5v2.3" />
    </g>
    <g v-else-if="name === 'edit'">
      <path d="m4 15.8-1 5.3 5.4-1.2L20 8.1a2.9 2.9 0 0 0-4.1-4.2Z M14.1 5.8l4.2 4.2M12 21h9" />
    </g>
    <g v-else-if="name === 'settings'">
      <path d="M9.6 3.5 10 2.3h4l.5 1.8a2.7 2.7 0 0 0 3.2 1.8l1.7-.5 2 3.4-1.2 1.4a3 3 0 0 0 0 3.6l1.2 1.4-2 3.4-1.8-.5a2.6 2.6 0 0 0-3.1 1.8l-.5 1.8h-4l-.5-1.8a2.6 2.6 0 0 0-3.1-1.8l-1.8.5-2-3.4 1.2-1.4a3 3 0 0 0 0-3.6L2.6 8.8l2-3.4 1.8.5a2.6 2.6 0 0 0 3.2-2.4Z" />
      <circle cx="12" cy="12" r="3.1" />
    </g>
    <g v-else-if="name === 'queue'">
      <path d="M4 6.5 11 3a2.4 2.4 0 0 1 2 0l7 3.5a.9.9 0 0 1 0 1.6l-7 3.6a2.4 2.4 0 0 1-2 0L4 8.1a.9.9 0 0 1 0-1.6ZM3 12l8 4a2.4 2.4 0 0 0 2 0l8-4M3 16.9l8 4a2.4 2.4 0 0 0 2 0l8-4" />
    </g>
    <g v-else-if="name === 'detail'">
      <path d="M5 4a2.2 2.2 0 0 1 2-1h10a2.2 2.2 0 0 1 2 2v8.5l-7 7H7a2.2 2.2 0 0 1-2-2V4.4M8.4 8.5h7M8.4 12.3h4.2M12 20.5v-5a2 2 0 0 1 2-2h5" />
    </g>
    <g v-else-if="name === 'clock'">
      <circle cx="12" cy="12" r="9.2" />
      <path d="M12 6.8v5.6l3.7 2.2" />
    </g>
    <g v-else-if="name === 'left'">
      <path d="m15 5.8-6.2 6.2 6.2 6.2" />
    </g>
    <g v-else-if="name === 'right'">
      <path d="m9 5.8 6.2 6.2L9 18.2" />
    </g>
    <g v-else-if="name === 'user'">
      <circle cx="12" cy="7.6" r="4.1" />
      <path d="M4.7 20c.2-4.1 2.7-6.3 7.3-6.3s7 2.2 7.3 6.3" />
    </g>
    <g v-else-if="name === 'calendar'">
      <rect x="3" y="4.8" width="18" height="16" rx="3" />
      <path d="M3 9.7h18M8 2.5v4m8-4v4M7 13.6h1m3.5 0h1m3.5 0h1m-10 3.5h1m3.5 0h1" />
    </g>
    <g v-else-if="name === 'check'">
      <path d="m5 12 4.8 4.8L19.4 7" />
    </g>
    <g v-else-if="name === 'exitFullscreen'">
      <path d="M9 3v6H3m18 0h-6V3M3 15h6v6m6 0v-6h6"/>
    </g>
  </svg>
</template>

<style scoped>
.wall-icon { flex: none; width: 1.25em; height: 1.25em; vertical-align: middle; }
</style>
