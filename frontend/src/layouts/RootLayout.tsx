import { Outlet } from 'react-router'
import StillStars from '@/components/StillStars'
import TabBar from '@/components/TabBar'

/** 휴대폰 너비에 맞춘 한 줄 화면. PC 에서는 가운데에 놓인다. */
export default function RootLayout() {
  return (
    <div className="scene relative isolate mx-auto min-h-dvh max-w-[480px] pb-20 text-text shadow-[0_0_40px_rgba(0,0,0,.5)]">
      <StillStars />
      <div className="relative">
        <Outlet />
      </div>
      <TabBar />
    </div>
  )
}
