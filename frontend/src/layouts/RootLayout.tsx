import { useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import { Navigate, Outlet, ScrollRestoration, useLocation } from 'react-router'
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
    <div className="scene relative isolate mx-auto flex min-h-dvh max-w-[480px] flex-col pb-20 text-text shadow-[0_0_40px_rgba(0,0,0,.5)] lg:max-w-none lg:pt-[60px] lg:pb-10 lg:shadow-none">
      <StillStars />
      {/* 본문이 짧아도 바닥글이 화면 아래(탭 줄 위)에 오도록 본문 칸이 남는 높이를 채운다 */}
      <div className="relative flex-1">
        {mustAgree ? <Navigate to={`/agree?next=${encodeURIComponent(pathname + search)}`} replace /> : <Outlet />}
      </div>
      {/* 계시 화면은 화면을 꽉 채우므로 바닥글을 그 안에 겹쳐 둔다(여기 두면 스크롤이 생긴다) */}
      {pathname !== '/' && <LegalFooter />}
      <TabBar />
      {/* 새 화면은 맨 위에서 열고 뒤로 가면 보던 자리로 돌아간다 */}
      <ScrollRestoration />
    </div>
  )
}
