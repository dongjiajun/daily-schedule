import { PRESET_COLORS } from '@daily-schedule/shared'

export const PRESET_COLOR_NAMES = [
  '蓝色',
  '翠绿',
  '琥珀',
  '红色',
  '紫色',
  '青色',
  '粉色',
  '靛蓝',
  '青柠',
] as const

/** 按索引或色值查找预设色板中文标签，未命中时回退原始色值。 */
export function getPresetColorLabel(color: string, index?: number): string {
  if (typeof index === 'number' && PRESET_COLORS[index] === color && PRESET_COLOR_NAMES[index]) {
    return PRESET_COLOR_NAMES[index]
  }
  const matchedIndex = PRESET_COLORS.indexOf(color)
  if (matchedIndex >= 0 && PRESET_COLOR_NAMES[matchedIndex]) {
    return PRESET_COLOR_NAMES[matchedIndex]
  }
  return color
}
