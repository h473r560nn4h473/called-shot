import { useEffect, useImperativeHandle, useLayoutEffect, useRef, useState, type KeyboardEvent, type PointerEvent, type ReactNode, type Ref, type RefObject } from 'react'
import HintOrbit from '@/components/oracleBall/HintOrbit'
import { BASE_SIZE, canvasBox, createPainter } from '@/components/oracleBall/ballCanvas'
import { createBallMotion, holeOpacity, type BallFrame, type BallMotion, type BallMotionHooks } from '@/components/oracleBall/ballMotion'
import { HOLE_BACKGROUND, HOLE_RIM } from '@/lib/ball/door'
import { CAP_RATIO } from '@/lib/ball/sphere'
import { loadJson, saveJson } from '@/lib/storage'

/** 굴리기 안내를 이미 본 적이 있는지 기억하는 브라우저 저장 키. */
export const ROLLED_KEY = 'called-shot:rolled'

/** 문 상태. 부모가 정한다. 굴리기가 끝나면(onRolled) opening 이고 다 열리면(onOpened) open 이다. 닫을 때는 closing 이고 다 닫히면(onClosed) idle 이다. */
export type OracleBallState = 'idle' | 'opening' | 'open' | 'closing'

export type OracleBallProps = {
  size: 238 | 340
  state: OracleBallState
  reducedMotion: boolean
  /** 두 바퀴를 기다리지 않고 끌기를 시작하면 바로 정면으로 돌아와 열지(기준 위치가 없을 때). 진행 고리는 보이지 않는다. */
  openOnFirstTurn?: boolean
  /** 두 바퀴를 채우고 흰 칠이 정면으로 돌아온 뒤 한 번. */
  onRolled: () => void
  /** 문 열기 움직임이 끝났을 때. */
  onOpened: () => void
  /** 문이 다 닫히고 공이 쉬는 자세로 돌아왔을 때. 이때부터 다시 굴릴 수 있다. */
  onClosed: () => void
  /** 문이 다 닫혔을 때(쉬는 자세로 돌아가기 전). */
  onDoorClosed?: () => void
  /** 열린 공을 눌렀을 때(열린 동안 한 번). */
  onCloseRequest: () => void
  /** 구멍 위에 겹쳐 보일 내용. */
  children?: ReactNode
  /** 구멍 바탕 안에 둘 것(열린 문과 경첩 아래에 깔린다). */
  inHole?: ReactNode
  /** 공 단추. 부모가 초점을 공으로 옮길 때 쓴다. */
  ref?: Ref<HTMLButtonElement>
}

/** 진행 고리 둘레(반지름 138 원). */
const RING_LENGTH = 867
/** 꿈틀 움직임 길이(ms). */
const NUDGE_MS = 450

type BallRefs = {
  ball: RefObject<HTMLButtonElement | null>
  ring: RefObject<SVGSVGElement | null>
  hole: RefObject<HTMLSpanElement | null>
  painter: RefObject<((frame: BallFrame) => void) | null>
  latest: RefObject<Pick<OracleBallProps, 'size' | 'reducedMotion' | 'openOnFirstTurn' | 'onRolled' | 'onOpened' | 'onClosed' | 'onDoorClosed'>>
}

/** 움직임이 화면에 닿는 곳: 캔버스 그리기·구멍 보이기·진행 고리·커서와 글자 선택 막기·꿈틀·부모에게 알리기. */
function ballHooks(refs: BallRefs): BallMotionHooks & { stopNudge(): void } {
  let ringShown = false
  let bodySelect = ''
  let selectLocked = false
  let nudgeTimer: ReturnType<typeof setTimeout> | undefined
  return {
    radius: () => refs.latest.current.size / 2,
    paint(frame) {
      refs.painter.current?.(frame)
      // 구멍은 문이 그려질 때만 보인다(닫힌 공의 흰 칠은 기울어지면 구멍을 덮지 못한다). 흐려지는 전환에서는 함께 흐려진다.
      const hole = refs.hole.current
      if (hole) {
        const shown = holeOpacity(frame)
        hole.style.opacity = String(shown)
        hole.style.visibility = shown > 0 ? 'visible' : 'hidden'
      }
      // 감추는 동안에는 고리를 그대로 두어 비워지는 모습 없이 사라지게 한다
      if (!ringShown) return
      refs.ring.current?.querySelectorAll<SVGCircleElement>('[data-progress]').forEach((c) => {
        c.style.strokeDashoffset = String(RING_LENGTH * (1 - frame.progress))
      })
    },
    ring(show) {
      ringShown = show
      if (refs.ring.current) refs.ring.current.style.opacity = show ? '1' : '0'
    },
    dragging(on) {
      if (refs.ball.current) refs.ball.current.style.cursor = on ? 'grabbing' : 'grab'
      // 끄는 동안 화면 글자가 선택되지 않게 한다. 원래 값은 처음 막을 때 한 번만 기억한다.
      if (on === selectLocked) return
      selectLocked = on
      if (on) {
        bodySelect = document.body.style.userSelect
        document.body.style.userSelect = 'none'
      }
      else document.body.style.userSelect = bodySelect
    },
    nudge() {
      const el = refs.ball.current
      if (!el) return
      // 꿈틀 중에 또 누르면 처음부터 다시 꿈틀하도록 클래스를 뗐다 붙인다
      el.classList.remove('nudge')
      void el.offsetWidth
      el.classList.add('nudge')
      clearTimeout(nudgeTimer)
      nudgeTimer = setTimeout(() => el.classList.remove('nudge'), NUDGE_MS)
    },
    calm: () => refs.latest.current.reducedMotion,
    quick: () => refs.latest.current.openOnFirstTurn === true,
    rolled: () => refs.latest.current.onRolled(),
    opened: () => refs.latest.current.onOpened(),
    doorClosed: () => refs.latest.current.onDoorClosed?.(),
    closed: () => refs.latest.current.onClosed(),
    stopNudge: () => clearTimeout(nudgeTimer),
  }
}

