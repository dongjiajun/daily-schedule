import { describe, it, expect, vi } from 'vitest'
import { render, screen, fireEvent, within } from '@testing-library/react'
import { PRESET_COLORS } from '@daily-schedule/shared'
import { EventForm } from '../EventForm'
import { getPresetColorLabel } from '../../lib/colorLabels'

describe('EventForm', () => {
  it('模块可导入', async () => {
    const mod = await import('../EventForm')
    expect(mod.EventForm).toBeDefined()
    expect(typeof mod.EventForm).toBe('function')
  })

  it('色板具备 group、中文 aria-label、aria-pressed 与 focus-visible 焦点环并支持切换', () => {
    render(<EventForm categories={[]} tags={[]} onSubmit={vi.fn()} />)

    const group = screen.getByRole('group', { name: '事件颜色' })
    const swatches = within(group).getAllByRole('button')
    expect(swatches).toHaveLength(PRESET_COLORS.length)

    swatches.forEach((btn, idx) => {
      const expectedLabel = `选择颜色：${getPresetColorLabel(PRESET_COLORS[idx], idx)}`
      expect(btn).toHaveAttribute('aria-label', expectedLabel)
      expect(btn.className).toContain('focus-visible:ring-focus')
    })

    expect(swatches[0]).toHaveAttribute('aria-pressed', 'false')
    expect(swatches[1]).toHaveAttribute('aria-pressed', 'false')

    fireEvent.click(swatches[1])
    expect(swatches[0]).toHaveAttribute('aria-pressed', 'false')
    expect(swatches[1]).toHaveAttribute('aria-pressed', 'true')
  })

  it('选择分类继承颜色时色板按钮禁用且仍保留可读无障碍标签', () => {
    render(
      <EventForm
        initialValues={{ id: 1, title: '评审', categoryId: 10, color: PRESET_COLORS[2] }}
        categories={[{ id: 10, name: '工作', color: PRESET_COLORS[2] }]}
        tags={[]}
        onSubmit={vi.fn()}
      />
    )

    const group = screen.getByRole('group', { name: '事件颜色' })
    const swatches = within(group).getAllByRole('button')
    expect(swatches[2]).toBeDisabled()
    expect(swatches[2]).toHaveAttribute('aria-label', `选择颜色：${getPresetColorLabel(PRESET_COLORS[2], 2)}`)
    expect(swatches[2]).toHaveAttribute('aria-pressed', 'true')
  })
})
