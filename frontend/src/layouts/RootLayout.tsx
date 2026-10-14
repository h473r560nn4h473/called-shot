import { useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { followSession } from '@/auth/sessionSync'
import { useAuth } from '@/auth/useAuth'
import LegalFooter from '@/components/LegalFooter'
import StillStars from '@/components/StillStars'
import TabBar from '@/components/TabBar'
import { LEGAL_PATHS } from '@/lib/terms'

/** 휴대폰 폭에서는 가운데 한 줄 화면을 쓰고 넓은 화면(lg)에서는 창 너비 전체를 쓴다. */
export default function RootLayout() {
  const queryClient = useQueryClient()
  useEffect(() => followSession(queryClient), [queryClient])
  const { me } = useAuth()
  const { pathname, search } = useLocation()
  // 약관에 동의하지 않은 회원은 동의 화면으로 보낸다. 약관을 열어 보거나 소멸할 수 있도록 약관 페이지와 소멸 화면은 둔다
  const mustAgree = me?.termsAgreed === false && !['/agree', '/me/withdraw', ...LEGAL_PATHS].includes(pathname)
  return (
    <div className="scene relative isolate mx-auto min-h-dvh max-w-[480px] pb-20 text-text shadow-[0_0_40px_rgba(0,0,0,.5)] lg:max-w-none lg:pt-[60px] lg:pb-10 lg:shadow-none">
      <StillStars />
      <div className="relative">
        {mustAgree ? <Navigate to={`/agree?next=${encodeURIComponent(pathname + search)}`} replace /> : <Outlet />}
        <LegalFooter />
      </div>
      <TabBar />
    </div>
  )
}
