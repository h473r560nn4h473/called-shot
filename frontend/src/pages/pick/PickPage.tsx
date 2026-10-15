import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import catUrl from '@/assets/hole-cat.webp'
import { useAuth } from '@/auth/useAuth'
import HoleAnswer from '@/components/HoleAnswer'
import HoleCat from '@/components/HoleCat'
import HoleGlitch from '@/components/HoleGlitch'
import HoleScramble from '@/components/HoleScramble'
import HoleWaiting from '@/components/HoleWaiting'
import LegalFooter from '@/components/LegalFooter'
import LocationConsentDialog from '@/components/LocationConsentDialog'
import MiniBall from '@/components/MiniBall'
import NotificationBell from '@/components/NotificationBell'
import OracleBall from '@/components/OracleBall'
import PlaceForm from '@/components/PlaceForm'
import ResultConstellation from '@/components/ResultConstellation'
import SignalLoss from '@/components/SignalLoss'
import StarField from '@/components/StarField'
import { CAP_RATIO } from '@/lib/ball/sphere'
import type { StarFrame } from '@/lib/constellations'
import { FOOD_GROUPS } from '@/lib/foodGroups'
import { formatPrice, kakaoMapLink } from '@/lib/format'
import { setSignal, useSignal } from '@/lib/signalLoss'
import { useMediaQuery, useReducedMotion, WIDE_SCREEN } from '@/lib/useMediaQuery'
import { usePlace } from '@/lib/usePlace'
import { loadOptions, saveOptions, summaryText, type PickOptions } from '@/pages/pick/pickOptions'
import RangeSheet from '@/pages/pick/RangeSheet'
import { useRevelation } from '@/pages/pick/useRevelation'
import type { FoodGroup, PickResult } from '@/types/pick'

/** 공 지름. 넓은 화면에서는 더 크게 둔다. */
const BALL_SIZE = 238
const WIDE_BALL_SIZE = 340
/** 휴대폰의 배경 별 자리: 공 중심(머리글 위 여백 16 + 제목 줄 33 + 공 자리 340 의 절반)을 축으로 놓는다. */
const PHONE_STARS: StarFrame = { ballY: 219, scale: 1 }
/**
 * 넓은 화면의 배경 별 자리: 공 중심(위쪽 메뉴 줄 60 + 머리글 위 여백 16 + 공 자리 490 의 절반)을 축으로
 * 공이 커진 만큼 넓혀 별이 공·열린 문에 가리지 않게 한다.
 */
const WIDE_STARS: StarFrame = { ballY: 321, scale: WIDE_BALL_SIZE / BALL_SIZE }
/** 밤하늘 바탕: 왼쪽 위 보라·오른쪽 아래 청록·아래쪽 분홍 빛 번짐 */
const NIGHT_SKY = [
  'radial-gradient(ellipse at 20% 15%, rgba(110,60,220,.55), transparent 55%)',
  'radial-gradient(ellipse at 85% 75%, rgba(20,120,170,.45), transparent 50%)',
  'radial-gradient(ellipse at 50% 120%, rgba(200,80,180,.35), transparent 55%)',
  'var(--color-night)',
].join(', ')

/** 메뉴가 등록되지 않은 가게는 메뉴 자리에 가게 이름을 크게 띄우고 별자리에 품목 제보 별을 더한다. */
const NO_MENU = '품목 미등록'

/** 편의점은 상품 종류만 알려 주므로 가격을 비워 둔다. */
function priceText({ restaurant, menu }: PickResult) {
  if (!menu) return NO_MENU
  if (restaurant.foodGroup === 'CONVENIENCE') return '-'
  return menu.price === null ? '가격 모름' : formatPrice(menu.price)
}

