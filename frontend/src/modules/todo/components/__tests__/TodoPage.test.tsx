import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent } from '@testing-library/react'

const refetchMock = vi.fn()
let mockTasksReturn = {
  data: [] as unknown[],
  isLoading: true,
  isError: false,
  isFetching: false,
  refetch: refetchMock,
}

vi.mock('@/api/sdk.gen', () => ({
  listTasks: vi.fn().mockResolvedValue({ data: [], response: { ok: true } }),
  createTask: vi.fn(),
  deleteTask: vi.fn(),
  moveTask: vi.fn(),
}))

vi.mock('../../hooks/useTasks', () => ({
  useTasks: () => mockTasksReturn,
}))

describe('TodoPage', () => {
  beforeEach(() => {
    refetchMock.mockReset()
    mockTasksReturn = {
      data: [],
      isLoading: true,
      isError: false,
      isFetching: false,
      refetch: refetchMock,
    }
  })

  it('模块可导入', async () => {
    const mod = await import('../TodoPage')
    expect(mod.default).toBeDefined()
    expect(typeof mod.default).toBe('function')
  })

  it('加载中渲染骨架占位（Skeleton）', async () => {
    const { default: TodoPage } = await import('../TodoPage')
    const { container } = render(<TodoPage />)
    // 3 个 Skeleton 均为 aria-hidden 装饰块 + 容器 aria-busy
    expect(container.querySelector('[aria-busy="true"]')).not.toBeNull()
    expect(container.querySelectorAll('[aria-hidden="true"]')).toHaveLength(3)
  })

  it('加载失败时渲染重试按钮，点击触发 refetch', async () => {
    mockTasksReturn = {
      data: [],
      isLoading: false,
      isError: true,
      isFetching: false,
      refetch: refetchMock,
    }
    const { default: TodoPage } = await import('../TodoPage')
    render(<TodoPage />)

    expect(screen.getByText('加载失败')).toBeInTheDocument()
    const retryBtn = screen.getByRole('button', { name: '重试' })
    expect(retryBtn).toBeEnabled()

    fireEvent.click(retryBtn)
    expect(refetchMock).toHaveBeenCalledTimes(1)
  })

  it('重试进行中按钮置为禁用且提示重试中', async () => {
    mockTasksReturn = {
      data: [],
      isLoading: false,
      isError: true,
      isFetching: true,
      refetch: refetchMock,
    }
    const { default: TodoPage } = await import('../TodoPage')
    render(<TodoPage />)

    const retryBtn = screen.getByRole('button', { name: '重试中…' })
    expect(retryBtn).toBeDisabled()
  })
})
