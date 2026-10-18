import { useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router'
import { useAuth } from '@/auth/useAuth'
import MiniBall from '@/components/MiniBall'
import { LITTLE_DIPPER } from '@/lib/constellations'

const AUTH_PAGES = ['/login', '/signup', '/password', '/oauth']

/** 탭 글자 모양. 성좌 화면에 있으면 다른 탭이 선택됐을 때와 같은 모양을 쓴다. */
function slotClass(active: boolean) {
  return `relative flex w-full flex-col items-center lg:w-auto gap-0.5 py-2 text-[11px] ${active ? 'font-bold text-[#c4b0ff]' : 'text-[#d8d4ff]/60'}
    lg:h-full lg:flex-row lg:gap-2 lg:py-0 lg:text-[15px]
    lg:after:absolute lg:after:inset-x-0 lg:after:bottom-3 lg:after:h-0.5 lg:after:rounded-[1px]
    ${active ? 'lg:text-white lg:after:bg-gold lg:after:shadow-[0_0_8px_rgba(255,215,122,.7)]' : 'lg:text-[#c9c3f0]'}`
}

/** 불이 꺼진 작은곰자리: 속이 빈 별과 끊긴 선 */
function UnlitDipper() {
  const { stars, path } = LITTLE_DIPPER
  return (
    <svg viewBox="68 148 164 64" className="h-5 w-13" fill="none" stroke="currentColor" aria-hidden="true">
      {path.map((p) => {
        const [a, b] = p.split('-') as Array<keyof typeof stars>
        return <line key={p} x1={stars[a][0]} y1={stars[a][1]} x2={stars[b][0]} y2={stars[b][1]} strokeWidth="2.4" strokeDasharray="5 7" opacity=".45" />
      })}
      {Object.entries(stars).map(([k, [x, y, size]]) => <circle key={k} cx={x} cy={y} r={size * 2.6} strokeWidth="2.6" fill="#08061a" />)}
    </svg>
  )
}

/** 성좌: 금색 네 갈래 별 */
function SparkleIcon() {
  return (
    <svg viewBox="0 0 24 24" className="h-[18px] w-[18px] shrink-0" fill="#ffd77a" aria-hidden="true">
      <path d="M12 2c.5 4.6 2.4 6.5 7 7-4.6.5-6.5 2.4-7 7-.5-4.6-2.4-6.5-7-7 4.6-.5 6.5-2.4 7-7Z" />
      <circle cx="19" cy="18.5" r="1.3" opacity=".7" />
    </svg>
  )
}

/** 소등: 초승달 */
function MoonIcon() {
  return (
    <svg viewBox="0 0 24 24" className="h-[18px] w-[18px] shrink-0 text-[#b9b2e8]" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" aria-hidden="true">
      <path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5Z" />
    </svg>
  )
}

/**
 * 탭 줄의 성좌 자리. 점등하지 않았으면 꺼진 별자리를 눌러 점등 화면으로 가고
 * 점등했으면 프로필 사진·닉네임을 눌러 성좌·소등 메뉴를 연다(휴대폰은 위로 열리고 넓은 화면은 아래로 열린다).
 */
export default function AccountMenu() {
  const { me, isLoggedIn, loading, logout } = useAuth()
  const { pathname, search } = useLocation()
  const [open, setOpen] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    if (!open) return
    const onPointer = (e: PointerEvent) => {
      if (!box.current?.contains(e.target as Node)) setOpen(false)
    }
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return
      setOpen(false)
      trigger.current?.focus()
    }
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  // 로그인을 되살리는 동안에는 점등 글자 없이 자리만 지킨다
  if (!isLoggedIn && loading) {
    return <span className={slotClass(false)} aria-hidden="true"><UnlitDipper /></span>
  }
  if (!isLoggedIn) {
    const onAuthPage = AUTH_PAGES.some((p) => pathname.startsWith(p))
    const to = onAuthPage || pathname === '/' ? '/login' : `/login?next=${encodeURIComponent(pathname + search)}`
    return (
      <Link to={to} className={slotClass(pathname === '/login')}>
        <UnlitDipper />점등
      </Link>
    )
  }

  const item = 'flex w-full items-center gap-3 px-4 py-2.5 text-left text-sm text-text hover:bg-glass-strong focus-visible:bg-glass-strong'
  return (
    <div ref={box} className="relative flex lg:h-full">
      <button ref={trigger} type="button" aria-haspopup="menu" aria-expanded={open} onClick={() => setOpen((o) => !o)}
              className={slotClass(pathname.startsWith('/me'))}>
        {me?.profileImageUrl
          ? <img src={me.profileImageUrl} alt="" className="h-5 w-5 shrink-0 rounded-full border border-line object-cover" />
          : <MiniBall size={20} />}
        <span className="max-w-[7.5em] truncate lg:max-w-[10em]">{me?.nickname ?? '성좌'}</span>
      </button>
      {open && (
        <div role="menu" aria-label="내 메뉴"
             className="absolute right-2 bottom-full mb-2 w-36 overflow-hidden rounded-md border border-line bg-[#0e0b20] py-1 shadow-[0_8px_24px_rgba(0,0,0,.5)]
                        lg:top-full lg:right-0 lg:bottom-auto lg:mt-1 lg:mb-0">
          <Link role="menuitem" to="/me" onClick={() => setOpen(false)} className={item}><SparkleIcon />성좌</Link>
          <button role="menuitem" type="button" onClick={() => { setOpen(false); void logout() }} className={item}>
            <MoonIcon />소등
          </button>
        </div>
      )}
    </div>
  )
}
