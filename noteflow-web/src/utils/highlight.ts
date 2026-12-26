export interface HighlightSegment {
  text: string
  highlighted: boolean
}

/**
 * 安全解析 Elasticsearch 返回的 <strong>...</strong> 高亮片段
 * 不使用 v-html，杜绝搜索结果中的 XSS 风险
 */
export function parseHighlightSegments(raw?: string | null): HighlightSegment[] {
  if (!raw) return []
  const segments: HighlightSegment[] = []
  const regex = /<strong>([\s\S]*?)<\/strong>/gi
  let lastIndex = 0
  let match: RegExpExecArray | null = null

  while ((match = regex.exec(raw)) !== null) {
    if (match.index > lastIndex) {
      segments.push({
        text: raw.slice(lastIndex, match.index),
        highlighted: false,
      })
    }
    if (match[1]) {
      segments.push({
        text: match[1],
        highlighted: true,
      })
    }
    lastIndex = regex.lastIndex
  }

  if (lastIndex < raw.length) {
    segments.push({
      text: raw.slice(lastIndex),
      highlighted: false,
    })
  }

  return segments.length > 0 ? segments : [{ text: raw, highlighted: false }]
}
