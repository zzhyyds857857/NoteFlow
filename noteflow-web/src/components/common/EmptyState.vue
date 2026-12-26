<template>
  <div class="py-20 px-4 flex flex-col items-center justify-center text-center">
    <div
      class="w-14 h-14 rounded-2xl flex items-center justify-center mb-4"
      style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-muted);"
    >
      <slot name="icon">
        <Sparkles class="w-6 h-6" />
      </slot>
    </div>
    <p class="text-sm font-medium" style="color: var(--nf-ink-secondary);">{{ title }}</p>
    <p v-if="description" class="text-xs mt-1.5 max-w-sm leading-relaxed" style="color: var(--nf-ink-muted);">
      {{ description }}
    </p>
    <div v-if="$slots.action" class="mt-5">
      <slot name="action" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { Sparkles } from 'lucide-vue-next'

defineProps<{
  title: string
  description?: string
}>()
</script>
