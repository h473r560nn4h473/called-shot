import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { unreadNotificationCount } from '@/api/notification'
import { useAuth } from '@/auth/useAuth'

/** 읽지 않은 알림 수를 단 종. 로그인하지 않았으면 자리만 차지한다. 1분마다 다시 센다. */
export default function NotificationBell({ className = '' }: { className?: string }) {
  const { isLoggedIn } = useAuth()
  const unread = useQuery({
    queryKey: ['notifications', 'unread'],
    queryFn: unreadNotificationCount,
    enabled: isLoggedIn,
    refetchInterval: 60_000,
  })
  if (!isLoggedIn) return <span className={`w-9 ${className}`} />
  const count = unread.data ?? 0
  return (
    <Link to="/notifications" aria-label={count > 0 ? `알림 ${count}개 안 읽음` : '알림'}
          className={`relative grid h-9 w-9 place-items-center rounded-full border border-line bg-glass-strong text-text ${className}`}>
      <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15L6 16Zm4 4a2 2 0 0 0 4 0" />
      </svg>
      {count > 0 && (
        <span aria-hidden="true" className="absolute -top-0.5 -right-0.5 min-w-4.5 rounded-full bg-pink px-1 text-center text-[10px] leading-4.5 font-bold text-night">
          {count > 99 ? '99+' : count}
        </span>
      )}
    </Link>
  )
}
