import { Suspense, useEffect, useRef } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { Menu } from 'lucide-react'
import { AnimatePresence, motion } from 'framer-motion'
import { Sidebar } from './Sidebar'
import { ShortcutsDialog } from './ShortcutsDialog'
import { ErrorBoundary } from './ErrorBoundary'
import { Skeleton } from '@/core/components/ui/skeleton'
import { useShellStore } from '@/core/store/shellStore'
import { moduleRegistry } from '@/core/lib/moduleRegistry'
import { useSseNotifications } from '@/core/hooks/useSseNotifications'
import { useGlobalShortcuts } from '@/core/hooks/useGlobalShortcuts'

const FOCUSABLE_SELECTOR =
  'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'

function RouteFallback() {
  return (
    <div
      role="status"
      aria-label="页面加载中"
      aria-busy="true"
      className="flex flex-col gap-4 p-6 h-full"
    >
      <Skeleton className="h-9 w-56" />
      <Skeleton className="h-32 w-full" />
      <Skeleton className="flex-1 w-full" />
    </div>
  )
}

export function AppShell() {
  useSseNotifications()
  useGlobalShortcuts()
  const { pathname } = useLocation()
  const sidebarOpen = useShellStore((s) => s.sidebarOpen)
  const setSidebarOpen = useShellStore((s) => s.setSidebarOpen)
  const globalOverlays = moduleRegistry.getGlobalOverlays()
  const drawerRef = useRef<HTMLDivElement>(null)
  const menuButtonRef = useRef<HTMLButtonElement>(null)
  const prevSidebarOpenRef = useRef(false)

  useEffect(() => {
    const wasOpen = prevSidebarOpenRef.current
    prevSidebarOpenRef.current = sidebarOpen

    if (!sidebarOpen) {
      if (wasOpen) {
        menuButtonRef.current?.focus()
      }
      return
    }

    const drawerEl = drawerRef.current
    if (drawerEl) {
      const focusables = Array.from(drawerEl.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR))
      if (focusables.length > 0) {
        focusables[0].focus()
      } else {
        drawerEl.focus()
      }
    }

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault()
        setSidebarOpen(false)
        return
      }
      if (e.key !== 'Tab' || !drawerRef.current) return

      const focusables = Array.from(drawerRef.current.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR))
      if (focusables.length === 0) {
        e.preventDefault()
        drawerRef.current.focus()
        return
      }
      const first = focusables[0]
      const last = focusables[focusables.length - 1]
      const active = document.activeElement as HTMLElement | null

      if (!active || !drawerRef.current.contains(active)) {
        e.preventDefault()
        first.focus()
      } else if (e.shiftKey && active === first) {
        e.preventDefault()
        last.focus()
      } else if (!e.shiftKey && active === last) {
        e.preventDefault()
        first.focus()
      }
    }

    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [sidebarOpen, setSidebarOpen])

  return (
    <div className="flex h-screen relative"
      style={{ background: 'linear-gradient(145deg, var(--color-gradient-from) 0%, var(--color-gradient-via) 50%, var(--color-gradient-to) 100%)' }}>
      {/* 微妙网格纹理 */}
      <div
        className="absolute inset-0 pointer-events-none opacity-[0.025]"
        style={{
          backgroundImage: 'radial-gradient(circle, var(--color-grid-dot) 1px, transparent 1px)',
          backgroundSize: '28px 28px',
        }}
      />

      {/* 桌面端固定侧边栏 */}
      <div className="hidden md:block h-full">
        <Sidebar />
      </div>

      {/* 移动端抽屉侧边栏 */}
      <AnimatePresence>
        {sidebarOpen && (
          <>
            <motion.div
              aria-hidden="true"
              className="fixed inset-0 z-30 bg-overlay backdrop-blur-sm md:hidden"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setSidebarOpen(false)}
            />
            <motion.div
              ref={drawerRef}
              id="mobile-sidebar-drawer"
              role="dialog"
              aria-modal="true"
              aria-label="导航菜单"
              tabIndex={-1}
              className="fixed inset-y-0 left-0 z-40 md:hidden focus:outline-none"
              initial={{ x: -260 }}
              animate={{ x: 0 }}
              exit={{ x: -260 }}
              transition={{ type: 'spring', stiffness: 380, damping: 36 }}
            >
              <Sidebar onNavigate={() => setSidebarOpen(false)} />
            </motion.div>
          </>
        )}
      </AnimatePresence>

      <main className="flex-1 overflow-hidden p-4 relative z-0">
        <div className="h-full bg-surface/90 backdrop-blur rounded-2xl shadow-float border border-border-subtle overflow-hidden relative">
          {/* 移动端打开侧边栏按钮 */}
          <button
            ref={menuButtonRef}
            type="button"
            data-pet-avoid="mobile-menu"
            aria-expanded={sidebarOpen}
            aria-controls="mobile-sidebar-drawer"
            onClick={() => setSidebarOpen(true)}
            className="md:hidden absolute left-3 bottom-3 z-20 w-11 h-11 rounded-full bg-accent text-accent-fg shadow-float flex items-center justify-center focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-focus focus-visible:ring-offset-2"
            aria-label="打开侧边栏"
          >
            <Menu className="w-5 h-5" />
          </button>
          <ErrorBoundary key={pathname}>
            <Suspense fallback={<RouteFallback />}>
              <Outlet />
            </Suspense>
          </ErrorBoundary>
        </div>
      </main>

      <ShortcutsDialog />
      {globalOverlays.map(({ moduleId, Component }) => (
        <ErrorBoundary key={moduleId} silent>
          <Component />
        </ErrorBoundary>
      ))}
    </div>
  )
}
