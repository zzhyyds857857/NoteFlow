<template>
  <Teleport to="body">
    <div
      class="fixed bottom-7 left-1/2 -translate-x-1/2 z-[120] flex flex-col items-center gap-2 pointer-events-none px-4 w-full max-w-md"
    >
      <TransitionGroup
        enter-active-class="transition duration-200 ease-out"
        enter-from-class="opacity-0 translate-y-2 scale-95"
        enter-to-class="opacity-100 translate-y-0 scale-100"
        leave-active-class="transition duration-150 ease-in"
        leave-from-class="opacity-100 translate-y-0"
        leave-to-class="opacity-0 -translate-y-1"
      >
        <div
          v-for="item in toastStore.items"
          :key="item.id"
          class="pointer-events-auto flex items-center gap-2 px-4 py-2.5 rounded-full text-xs font-medium shadow-lg backdrop-blur-md"
          :style="toneStyle(item.tone)"
        >
          <span class="w-1.5 h-1.5 rounded-full shrink-0" :style="dotStyle(item.tone)" />
          <span class="leading-snug">{{ item.message }}</span>
        </div>
      </TransitionGroup>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
import { useToastStore, type ToastTone } from '@/stores/toast'

const toastStore = useToastStore()

function toneStyle(tone: ToastTone) {
  if (tone === 'warning') {
    return {
      backgroundColor: 'rgba(44, 38, 35, 0.94)',
      color: '#fdfcfa',
    }
  }
  if (tone === 'error') {
    return {
      backgroundColor: 'rgba(153, 46, 42, 0.94)',
      color: '#ffffff',
    }
  }
  return {
    backgroundColor: 'rgba(35, 31, 29, 0.92)',
    color: '#fdfcfa',
  }
}

function dotStyle(tone: ToastTone) {
  if (tone === 'success') return { backgroundColor: '#69b578' }
  if (tone === 'warning') return { backgroundColor: '#c68e28' }
  if (tone === 'error') return { backgroundColor: '#f5a69b' }
  return { backgroundColor: '#d96b43' }
}
</script>
