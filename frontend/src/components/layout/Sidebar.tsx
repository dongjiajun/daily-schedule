import { useLocation, useNavigate } from 'react-router-dom'
import { CalendarDays, LogOut, X } from 'lucide-react'
import { useAuthStore } from '@/core/store/authStore'
import { moduleRegistry } from '@/core/lib/moduleRegistry'

/**
 * 通用 Sidebar Shell：
 * - 顶部：Logo + 模块导航按钮
 * - 中部：当前活跃模块的 sidebarComponent
 * - 底部：模块侧栏底部插件 + 用户信息 + 登出
 */
export function Sidebar({ onNavigate }: { onNavigate?: () => void }) {
  const location = useLocation()
  const navigate = useNavigate()
  const user = useAuthStore((s) => s.user)
  const logout = useAuthStore((s) => s.logout)
  const modules = moduleRegistry.getAll()
  const sidebarFooters = moduleRegistry.getSidebarFooters()

  // 根据当前路由匹配活跃模块
  const activeModule = modules.find((m) =>
    m.routes.some((r) => {
      if (r.index) return location.pathname === '/'
      if (r.path) return location.pathname.startsWith(`/${r.path}`)
      return false
    })
  )

  const ActiveSidebarComponent = activeModule?.sidebarComponent

  return (
    <aside
      data-pet-avoid="sidebar"
      className="w-60 h-full bg-gradient-to-b from-surface via-surface to-sidebar-muted border-r border-border-subtle flex flex-col relative z-10"
    >
      {/* Header */}
      <div className="px-5 py-4 border-b border-border-subtle flex items-center justify-between">
        <h1 className="text-base font-bold text-foreground flex items-center gap-2.5 tracking-tight">
          <div className="w-8 h-8 rounded-xl bg-accent text-accent-fg flex items-center justify-center shadow-card">
            <CalendarDays className="w-4 h-4" />
          </div>
          日程管理
        </h1>
        {onNavigate && (
          <button
            type="button"
            onClick={onNavigate}
            className="md:hidden p-1.5 rounded-lg text-foreground-muted hover:text-foreground-secondary hover:bg-hover transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-focus"
            aria-label="关闭侧边栏"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>

      {/* Module navigation */}
      {modules.length > 1 && (
        <div className="px-3 py-2 border-b border-border-subtle">
          <div className="flex flex-col gap-0.5">
            {modules.map((m) => {
              const isActive = m.id === activeModule?.id
              const Icon = m.icon
              return (
                <button
                  key={m.id}
                  onClick={() => {
                    const defaultRoute = m.routes[0]
                    if (defaultRoute?.index) {
                      navigate('/')
                    } else if (defaultRoute?.path) {
                      navigate(`/${defaultRoute.path}`)
                    }
                    onNavigate?.()
                  }}
                  className={`relative flex items-center gap-2.5 w-full px-3 py-2 rounded-lg text-sm transition-all duration-fast ${
                    isActive
                      ? 'bg-surface text-foreground font-medium shadow-card ring-1 ring-border-subtle pl-3.5'
                      : 'text-foreground-muted hover:bg-hover hover:text-foreground-secondary'
                  }`}
                  title={m.name}
                >
                  {isActive && (
                    <span
                      aria-hidden="true"
                      className="absolute left-1.5 top-1/2 -translate-y-1/2 w-1 h-4 rounded-full bg-accent"
                    />
                  )}
                  <Icon className="w-4 h-4 shrink-0" />
                  <span>{m.name}</span>
                </button>
              )
            })}
          </div>
        </div>
      )}

      {/* Active module sidebar content */}
      <div className="flex-1 flex flex-col overflow-hidden">
        {ActiveSidebarComponent ? (
          <ActiveSidebarComponent onNavigate={onNavigate} />
        ) : (
          <div className="flex-1" />
        )}
      </div>

      {/* Footer — SidebarFooters + User + Logout */}
      <div className="mt-auto">
        {sidebarFooters.map(({ moduleId, Component }) => (
          <Component key={moduleId} onNavigate={onNavigate} />
        ))}

        <div className="px-4 py-3 border-t border-border-subtle">
        <div
          className="flex items-center justify-between group cursor-pointer py-1"
          onClick={logout}
          title="退出登录"
        >
          <span className="text-sm text-foreground-muted truncate group-hover:text-foreground-secondary transition-colors">
            {user?.displayName ?? user?.username ?? '未登录'}
          </span>
          <LogOut className="w-3.5 h-3.5 text-foreground-muted group-hover:text-foreground-secondary transition-colors" />
        </div>
      </div>
      </div>
    </aside>
  )
}
