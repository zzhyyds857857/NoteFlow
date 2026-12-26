import type { EntityId } from '@/types/common'

/**
 * 将后端返回的任意 ID（19 位雪花字符串或小整数测试 ID）归一化为字符串
 */
export function toEntityId(value: string | number | null | undefined): EntityId {
  if (value === null || value === undefined) return ''
  return String(value)
}

/**
 * 格式化时间展示（兼容 ISO 时间串与后端已格式化的相对时间）
 */
export function formatDisplayTime(raw?: string | null): string {
  if (!raw) return ''
  // 若后端已返回如 "2小时前"、"昨天" 等相对文案，直接原样返回
  if (!/^\d{4}-\d{2}-\d{2}/.test(raw)) return raw
  return raw.replace('T', ' ').slice(0, 16)
}

/**
 * 调整格式化后的计数文案（兼容 "12" / "1.2万" / 数字），用于点赞/收藏乐观更新
 * - 若原值是纯整数字符串，精确加减 delta
 * - 若原值带“万/k”等单位，乐观阶段保持可读文案不乱跳
 */
export function adjustCountText(raw: string | number | undefined, delta: number): string {
  if (raw === undefined || raw === null || raw === '') {
    return String(Math.max(0, delta))
  }
  const str = String(raw).trim()
  if (/^\d+$/.test(str)) {
    return String(Math.max(0, Number(str) + delta))
  }
  return str
}

/**
 * 校验表单字段：对齐后端 noteflow-common/ParamUtils.java 规则
 */
export function validateNickname(nickname: string): string | null {
  const trimmed = nickname.trim()
  if (trimmed.length < 2 || trimmed.length > 24) {
    return '昵称长度需在 2–24 个字符之间'
  }
  if (/[!@#$%^&*(),.?":{}|<>]/.test(trimmed)) {
    return '昵称不能包含特殊符号'
  }
  return null
}

export function validateNoteflowId(id: string): string | null {
  const trimmed = id.trim()
  if (trimmed.length < 6 || trimmed.length > 15) {
    return 'NoteFlow 号长度需在 6–15 位之间'
  }
  if (!/^[a-zA-Z0-9_]+$/.test(trimmed)) {
    return 'NoteFlow 号仅支持字母、数字与下划线'
  }
  return null
}

export function validatePhone(phone: string): boolean {
  return /^1[3-9]\d{9}$/.test(phone.trim())
}