/**
 * 끌어서 굴리는 검은 공. 두 바퀴를 굴리면 흰 칠이 정면으로 돌아오고 부모가 state 로 문을 열고 닫는다.
 * 몸통은 CSS 그라데이션으로 그리고 흰 칠과 문은 캔버스 하나로 그린다(CSS 3D 는 쓰지 않는다).
 * 차지하는 자리는 공 지름만큼의 정사각형이고 진행 고리·안내 궤도·열린 문은 그 밖으로 넘쳐 보인다.
 */
export default function OracleBall({ size, state, reducedMotion, openOnFirstTurn, onRolled, onOpened, onClosed, onDoorClosed, onCloseRequest, children, inHole, ref }: OracleBallProps) {
  const ballRef = useRef<HTMLButtonElement>(null)
  useImperativeHandle(ref, () => ballRef.current as HTMLButtonElement, [])
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const ringRef = useRef<SVGSVGElement>(null)
  const holeRef = useRef<HTMLSpanElement>(null)
  const painterRef = useRef<((frame: BallFrame) => void) | null>(null)
  const closeAsked = useRef(false)
  const latest = useRef({ size, reducedMotion, openOnFirstTurn, onRolled, onOpened, onClosed, onDoorClosed })
  useLayoutEffect(() => {
    latest.current = { size, reducedMotion, openOnFirstTurn, onRolled, onOpened, onClosed, onDoorClosed }
  })

  const motionRef = useRef<BallMotion | null>(null)

  // 움직임은 화면에 붙은 뒤에 만들고 떨어질 때 남은 프레임을 거둔다
  useEffect(() => {
    const hooks = ballHooks({ ball: ballRef, ring: ringRef, hole: holeRef, painter: painterRef, latest })
    const motion = createBallMotion(hooks)
    motionRef.current = motion
    return () => {
      motion.dispose()
      motionRef.current = null
      hooks.stopNudge()
    }
  }, [])

  useEffect(() => {
    if (canvasRef.current) painterRef.current = createPainter(canvasRef.current, size)
    motionRef.current?.redraw()
  }, [size])

  useEffect(() => {
    const motion = motionRef.current
    closeAsked.current = false
    if (!motion) return
    if (state === 'opening') motion.open()
    else if (state === 'closing') motion.close()
    else if (state === 'open') motion.showOpen()
    else motion.reset()
  }, [state])

  const [hintAtStart] = useState(() => loadJson<boolean>(ROLLED_KEY) !== true)
  const [hintGone, setHintGone] = useState(false)
  function hideHint() {
    if (hintGone) return
    setHintGone(true)
    saveJson(ROLLED_KEY, true)
  }

  function requestClose() {
    if (closeAsked.current) return
    closeAsked.current = true
    onCloseRequest()
  }

  function onPointerDown(e: PointerEvent<HTMLButtonElement>) {
    // 마우스는 왼쪽 단추만 받는다(오른쪽 단추는 손 떼기가 메뉴에 묻혀 오지 않을 수 있다)
    if (e.pointerType === 'mouse' && e.button !== 0) return
    e.preventDefault()
    if (state === 'open') {
      requestClose()
      return
    }
    // 문이 움직이는 동안은 받지 않는다(지금 움직임을 끝까지 마친다)
    if (state !== 'idle' || !motionRef.current?.press(e.clientX, e.clientY, e.pointerId)) return
    try {
      e.currentTarget.setPointerCapture(e.pointerId)
    }
    catch {
      // 붙잡지 못해도 공 위에서는 끌 수 있다
    }
    hideHint()
  }

  function onKeyDown(e: KeyboardEvent<HTMLButtonElement>) {
    if (state === 'open' && e.key === 'Escape') {
      requestClose()
      return
    }
    if (e.key !== 'Enter' && e.key !== ' ') return
    e.preventDefault()
    if (state === 'open') requestClose()
    else if (state === 'idle' && motionRef.current?.autoRoll()) hideHint()
  }

  const s = size / BASE_SIZE, ring = 318 * s, hole = size * CAP_RATIO, cv = canvasBox(size)
  const px = (n: number) => `${n * s}px`
  const hintHidden = hintGone || state !== 'idle'

  return (
    <div className="relative shrink-0 select-none" style={{ width: size, height: size }}>
      <svg
        ref={ringRef}
        aria-hidden="true"
        viewBox="0 0 300 300"
        className="pointer-events-none absolute top-1/2 left-1/2 transition-opacity duration-300"
        style={{ width: ring, height: ring, margin: -ring / 2, zIndex: 1, rotate: '-90deg', opacity: 0 }}
      >
        <circle cx={150} cy={150} r={138} fill="none" stroke="rgba(180,160,255,.18)" strokeWidth={3} />
        <circle data-progress="" cx={150} cy={150} r={138} fill="none" stroke="rgba(168,139,255,.28)" strokeWidth={9} strokeLinecap="round" strokeDasharray={RING_LENGTH} strokeDashoffset={RING_LENGTH} />
        <circle data-progress="" cx={150} cy={150} r={138} fill="none" stroke="#c4b0ff" strokeWidth={3} strokeLinecap="round" strokeDasharray={RING_LENGTH} strokeDashoffset={RING_LENGTH} />
      </svg>
      {hintAtStart && <HintOrbit size={size} side="back" hidden={hintHidden} calm={reducedMotion} />}
      <button
        ref={ballRef}
        type="button"
        aria-label={state === 'open' ? '계시 닫기' : '공 굴리기'}
        className="oracle-ball absolute inset-0 block touch-none rounded-full border-0 p-0 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-violet"
        style={{
          zIndex: 2,
          cursor: state === 'open' ? 'pointer' : 'grab',
          background: 'radial-gradient(circle at 34% 26%, #55556a 0%, #1d1d29 22%, #08080d 58%, #000 100%)',
          boxShadow: `0 ${px(16)} ${px(34)} rgba(0,0,0,.7), 0 0 ${px(46)} rgba(130,100,255,.32), inset ${px(-9)} ${px(-14)} ${px(29)} rgba(0,0,0,.9)`,
        }}
        onPointerDown={onPointerDown}
        onPointerMove={(e) => motionRef.current?.move(e.clientX, e.clientY, e.pointerId)}
        onPointerUp={(e) => motionRef.current?.release(e.pointerId, false)}
        onPointerCancel={(e) => motionRef.current?.release(e.pointerId, true)}
        onLostPointerCapture={(e) => motionRef.current?.release(e.pointerId, true)}
        onKeyDown={onKeyDown}
        onClick={(e) => e.preventDefault()}
      >
        {/* 문이 열리면 보이는 구멍: 가운데가 어두운 보라이고 빛은 테두리 쪽에 은은하게. 보이고 감추는 것은 그리기가 정한다. */}
        <span
          ref={holeRef}
          data-hole=""
          aria-hidden="true"
          className="absolute top-1/2 left-1/2 rounded-full"
          style={{
            width: hole,
            height: hole,
            margin: -hole / 2,
            visibility: 'hidden',
            background: HOLE_BACKGROUND,
            boxShadow: `inset 0 0 0 ${px(2)} #000, inset 0 0 0 ${px(HOLE_RIM)} #3a3a4c, inset 0 0 ${px(15)} ${px(7)} #000`,
          }}
        >
          {inHole}
        </span>
        <canvas
          ref={canvasRef}
          aria-hidden="true"
          className="pointer-events-none absolute"
          style={{ left: cv.left, top: cv.top, width: cv.width, height: cv.height, zIndex: 3 }}
        />
        <span
          className="pointer-events-none absolute top-1/2 left-1/2 grid place-items-center"
          style={{ width: hole, height: hole, margin: -hole / 2, zIndex: 4 }}
        >
          {children}
        </span>
        {/* 왼쪽 위 빛 반사 */}
        <span
          aria-hidden="true"
          className="pointer-events-none absolute rounded-full"
          style={{
            left: '22%',
            top: '11%',
            width: '30%',
            height: '17%',
            zIndex: 6,
            rotate: '-24deg',
            background: 'radial-gradient(ellipse, rgba(255,255,255,.5), transparent 70%)',
          }}
        />
      </button>
      {hintAtStart && <HintOrbit size={size} side="front" hidden={hintHidden} calm={reducedMotion} />}
    </div>
  )
}
