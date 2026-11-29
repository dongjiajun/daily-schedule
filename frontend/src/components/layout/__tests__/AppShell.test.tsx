import { useState, type ComponentType, type ReactNode } from 'react'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, act, fireEvent, waitFor, within } from '@testing-library/react'
import { AppShell } from '../AppShell'
import { useShellStore } from '@/core/store/shellStore'

const sseSpy = vi.fn()
vi.mock('@/core/hooks/useSseNotifications', () => ({
  useSseNotifications: () => sseSpy(),
}))

let mockPathname = '/'
let mockOutletNode: ReactNode = <div data-testid="outlet" />
let mockSidebarFooters: Array<{ moduleId: string; Component: ComponentType<{ onNavigate?: () => void }> }> = []

vi.mock('react-router-dom', () => ({
  Outlet: () => <>{mockOutletNode}</>,
  useLocation: () => ({ pathname: mockPathname }),
  useNavigate: () => vi.fn(),
}))

vi.mock('@/core/lib/moduleRegistry', () => ({
  moduleRegistry: {
    getAll: () => [],
    getGlobalOverlays: () => [
      { moduleId: 'test-overlay', Component: () => <div data-testid="slot-overlay" /> },
    ],
    getSidebarFooters: () => mockSidebarFooters,
  },
}))

describe('AppShell', () => {
  beforeEach(() => {
    mockPathname = '/'
    mockOutletNode = <div data-testid="outlet" />
    mockSidebarFooters = []
    useShellStore.setState({ sidebarOpen: false })
  })

  it('模块可导入并渲染 globalOverlayComponent 扩展槽位与挂载 SSE 订阅', () => {
    render(<AppShell />)
    expect(sseSpy).toHaveBeenCalled()
    expect(screen.getByTestId('outlet')).toBeInTheDocument()
    expect(screen.getByTestId('slot-overlay')).toBeInTheDocument()
  })

  it('子路由挂起时展示带 role=status 的骨架占位，解析后渲染页面内容', async () => {
    let resolved = false
    let resolveFn!: () => void
    const pending = new Promise<void>((r) => {
      resolveFn = () => {
        resolved = true
        r()
      }
    })

    function SuspendingChild() {
      if (!resolved) throw pending
      return <div data-testid="resolved-page">已加载页面</div>
    }
    mockOutletNode = <SuspendingChild />

    render(<AppShell />)
    expect(screen.getByRole('status', { name: '页面加载中' })).toBeInTheDocument()

    await act(async () => {
      resolveFn()
      await pending
    })
    expect(screen.getByTestId('resolved-page')).toBeInTheDocument()
  })

  it('子路由异常由路由级 ErrorBoundary 捕获并在切换路由时复位', () => {
    const errSpy = vi.spyOn(console, 'error').mockImplementation(() => {})
    function BrokenPage() {
      const [crash] = useState(true)
      if (crash) throw new Error('ChunkLoadError: mock fail')
      return null
    }

    mockPathname = '/broken'
    mockOutletNode = <BrokenPage />

    const { rerender } = render(<AppShell />)
    expect(screen.getByText('页面出现错误')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '重新加载' })).toBeInTheDocument()

    // 切换 pathname 后，key={pathname} 复位 ErrorBoundary
    mockPathname = '/todo'
    mockOutletNode = <div data-testid="recovered-page">正常任务页</div>
    rerender(<AppShell />)

    expect(screen.queryByText('页面出现错误')).not.toBeInTheDocument()
    expect(screen.getByTestId('recovered-page')).toBeInTheDocument()
    errSpy.mockRestore()
  })

  it('移动端抽屉打开具备 dialog 无障碍属性，Esc 关闭后焦点还原至触发按钮', async () => {
    render(<AppShell />)

    const triggerBtn = screen.getByRole('button', { name: '打开侧边栏' })
    expect(triggerBtn).toHaveAttribute('aria-expanded', 'false')
    expect(triggerBtn).toHaveAttribute('aria-controls', 'mobile-sidebar-drawer')
    expect(document.activeElement).not.toBe(triggerBtn)

    fireEvent.click(triggerBtn)

    const dialog = screen.getByRole('dialog', { name: '导航菜单' })
    expect(dialog).toHaveAttribute('aria-modal', 'true')
    expect(triggerBtn).toHaveAttribute('aria-expanded', 'true')
    expect(dialog.contains(document.activeElement)).toBe(true)

    fireEvent.keyDown(window, { key: 'Escape' })

    await waitFor(() => {
      expect(screen.queryByRole('dialog', { name: '导航菜单' })).not.toBeInTheDocument()
    })
    expect(triggerBtn).toHaveAttribute('aria-expanded', 'false')
    expect(document.activeElement).toBe(triggerBtn)
  })

  it('移动端抽屉内 Tab / Shift+Tab 焦点首尾循环', () => {
    mockSidebarFooters = [
      {
        moduleId: 'test-footer',
        Component: () => <button type="button">底部扩展按钮</button>,
      },
    ]
    render(<AppShell />)

    fireEvent.click(screen.getByRole('button', { name: '打开侧边栏' }))
    const dialog = screen.getByRole('dialog', { name: '导航菜单' })
    const closeBtn = within(dialog).getByRole('button', { name: '关闭侧边栏' })
    const footerBtn = within(dialog).getByRole('button', { name: '底部扩展按钮' })

    expect(document.activeElement).toBe(closeBtn)

    // 首个元素按 Shift+Tab 循环到末个元素
    fireEvent.keyDown(window, { key: 'Tab', shiftKey: true })
    expect(document.activeElement).toBe(footerBtn)

    // 末个元素按 Tab 循环回首个元素
    fireEvent.keyDown(window, { key: 'Tab' })
    expect(document.activeElement).toBe(closeBtn)
  })
})
