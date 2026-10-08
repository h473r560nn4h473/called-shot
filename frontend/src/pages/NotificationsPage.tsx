import { useInfiniteQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { fetchNotifications, readAllNotifications, readNotification } from '@/api/notification'
import { useAuth } from '@/auth/useAuth'
import PageHeader from '@/components/PageHeader'
import { Alert, Card, Spinner } from '@/components/ui'
import { formatDay } from '@/lib/format'
import { flattenPages } from '@/lib/pages'
import { LoginPrompt } from '@/pages/me/MePage'
import type { AppNotification, NotificationDestination } from '@/types/content'

/** 알림이 가리키는 화면 주소 */
function pathOf(destination: NotificationDestination | null): string | undefined {
  switch (destination?.type) {
    case 'RESTAURANT': return `/restaurants/${destination.id}`
    case 'POST': return `/board/${destination.id}`
    case 'MY_REVIEWS': return '/me'
    case 'MY_MENU_SUBMISSIONS': return '/me/menu-submissions'
    case 'MY_STORE_REPORTS': return '/me/store-reports'
    default: return undefined
  }
}

export default function NotificationsPage() {
  const { isLoggedIn } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const list = useInfiniteQuery({
    queryKey: ['notifications', 'list'],
    queryFn: ({ pageParam }) => fetchNotifications(pageParam),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.page + 1 < last.totalPages ? last.page + 1 : undefined),
    enabled: isLoggedIn,
  })
  const [error, setError] = useState<string>()

  if (!isLoggedIn) return <LoginPrompt next="/notifications" title="알림" />

  const refresh = () => queryClient.invalidateQueries({ queryKey: ['notifications'] })

  const open = async (n: AppNotification) => {
    if (!n.read) {
      // 읽음 표시에 실패해도 가려던 화면으로는 간다
      await readNotification(n.id).catch(() => undefined)
      void refresh()
    }
    const path = pathOf(n.destination)
    if (path) navigate(path)
  }

  const items = flattenPages(list.data)
  return (
    <>
      <PageHeader
        title="알림"
        back
        right={(
          <button type="button" onClick={() => void readAllNotifications().then(refresh, (e: unknown) => setError(getErrorMessage(e, '읽음으로 바꾸지 못했어요.')))} className="text-xs font-bold whitespace-nowrap text-sky">
            모두 읽음
          </button>
        )}
      />
      <div className="narrow px-3.5 pb-6">
        {list.isPending && <Spinner />}
        {list.isError && <Alert>{getErrorMessage(list.error, '알림을 불러오지 못했어요.')}</Alert>}
        {error && <div className="mb-3"><Alert>{error}</Alert></div>}
        {list.isSuccess && items.length === 0 && <Card className="p-6 text-center text-sm text-muted">아직 알림이 없어요.</Card>}
        {items.length > 0 && (
          <Card className="overflow-hidden">
            <ul>
              {items.map((n) => (
                <li key={n.id} className="border-t border-line first:border-t-0">
                  <button type="button" onClick={() => void open(n)}
                          className={`flex w-full items-start gap-2.5 px-4 py-3 text-left text-sm ${n.read ? 'text-muted' : 'bg-glass-strong text-text'}`}>
                    <span aria-hidden="true" className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${n.read ? 'bg-transparent' : 'bg-pink'}`} />
                    <span className="flex-1">
                      {!n.read && <span className="sr-only">안 읽음, </span>}
                      <span className={n.read ? '' : 'font-bold'}>{n.message}</span>
                      <span className="mt-0.5 block text-xs text-muted">{formatDay(n.createdAt)}</span>
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          </Card>
        )}
        {list.hasNextPage && (
          <button type="button" onClick={() => void list.fetchNextPage()} className="mt-3 w-full text-sm text-sky">알림 더 보기</button>
        )}
      </div>
    </>
  )
}
