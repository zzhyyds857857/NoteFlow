<template>
  <span>
    <template v-for="(seg, idx) in segments" :key="idx">
      <mark v-if="seg.highlighted" class="nf-highlight-mark">{{ seg.text }}</mark>
      <template v-else>{{ seg.text }}</template>
    </template>
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { parseHighlightSegments } from '@/utils/highlight'

const props = defineProps<{
  text?: string | null
  highlighted?: string | null
}>()

const segments = computed(() => parseHighlightSegments(props.highlighted || props.text || ''))
</script>
