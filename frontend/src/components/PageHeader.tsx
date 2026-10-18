import type { ReactNode } from 'react'
import { useLocation, useNavigate } from 'react-router'
import NotificationBell from '@/components/NotificationBell'
import { useMediaQuery, WIDE_SCREEN } from '@/lib/useMediaQuery'

type Props = {
  title?: ReactNode
  /** 뒤로 가기 버튼을 보일지 */
  back?: boolean
  /** 오른쪽 끝. 비우면 알림 종 */
  right?: ReactNode
  /** 제목 아래에 넣을 내용(가게 이름·검색창 등) */
  children?: ReactNode
}

/** 일반 화면의 머리: 어두운 띠와 아래쪽 옅은 빛 선 하나. */
export default function PageHeader({ title, back, right, children }: Props) {
  const navigate = useNavigate()
  // 공유 링크·새 탭으로 바로 들어온 첫 화면(key 가 default)은 뒤로 갈 곳이 없으니 첫 화면으로 보낸다
  const firstPage = useLocation().key === 'default'
  // 넓은 화면에서는 위쪽 메뉴 줄에 종이 있다
  const wide = useMediaQuery(WIDE_SCREEN)
  return (
    <header className="relative mb-3 bg-[linear-gradient(rgba(6,5,14,.92),rgba(6,5,14,.75))] px-4 pt-4 pb-3 text-text lg:mb-4 lg:pt-6 lg:pb-5">
      <div className="wide">
        {/* 넓은 화면에서는 제목을 왼쪽에 크게 두고 빈 자리 맞춤용 칸은 숨긴다 */}
        <div className="flex h-9 items-center justify-between lg:justify-start lg:gap-3">
          {back ? (
            <button type="button" aria-label="뒤로" onClick={() => (firstPage ? navigate('/') : navigate(-1))} className="grid h-9 w-9 place-items-center text-xl text-muted">
              <span aria-hidden="true">‹</span>
            </button>
          ) : <span className="w-9 lg:hidden" />}
          {title !== undefined && <h1 className="text-lg font-bold lg:text-3xl">{title}</h1>}
          {right ? <div className="lg:ml-auto">{right}</div> : !wide ? <NotificationBell /> : null}
        </div>
        {children}
      </div>
      <span aria-hidden="true" className="absolute inset-x-4 bottom-0 h-px bg-[linear-gradient(90deg,transparent,rgba(190,170,255,.55),transparent)]" />
    </header>
  )
}
