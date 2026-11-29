import { useCallback, useState } from 'react'
import type { TaskProfile } from '@/api/types.gen'
import { useTasks } from '../hooks/useTasks'
import { useTodoStore } from '../store/todoStore'
import { useTodoKeyboardShortcuts } from '../hooks/useTodoKeyboardShortcuts'
import { TaskToolbar } from './TaskToolbar'
import { BoardView } from './BoardView'
import { ListView } from './ListView'
import { TaskForm } from './TaskForm'
import { Skeleton } from '@/core/components/ui/skeleton'
import { EmptyState } from '@/core/components/ui/empty-state'
import { Button } from '@/core/components/ui/button'

export default function TodoPage() {
  const { viewMode, setViewMode } = useTodoStore()
  const { data: tasks = [], isLoading, isError, isFetching, refetch } = useTasks()
  const [editTask, setEditTask] = useState<TaskProfile | null>(null)
  const [showNewForm, setShowNewForm] = useState(false)
  const handleNewTask = useCallback(() => setShowNewForm(true), [])

  // 放在早期 return 之前保证 Hooks 调用顺序稳定
  useTodoKeyboardShortcuts({ onNewTask: handleNewTask })

  if (isLoading) {
    return (
      <div className="flex flex-col gap-3 p-4" aria-busy="true">
        <Skeleton className="h-10 w-64" />
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-24 w-full" />
      </div>
    )
  }

  if (isError) {
    return (
      <EmptyState
        title="加载失败"
        description="无法获取任务列表，请稍后重试"
        action={
          <Button
            variant="outline"
            size="sm"
            onClick={() => {
              void refetch()
            }}
            disabled={isFetching}
          >
            {isFetching ? '重试中…' : '重试'}
          </Button>
        }
      />
    )
  }

  return (
    <div className="flex flex-col h-full">
      <TaskToolbar
        viewMode={viewMode}
        onViewModeChange={setViewMode}
        onNewTask={() => setShowNewForm(true)}
      />

      {viewMode === 'board' ? (
        <BoardView tasks={tasks} onEdit={setEditTask} />
      ) : (
        <ListView tasks={tasks} onEdit={setEditTask} />
      )}

      {/* Edit form — key ensures state resets when switching tasks */}
      <TaskForm key={editTask?.id ?? 'edit'} task={editTask} open={!!editTask} onClose={() => setEditTask(null)} />

      {/* New task form */}
      <TaskForm key="new" task={null} open={showNewForm} onClose={() => setShowNewForm(false)} />
    </div>
  )
}
