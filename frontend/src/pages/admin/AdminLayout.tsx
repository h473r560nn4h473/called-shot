import { useQuery } from '@tanstack/react-query'
import { NavLink, Outlet } from 'react-router'
import { fetchDashboard } from '@/api/admin'
import { useAuth } from '@/auth/useAuth'
import PageHeader from '@/components/PageHeader'
import { Spinner } from '@/components/ui'
import { LoginPrompt } from '@/pages/me/MePage'

const MENU = [
  { to: '/admin', label: '대시보드', end: true },
  { to: '/admin/reviews', label: '리뷰 승인' },
  { to: '/admin/menu-submissions', label: '메뉴 신청' },
  { to: '/admin/store-reports', label: '가게 제보' },
  { to: '/admin/reports', label: '신고' },
  { to: '/admin/contents', label: '콘텐츠' },
  { to: '/admin/users', label: '회원' },
  { to: '/admin/restaurants', label: '음식점' },
  { to: '/admin/logs', label: '조치 이력' },
]

/** 대기 건수를 금색으로 붙여 보여 줄 메뉴와 대시보드 값의 짝 */
const PENDING_KEY = { '/admin/reviews': 'pendingReviews', '/admin/reports': 'pendingReports' } as const

/** 관리자 화면 틀. 휴대폰 폭에서는 위에 가로로 넘기는 메뉴를 두고 넓은 화면에서는 왼쪽 메뉴 칸을 둔다. */
export default function AdminLayout() {
  const { isLoggedIn, isAdmin, loading } = useAuth()
  // 대시보드와 같은 조회라 한 번만 받아 온다
  const dashboard = useQuery({ queryKey: ['admin', 'dashboard', 7], queryFn: () => fetchDashboard(7), enabled: isAdmin })
  if (!isLoggedIn) return <LoginPrompt next="/admin" title="관리자" />
  if (loading) return <><PageHeader title="관리자" /><Spinner /></>
  if (!isAdmin) {
    return <><PageHeader title="관리자" /><p className="px-6 py-14 text-center text-sm text-muted">관리자만 볼 수 있어요.</p></>
  }
  return (
    <>
      <PageHeader title="관리자" />
      <div className="wide pb-6 lg:grid lg:grid-cols-[200px_1fr] lg:items-start lg:gap-5 lg:px-6">
        <nav aria-label="관리자 메뉴" className="mb-3 overflow-x-auto px-3.5 lg:mb-0 lg:overflow-visible lg:px-0">
          <div className="flex gap-1.5 lg:flex-col lg:gap-0.5 lg:rounded-md lg:border lg:border-line lg:bg-glass lg:p-1.5">
            {MENU.map((m) => {
              const key = PENDING_KEY[m.to as keyof typeof PENDING_KEY]
              const pending = key ? dashboard.data?.[key] ?? 0 : 0
              return (
                <NavLink key={m.to} to={m.to} end={m.end}
                         className={({ isActive }) => `flex shrink-0 items-center justify-between gap-2 rounded-md border px-3 py-1.5 text-sm whitespace-nowrap lg:rounded-[4px] lg:border-0 lg:border-l-2 lg:py-2 ${isActive ? 'border-[#8f7cf0] bg-violet/35 font-bold text-white lg:border-l-gold' : 'border-line text-muted lg:border-l-transparent'}`}>
                  {m.label}
                  {pending > 0 && <b className="text-xs text-gold">{pending}</b>}
                </NavLink>
              )
            })}
          </div>
        </nav>
        <div className="min-w-0 px-3.5 lg:px-0"><Outlet /></div>
      </div>
    </>
  )
}
