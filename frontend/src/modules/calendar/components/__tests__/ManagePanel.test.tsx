import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { render, screen, fireEvent, within, act } from '@testing-library/react'
import { PRESET_COLORS } from '@daily-schedule/shared'
import { ManagePanel } from '../ManagePanel'
import { useCalendarStore } from '../../store/calendarStore'
import { getPresetColorLabel } from '../../lib/colorLabels'

vi.mock('@/api/sdk.gen', () => ({
  listCategories: vi.fn().mockResolvedValue({ data: [], response: { ok: true } }),
  listTags: vi.fn().mockResolvedValue({ data: [], response: { ok: true } }),
  createCategory: vi.fn(),
  createTag: vi.fn(),
  deleteCategory: vi.fn(),
  deleteTag: vi.fn(),
  updateCategory: vi.fn(),
  updateTag: vi.fn(),
}))

vi.mock('../../hooks/useCategories', () => ({
  useCategories: () => ({ data: [] }),
  useCreateCategory: () => ({ mutate: vi.fn(), isPending: false }),
  useUpdateCategory: () => ({ mutate: vi.fn(), isPending: false }),
  useDeleteCategory: () => ({ mutate: vi.fn(), isPending: false }),
}))

vi.mock('../../hooks/useTags', () => ({
  useTags: () => ({ data: [] }),
  useCreateTag: () => ({ mutate: vi.fn(), isPending: false }),
  useUpdateTag: () => ({ mutate: vi.fn(), isPending: false }),
  useDeleteTag: () => ({ mutate: vi.fn(), isPending: false }),
}))

describe('ManagePanel', () => {
  beforeEach(() => {
    useCalendarStore.setState({ showManage: false, manageTab: 'categories' })
  })

  afterEach(() => {
    useCalendarStore.setState({ showManage: false, manageTab: 'categories' })
  })

  it('模块可导入', async () => {
    const mod = await import('../ManagePanel')
    expect(mod.ManagePanel).toBeDefined()
  })

  it('分类面板内 ColorPicker 具备 group、中文 aria-label、aria-pressed 与 focus-visible 焦点环', async () => {
    useCalendarStore.setState({ showManage: true, manageTab: 'categories' })
    await act(async () => {
      render(<ManagePanel />)
    })

    const group = await screen.findByRole('group', { name: '选择颜色' })
    const swatches = within(group).getAllByRole('button')
    expect(swatches).toHaveLength(PRESET_COLORS.length)

    swatches.forEach((btn, idx) => {
      expect(btn).toHaveAttribute('aria-label', `选择颜色：${getPresetColorLabel(PRESET_COLORS[idx], idx)}`)
      expect(btn.className).toContain('focus-visible:ring-focus')
    })

    expect(swatches[0]).toHaveAttribute('aria-pressed', 'true')
    expect(swatches[3]).toHaveAttribute('aria-pressed', 'false')

    fireEvent.click(swatches[3])
    expect(swatches[0]).toHaveAttribute('aria-pressed', 'false')
    expect(swatches[3]).toHaveAttribute('aria-pressed', 'true')
  })
})
