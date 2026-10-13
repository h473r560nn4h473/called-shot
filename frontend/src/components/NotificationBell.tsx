import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { unreadNotificationCount } from '@/api/notification'
import { useAuth } from '@/auth/useAuth'

const ROUND = 'relative grid h-9 w-9 place-items-center rounded-full border border-line bg-glass-strong text-text'

/**
 * 읽지 않은 알림 수를 단 종. 로그인하지 않았으면 자리만 차지한다. 1분마다 다시 센다.
 * 관리자에게는 종 옆에 관리자 화면으로 가는 섭리의 눈을 함께 둔다.
 */
export default function NotificationBell({ className = '' }: { className?: string }) {
  const { isLoggedIn, isAdmin } = useAuth()
  const unread = useQuery({
    queryKey: ['notifications', 'unread'],
    queryFn: unreadNotificationCount,
    enabled: isLoggedIn,
    refetchInterval: 60_000,
  })
  if (!isLoggedIn) return <span className={`w-9 ${className}`} />
  const count = unread.data ?? 0
  const bell = (
    <Link to="/notifications" aria-label={count > 0 ? `알림 ${count}개 안 읽음` : '알림'} className={`${ROUND} ${className}`}>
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
  if (!isAdmin) return bell
  return (
    <div className="flex items-center gap-2">
      <Link to="/admin" aria-label="관리자 화면" className={ROUND}>
        <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinejoin="round" aria-hidden="true">
          <path d="M12 3L21.5 19.5H2.5Z" />
          <path d="M7.2 14Q12 9.8 16.8 14Q12 18.2 7.2 14Z" />
          <circle cx="12" cy="14" r="1.5" fill="#ffe39a" stroke="none" />
        </svg>
      </Link>
      {bell}
    </div>
  )
}
