import { describe, expect, it } from 'vitest'
import { parseHighlightSegments } from '../highlight'

describe('parseHighlightSegments', () => {
  it('returns empty array for empty or nullish input', () => {
    expect(parseHighlightSegments('')).toEqual([])
    expect(parseHighlightSegments(null)).toEqual([])
    expect(parseHighlightSegments(undefined)).toEqual([])
  })

  it('splits plain text and multiple <strong> highlight tags case-insensitively', () => {
    const segments = parseHighlightSegments('春日<strong>露营</strong>好去处：<STRONG>咖啡</STRONG>指南')
    expect(segments).toEqual([
      { text: '春日', highlighted: false },
      { text: '露营', highlighted: true },
      { text: '好去处：', highlighted: false },
      { text: '咖啡', highlighted: true },
      { text: '指南', highlighted: false },
    ])
  })

  it('keeps raw HTML payloads as plain text segments to prevent XSS', () => {
    const xss = '<img src=x onerror=alert(1)><strong>安全</strong><script>evil()</script>'
    const segments = parseHighlightSegments(xss)
    expect(segments).toEqual([
      { text: '<img src=x onerror=alert(1)>', highlighted: false },
      { text: '安全', highlighted: true },
      { text: '<script>evil()</script>', highlighted: false },
    ])
  })
})
