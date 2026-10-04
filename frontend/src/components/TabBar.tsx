import { NavLink } from 'react-router'
import { useSignal } from '@/lib/signalLoss'

const TABS = [
  { to: '/', label: '계시', end: true, icon: '∞' },
  { to: '/board', label: '교신', end: false, icon: '☰' },
  { to: '/me', label: '성좌', end: false, icon: '◔' },
]

/**
 * 주요 메뉴: 화면 아래에 붙은 탭.
 * 드문 계시가 떠 있는 동안에는 깜빡이다 꺼지고 누를 수 없게 된다(닫히면 천천히 돌아온다).
 */
export default function TabBar() {
  const signal = useSignal()
  return (
    <nav
      aria-label="주요 메뉴"
      data-signal={signal}
      inert={signal === 'out'}
      style={{ '--signal-delay': '40ms' } as React.CSSProperties}
      className="signal-fade fixed inset-x-0 bottom-0 z-20 mx-auto grid max-w-[480px] grid-cols-3 border-t border-[rgba(160,140,255,.2)] bg-[rgba(8,6,20,.94)] pb-[env(safe-area-inset-bottom)]"
    >
      {TABS.map((tab) => (
        <NavLink
          key={tab.to}
          to={tab.to}
          end={tab.end}
          className={({ isActive }) =>
            `flex flex-col items-center gap-0.5 py-2 text-[11px] ${isActive ? 'font-bold text-[#c4b0ff]' : 'text-[#d8d4ff]/60'}`}
        >
          <span aria-hidden="true" className="text-base leading-none">{tab.icon}</span>
          {tab.label}
        </NavLink>
      ))}
    </nav>
  )
}