/** 계시 화면: 공을 두 바퀴 굴리면 문이 열리고 구멍 속에 메뉴·가격·가게가 떠오른다. */
export default function PickPage() {
  const { state: place, choose, locateHere, agreeLocation, declineLocation } = usePlace()
  const { isAdmin, loading: authLoading } = useAuth()
  // 드물게 나오는 고양이는 느린 네트워크에서 기다리는 동안 보여 주므로 미리 받아 둔다
  useEffect(() => {
    new Image().src = catUrl
  }, [])
  const wide = useMediaQuery(WIDE_SCREEN)
  const reducedMotion = useReducedMotion()
  const ballSize = wide ? WIDE_BALL_SIZE : BALL_SIZE
  const [options, setOptions] = useState<PickOptions>(loadOptions)
  const [needOneGroup, setNeedOneGroup] = useState(false)
  const [sheetOpen, setSheetOpen] = useState(false)
  // 범위 창 안에 주소 찾기가 펼쳐져 있는지
  const [picking, setPicking] = useState(false)
  // 기준 위치 없이 굴려 빈 구멍이 열리면 범위 창을 주소 찾기를 펼친 채로 연다
  const needPlace = useCallback(() => {
    setSheetOpen(true)
    setPicking(true)
  }, [])
  const hasPlace = place.status === 'ready'
  const { ball, doorShut, result, rare, empty, waiting, cat, error, rolled, opened, doorClosed, closed, close, clearError } = useRevelation({ onNeedPlace: needPlace, hasPlace, reducedMotion })
  const headerRef = useRef<HTMLElement>(null)
  const answerRef = useRef<HTMLDivElement>(null)
  const ballRef = useRef<HTMLButtonElement>(null)
  const zoneRef = useRef<HTMLDivElement>(null)
  const signal = useSignal()
  const dark = signal === 'out'

  // 드문 계시가 떠 있는 동안 공 밖(머리글·탭·별·성운·작은곰자리)을 끈다. 꺼질 곳에 있던 초점은 공으로 옮긴다.
  useLayoutEffect(() => {
    if (!rare) return
    if (document.activeElement?.closest('.signal-fade')) ballRef.current?.focus()
    setSignal('out')
    return () => setSignal('back')
  }, [rare])
  // 화면을 떠나면 다른 화면의 탭 막대가 꺼진 채로 남지 않게 되돌린다
  useEffect(() => () => setSignal('off'), [])

  // 별자리 링크에 있던 초점은 링크가 막히기 전에 공으로 옮겨 둔다(그대로 두면 초점이 화면 밖으로 사라진다)
  const closeRevelation = useCallback(() => {
    if (answerRef.current?.contains(document.activeElement)) ballRef.current?.focus()
    close()
  }, [close])

  // 계시가 열려 있으면 머리글·별자리 링크 밖(공 포함)을 누르거나 Esc 로 닫는다.
  // 드문 계시에서는 그것들이 꺼져 있으므로 어디를 눌러도 닫는다.
  // 범위 창이 떠 있는 동안은 범위 창이 누르기와 Esc 를 맡고 범위 창을 닫을 때 공도 닫는다.
  const isOpen = ball === 'open'
  useEffect(() => {
    if (!isOpen || sheetOpen) return
    const onPress = (e: PointerEvent) => {
      const target = e.target instanceof Element ? e.target : null
      if (!rare) {
        if (target && headerRef.current?.contains(target)) return
        if (target?.closest('a') && answerRef.current?.contains(target)) return
      }
      closeRevelation()
    }
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') closeRevelation()
    }
    document.addEventListener('pointerdown', onPress)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPress)
      document.removeEventListener('keydown', onKey)
    }
  }, [isOpen, sheetOpen, rare, closeRevelation])

  const updateOptions = (next: Partial<PickOptions>) => {
    const merged = { ...options, ...next }
    setOptions(merged)
    saveOptions(merged)
    clearError()
  }

  // 종류는 칩 순서대로 보낸다. 마지막 하나는 끄지 않고 안내만 한다.
  const toggleGroup = (group: FoodGroup) => {
    const on = options.groups.includes(group)
    if (on && options.groups.length === 1) {
      setNeedOneGroup(true)
      return
    }
    setNeedOneGroup(false)
    const next = on ? options.groups.filter((value) => value !== group) : [...options.groups, group]
    updateOptions({ groups: FOOD_GROUPS.map(({ value }) => value).filter((value) => next.includes(value)) })
  }

  const onRolled = () => rolled({ place: place.status === 'ready' ? place.place : null, ...options })
  // 범위 창 맨 위 기준 위치 줄에 쓴다
  const placeLabel = place.status === 'ready' ? place.place.label : place.status === 'locating' ? '위치 확인 중…' : '아직 정하지 않았어요'
  const price = result && priceText(result)
  // 편의점처럼 가격이 "-"면 읽지 않는다
  const srText = !result ? ''
    : !result.menu ? `${result.restaurant.name}, ${NO_MENU}`
    : `${result.restaurant.name}, ${result.menu.name}${price === '-' ? '' : ` ${price}`}`

  return (
    // 넓은 화면에서는 투명한 위쪽 메뉴 줄 아래까지 밤하늘을 끌어올린다.
    // 밤하늘(성운·별)은 따로 한 겹으로 두어서 드문 계시에서 그 겹이 꺼지면 공 밖이 검게 된다.
    <div className="relative -mb-20 min-h-dvh overflow-hidden bg-black pb-24 text-text lg:-mt-[60px] lg:-mb-10 lg:pt-[60px] lg:pb-16">
      <div data-testid="night-sky" data-signal={signal} className="signal-fade pointer-events-none absolute inset-0" style={{ background: NIGHT_SKY }}>
        <StarField bright={result !== undefined} random={Math.random} reducedMotion={reducedMotion} around={wide ? WIDE_STARS : PHONE_STARS} />
      </div>

      <header ref={headerRef} data-signal={signal} inert={dark} className="signal-fade relative z-10 px-[18px] pt-4">
        <div className="flex items-center justify-between gap-3">
          <h1 className="flex items-center gap-2 font-logo text-[22px] font-bold lg:sr-only">
            <MiniBall size={26} />Called Shot
          </h1>
          <div className="flex items-center gap-1.5">
            {!wide && <NotificationBell />}
          </div>
        </div>
      </header>

      {/* 공 자리: 진행 고리·안내 궤도·열린 문이 공 밖으로 넘치므로 높이를 넉넉히 둔다 */}
      <div ref={zoneRef} className="relative flex h-[340px] items-center justify-center lg:h-[490px]">
        <OracleBall
          ref={ballRef}
          size={ballSize}
          state={ball}
          reducedMotion={reducedMotion}
          openOnFirstTurn={!hasPlace}
          onRolled={onRolled}
          onOpened={opened}
          onClosed={closed}
          onDoorClosed={doorClosed}
          onCloseRequest={closeRevelation}
          inHole={empty && !reducedMotion && <HoleGlitch ballSize={ballSize} />}
        >
          {result && (
            <HoleAnswer holeRadius={(ballSize / 2) * CAP_RATIO} menu={result.menu?.name ?? result.restaurant.name} price={price ?? ''}
                        store={result.menu ? result.restaurant.name : ''} srText={srText} />
          )}
          {rare && <HoleScramble frozen={reducedMotion} />}
          {waiting && (cat
            ? <HoleCat holeRadius={(ballSize / 2) * CAP_RATIO} />
            : <HoleWaiting holeRadius={(ballSize / 2) * CAP_RATIO} frozen={reducedMotion} />)}
        </OracleBall>
        {/* 별자리는 늘 흐리게 깔려 있고 결과 묶음 이름은 계시가 떠 있는 동안만 붙인다 */}
        <div
          ref={answerRef}
          role={result || rare || empty ? 'group' : undefined}
          aria-label={result || rare || empty ? '계시' : undefined}
          className="pointer-events-none absolute inset-0"
        >
          {/* 키보드로 굴려도 계시가 읽히도록 늘 자리를 두고 글자만 바꾼다 */}
          <p className="sr-only" aria-live="polite" data-testid="revelation-text">
            {result ? srText : rare ? '알 수 없는 계시' : empty ? '위치를 정하면 계시가 보여요' : waiting ? '계시를 받는 중' : ''}
          </p>
          <div data-signal={signal} className="signal-fade absolute inset-0" style={{ '--signal-delay': '80ms' } as React.CSSProperties}>
            <ResultConstellation
              show={result !== undefined}
              storeHref={result ? `/restaurants/${result.restaurant.id}` : '#'}
              reportHref={result && !result.menu && !isAdmin ? `/restaurants/${result.restaurant.id}/menu-submission` : undefined}
              kakaoHref={result ? kakaoMapLink(result.restaurant.name, result.restaurant.lat, result.restaurant.lng) : 'https://map.kakao.com'}
              ballSize={ballSize}
              reducedMotion={reducedMotion}
            />
          </div>
        </div>
      </div>

      {/* 범위 요약 줄 자리: 오류 문구도 여기에 둔다. 굴리기가 끝나 문이 움직이기 시작하면 문이 다시 다 닫힐 때까지 요약 줄을 숨긴다.
          줄의 빈 자리가 아래 별자리(품목 제보 별)를 가리지 않게 단추만 눌리게 한다. */}
      <div className="pointer-events-none relative z-10 px-4 text-center">
        {error && <p role="alert" className="mx-auto mb-2.5 max-w-[300px] text-sm text-bad">{error}</p>}
        <button
          type="button"
          aria-haspopup="dialog"
          onClick={() => {
            setSheetOpen(true)
            setPicking(place.status === 'needAddress')
          }}
          className="pointer-events-auto mx-auto block w-fit max-w-full rounded-md border-[1.5px] border-[rgba(200,190,255,.4)] bg-white/[.06] px-3.5 py-2 text-[13px] whitespace-nowrap text-[#e7e3ff]"
          style={{ transition: 'opacity .3s, visibility .3s', ...(ball !== 'idle' && !doorShut ? { opacity: 0, visibility: 'hidden' } : {}) }}
        >
          {/* 기준 위치는 범위 창 맨 위에서만 보이고 바꾼다 */}
          {summaryText(options)}
          <span aria-hidden="true">&nbsp;▾</span>
        </button>
      </div>

      {sheetOpen && (
        <RangeSheet
          placeLabel={placeLabel}
          picking={picking}
          onPicking={setPicking}
          picker={(
            <PlaceForm
              denied={place.status === 'needAddress'}
              canCancel
              onFound={(found) => {
                choose(found)
                setPicking(false)
              }}
              onCancel={() => setPicking(false)}
            />
          )}
          onHere={() => {
            locateHere()
            setPicking(false)
          }}
          radius={options.radius}
          groups={options.groups}
          needOneGroup={needOneGroup}
          onRadius={(radius) => updateOptions({ radius })}
          onToggleGroup={toggleGroup}
          onClose={() => {
            setSheetOpen(false)
            setPicking(false)
            setNeedOneGroup(false)
            // 위치를 묻느라 열어 둔 빈 구멍도 함께 닫는다
            if (empty) close()
          }}
        />
      )}
      {/* 범위 창 위에 떠야 하므로 범위 창 뒤에 그린다. 회원 정보를 받는 중에는 동의한 회원일 수 있어 띄우지 않는다 */}
      {place.status === 'needConsent' && !authLoading && <LocationConsentDialog onAgree={agreeLocation} onDecline={declineLocation} />}

      {/* 해독 실패 화면 위 효과: 화면 전체에 고정되어 덮고 찢어질 때 공 자리를 흔든다. 움직임 줄이기 설정이면 두지 않는다. */}
      {rare && !reducedMotion && <SignalLoss shakeRef={zoneRef} />}
      {/* 화면을 늘리지 않도록 아래 빈 자리(탭 줄 위)에 겹쳐 둔다 */}
      <LegalFooter className="absolute inset-x-0 bottom-[calc(4.25rem+env(safe-area-inset-bottom))] z-10 px-4 lg:bottom-4" />
    </div>
  )
}
