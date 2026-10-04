import type { ReactNode } from 'react'
import { useNavigate } from 'react-router'

type Props = {
  title?: ReactNode
  /** 뒤로 가기 버튼을 보일지 */
  back?: boolean
  /** 오른쪽 끝(알림 종 등) */
  right?: ReactNode
  /** 제목 아래에 넣을 내용(가게 이름·검색창 등) */
  children?: ReactNode
}

/** 일반 화면의 머리: 어두운 띠와 아래쪽 옅은 빛 선 하나. */
export default function PageHeader({ title, back, right, children }: Props) {
  const navigate = useNavigate()
  return (
    <header className="relative bg-[linear-gradient(rgba(6,5,14,.92),rgba(6,5,14,.75))] px-4 pt-4 pb-3 text-text">
      <div className="flex h-9 items-center justify-between">
        {back ? (
          <button type="button" aria-label="뒤로" onClick={() => navigate(-1)} className="grid h-9 w-9 place-items-center text-xl text-muted">
            <span aria-hidden="true">‹</span>
          </button>
        ) : <span className="w-9" />}
        {title !== undefined && <h1 className="text-lg font-bold">{title}</h1>}
        {right ?? <span className="w-9" />}
      </div>
      {children}
      <span aria-hidden="true" className="absolute inset-x-4 bottom-0 h-px bg-[linear-gradient(90deg,transparent,rgba(190,170,255,.55),transparent)]" />
    </header>
  )
}
