<template>
  <div
    class="rounded-full overflow-hidden shrink-0 flex items-center justify-center font-semibold select-none"
    :style="wrapperStyle"
  >
    <img
      v-if="src && !loadFailed"
      :src="src"
      :alt="name || '用户头像'"
      class="w-full h-full object-cover"
      @error="loadFailed = true"
    />
    <span v-else class="leading-none">{{ initial }}</span>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'

const props = withDefaults(
  defineProps<{
    src?: string | null
    name?: string | null
    size?: number
  }>(),
  {
    src: '',
    name: '',
    size: 36,
  },
)

const loadFailed = ref(false)

watch(
  () => props.src,
  () => {
    loadFailed.value = false
  },
)

const initial = computed(() => {
  const clean = (props.name || 'N').trim()
  return clean.charAt(0).toUpperCase() || 'N'
})

// 柔和莫兰迪暖色头像底色池，避免刺眼荧光色
const PALETTE = ['#2c2623', '#6b5b52', '#8c765c', '#5b6c5d', '#7c6354', '#4e5b66']

const fallbackBg = computed(() => {
  const seed = (props.name || 'NoteFlow')
    .split('')
    .reduce((acc, ch) => acc + ch.charCodeAt(0), 0)
  return PALETTE[seed % PALETTE.length]
})

const wrapperStyle = computed(() => ({
  width: `${props.size}px`,
  height: `${props.size}px`,
  fontSize: `${Math.max(11, Math.round(props.size * 0.38))}px`,
  backgroundColor: props.src && !loadFailed.value ? 'var(--nf-surface-subtle)' : fallbackBg.value,
  color: '#fdfcfa',
}))
</script>
