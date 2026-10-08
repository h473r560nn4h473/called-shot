import { useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import { Outlet } from 'react-router'
import { followSession } from '@/auth/sessionSync'
import StillStars from '@/components/StillStars'
import TabBar from '@/components/TabBar'

/** 휴대폰 폭에서는 가운데 한 줄 화면을 쓰고 넓은 화면(lg)에서는 창 너비 전체를 쓴다. */
export default function RootLayout() {
  const queryClient = useQueryClient()
  useEffect(() => followSession(queryClient), [queryClient])
  return (
    <div className="scene relative isolate mx-auto min-h-dvh max-w-[480px] pb-20 text-text shadow-[0_0_40px_rgba(0,0,0,.5)] lg:max-w-none lg:pt-[60px] lg:pb-10 lg:shadow-none">
      <StillStars />
      <div className="relative">
        <Outlet />
      </div>
      <TabBar />
    </div>
  )
}
