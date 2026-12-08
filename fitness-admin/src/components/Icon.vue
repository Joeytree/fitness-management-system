<template>
  <svg :width="size" :height="size" viewBox="0 0 24 24" fill="none" stroke="currentColor"
       :stroke-width="stroke" stroke-linecap="round" stroke-linejoin="round" class="ico">
    <path :d="path" />
  </svg>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  name: { type: String, default: 'grid' },
  size: { type: [Number, String], default: 17 },
  stroke: { type: [Number, String], default: 1.7 }
})

// 统一 24 网格、1.7 描边，来源：admin-console-preview.html
const ICONS = {
  grid: 'M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z',
  chart: 'M3 21h18M6 17v-6M11 17V6M16 17v-9M21 17v-4',
  users: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0zM22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75',
  play: 'M4 4h16v16H4zM10 9l5 3-5 3z',
  dumbbell: 'M3 10h2v4H3zM6 7h2v10H6zM16 7h2v10h-2zM19 10h2v4h-2zM8 12h8',
  shieldCheck: 'M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6zM8.5 12l2.5 2.5L16 10',
  apple: 'M12 8c-3-2-6 0-6 4 0 4 3 8 6 8s6-4 6-8c0-4-3-6-6-4zM12 8V5M12 5c1-2 3-2 4-1',
  bowl: 'M4 11h16a8 8 0 0 1-16 0zM12 7V4M9 20h6',
  doc: 'M6 3h8l4 4v14H6zM14 3v4h4M9 12h6M9 16h6',
  book: 'M4 5a2 2 0 0 1 2-2h12v18H6a2 2 0 0 1-2-2zM8 3v18',
  folder: 'M3 6h6l2 2h10v10H3z',
  clock: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2',
  search: 'M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4',
  chat: 'M4 5h16v11H9l-5 4z',
  help: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM9.5 9a2.5 2.5 0 1 1 3.5 2.3c-.7.3-1 1-1 1.7M12 17h.01',
  headset: 'M4 14v-2a8 8 0 0 1 16 0v2M4 14a2 2 0 0 1 2 2v2a2 2 0 0 1-2-2zM20 14a2 2 0 0 0-2 2v2a2 2 0 0 0 2-2z',
  flask: 'M9 3h6M10 3v6L5 19a1 1 0 0 0 .9 1.5h12.2A1 1 0 0 0 19 19l-5-10V3',
  bars: 'M4 20V12M9 20V6M14 20v-5M19 20V9',
  shield: 'M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z',
  chip: 'M7 7h10v10H7zM4 10h3M4 14h3M17 10h3M17 14h3M10 4v3M14 4v3M10 17v3M14 17v3',
  medal: 'M8 3h8v5a4 4 0 0 1-8 0zM12 12a5 5 0 1 0 0 9 5 5 0 0 0 0-9z',
  card: 'M3 5h18v14H3zM8 5v14M12 10h6M12 14h4',
  compass: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM15 9l-2 5-5 2 2-5z',
  trend: 'M3 17l6-6 4 4 8-8M21 7v6h-6',
  calendar: 'M4 6h16v15H4zM4 11h16M8 3v5M16 3v5',
  list: 'M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01',
  monitor: 'M3 5h18v12H3zM8 21h8M12 17v4',
  plus: 'M12 5v14M5 12h14',
  refresh: 'M21 12a9 9 0 1 1-3-6.7M21 3v6h-6',
  arrowRight: 'M5 12h14M13 6l6 6-6 6',
  close: 'M6 6l12 12M18 6L6 18',
  check: 'M4 12l5 5L20 6',
  alert: 'M12 8v5M12 17h.01M10.3 3.9L2.6 17a1.6 1.6 0 0 0 1.4 2.4h16a1.6 1.6 0 0 0 1.4-2.4L13.7 3.9a1.6 1.6 0 0 0-2.8 0z',
  upload: 'M3 5h18v14H3zM3 15l5-5 4 4 3-3 6 6M8.5 10a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3z',
  edit: 'M4 20h4L20 8l-4-4z',
  inbox: 'M3 12h5l2 3h4l2-3h5M3 12l3-7h12l3 7v7H3z',
  userCheck: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0zM17 11l2 2 4-4',
  layers: 'M12 3l9 5-9 5-9-5zM3 13l9 5 9-5M3 17l9 5 9-5',
  bell: 'M18 9a6 6 0 1 0-12 0c0 6-2 7-2 7h16s-2-1-2-7M10.5 21a2 2 0 0 0 3 0',
  gear: 'M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM12 2v3M12 19v3M4.2 4.2l2.1 2.1M17.7 17.7l2.1 2.1M2 12h3M19 12h3M4.2 19.8l2.1-2.1M17.7 6.3l2.1-2.1',
  chevronDown: 'M6 9l6 6 6-6',
  logout: 'M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9'
}

const path = computed(() => ICONS[props.name] || ICONS.grid)
</script>

<style scoped>
.ico { flex: none; display: block; }
</style>
