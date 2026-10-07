import { Fragment } from 'react'
import { Link, NavLink, useLocation } from 'react-router'
import MiniBall from '@/components/MiniBall'
import NotificationBell from '@/components/NotificationBell'
import { useSignal } from '@/lib/signalLoss'
import { useMediaQuery, WIDE_SCREEN } from '@/lib/useMediaQuery'

const TABS = [
  { to: '/', label: '계시', end: true, icon: '∞' },
  { to: '/board', label: '교신', end: false, icon: '☰' },
  { to: '/me', label: '성좌', end: false, icon: '◔' },
]

/**
 * 주요 메뉴. 휴대폰 폭에서는 아래 탭이고 넓은 화면(lg)에서는 위쪽 메뉴 줄로 바뀐다.
 * 계시 화면에서는 위쪽 줄을 투명하게 두어 밤하늘 배경이 끊기지 않게 한다.
 * 드문 계시가 떠 있는 동안에는 깜빡이다 꺼지고 누를 수 없게 된다(닫히면 천천히 돌아온다).
 */
export default function TabBar() {
  const onReveal = useLocation().pathname === '/'
  const wide = useMediaQuery(WIDE_SCREEN)
  const signal = useSignal()
  return (
    <nav
      aria-label="주요 메뉴"
      data-signal={signal}
      inert={signal === 'out'}
      style={{ '--signal-delay': '40ms' } as React.CSSProperties}
      className={`signal-fade fixed inset-x-0 bottom-0 z-20 mx-auto grid max-w-[480px] grid-cols-3 border-t border-[rgba(160,140,255,.2)] bg-[rgba(8,6,20,.94)] pb-[env(safe-area-inset-bottom)]
        lg:top-0 lg:bottom-auto lg:flex lg:h-[60px] lg:max-w-none lg:items-stretch lg:gap-8 lg:border-0 lg:px-10 lg:pb-0
        ${onReveal
          ? 'lg:bg-transparent'
          : `lg:bg-[rgba(6,5,14,.86)] lg:backdrop-blur-md
             lg:after:pointer-events-none lg:after:absolute lg:after:inset-x-8 lg:after:bottom-0 lg:after:h-px
             lg:after:bg-[linear-gradient(90deg,transparent,rgba(190,170,255,.5),transparent)]`}`}
    >
      <Link to="/" className="hidden items-center gap-2 font-logo text-[22px] font-bold tracking-wide text-text lg:mr-4 lg:flex">
        <MiniBall size={28} />Called Shot
      </Link>
      {TABS.map((tab) => (
        <Fragment key={tab.to}>
          {/* 넓은 화면: 종과 성좌를 오른쪽 끝으로. 보이는 순서와 키보드 순서가 같도록 그 자리에 그린다. */}
          {wide && tab.to === '/me' && (
            <div className="ml-auto flex items-center self-center">
              <NotificationBell />
            </div>
          )}
          <NavLink
            to={tab.to}
            end={tab.end}
            className={({ isActive }) =>
              `relative flex flex-col items-center gap-0.5 py-2 text-[11px] ${isActive ? 'font-bold text-[#c4b0ff]' : 'text-[#d8d4ff]/60'}
               lg:flex-row lg:justify-center lg:py-0 lg:text-[15px]
               lg:after:absolute lg:after:inset-x-0 lg:after:bottom-3 lg:after:h-0.5 lg:after:rounded-[1px]
               ${isActive ? 'lg:text-white lg:after:bg-gold lg:after:shadow-[0_0_8px_rgba(255,215,122,.7)]' : 'lg:text-[#c9c3f0]'}`}
          >
            <span aria-hidden="true" className="text-base leading-none lg:hidden">{tab.icon}</span>
            {tab.label}
          </NavLink>
        </Fragment>
      ))}
    </nav>
  )
}
