import { defineStore } from 'pinia'
import { ref } from 'vue'

export type ToastTone = 'default' | 'success' | 'warning' | 'error'

export interface ToastItem {
  id: number
  message: string
  tone: ToastTone
}

export const useToastStore = defineStore('toast', () => {
  const items = ref<ToastItem[]>([])
  let seed = 1

  function show(message: string, tone: ToastTone = 'default', durationMs = 2800) {
    if (!message) return
    const id = seed++
    items.value.push({ id, message, tone })
    // 最多保留 3 条，保持界面克制整洁
    if (items.value.length > 3) {
      items.value.shift()
    }
    window.setTimeout(() => {
      dismiss(id)
    }, durationMs)
  }

  function dismiss(id: number) {
    items.value = items.value.filter((item) => item.id !== id)
  }

  return {
    items,
    show,
    dismiss,
  }
})
