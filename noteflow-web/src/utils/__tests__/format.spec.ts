import { describe, expect, it } from 'vitest'
import {
  adjustCountText,
  formatDisplayTime,
  toEntityId,
  validateNickname,
  validateNoteflowId,
  validatePhone,
} from '../format'

describe('format utils', () => {
  it('normalizes snowflake string and numeric entity ids', () => {
    expect(toEntityId('1892345678901234567')).toBe('1892345678901234567')
    expect(toEntityId(104)).toBe('104')
    expect(toEntityId(null)).toBe('')
    expect(toEntityId(undefined)).toBe('')
  })

  it('formats ISO datetime while preserving relative backend labels', () => {
    expect(formatDisplayTime('2026-12-28T15:30:45')).toBe('2026-12-28 15:30')
    expect(formatDisplayTime('2小时前')).toBe('2小时前')
    expect(formatDisplayTime('')).toBe('')
  })

  it('adjusts numeric counts accurately and preserves formatted units', () => {
    expect(adjustCountText('12', 1)).toBe('13')
    expect(adjustCountText('0', -1)).toBe('0')
    expect(adjustCountText('1.2万', 1)).toBe('1.2万')
    expect(adjustCountText(undefined, 1)).toBe('1')
  })

  it('validates nickname, noteflowId, and phone matching backend rules', () => {
    expect(validateNickname('小红书创作者')).toBeNull()
    expect(validateNickname('a')).not.toBeNull()
    expect(validateNickname('bad@name')).not.toBeNull()

    expect(validateNoteflowId('note_2026')).toBeNull()
    expect(validateNoteflowId('abc')).not.toBeNull()
    expect(validateNoteflowId('bad-id!')).not.toBeNull()

    expect(validatePhone('13800138000')).toBe(true)
    expect(validatePhone('12345678901')).toBe(false)
  })
})
