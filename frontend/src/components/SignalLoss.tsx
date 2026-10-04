import { useEffect, useRef, type RefObject } from 'react'
import { BURST, GLITCH_COLORS, burstGap, burstLength, noisePainter } from '@/lib/signalLoss'

type Props = {
  /** 화면이 찢어질 때 좌우로 흔들고 색을 비틀 곳(공 자리) */
  shakeRef: RefObject<HTMLElement | null>
  /** 0 이상 1 미만 난수(시험에서 고정 값으로 바꾼다) */
  random?: () => number
}

/** 노이즈를 새로 그리는 간격과 깨진 색 블록이 생기는 간격(ms) */
const NOISE_MS = 70
const BLOCK_MS = 800
/** 노이즈 한 칸의 크기(px)와 캔버스 최대 크기: 작은 캔버스를 화면 크기로 늘려 그려 휴대폰에서도 가볍게 */
const NOISE_CELL = 3
const NOISE_MAX_COLS = 400
const NOISE_MAX_ROWS = 300

type Timer = ReturnType<typeof setTimeout>

/**
 * 드문 계시 화면 위에 덮는 TV 신호 끊김 효과: 잔 노이즈·주사선·깨진 색 블록·이따금 찢어지는 가로 띠와 흔들림.
 * 글자는 넣지 않고 누르기를 가로채지 않는다. 화면에 있는 동안만 타이머가 돌고 떨어질 때 모두 거둔다.
 */
export default function SignalLoss({ shakeRef, random = Math.random }: Props) {
  const noiseRef = useRef<HTMLCanvasElement>(null)
  const tearsRef = useRef<HTMLDivElement>(null)
  const blocksRef = useRef<HTMLDivElement>(null)
  // 처음 받은 난수만 쓴다(효과 도중에 바뀌지 않게)
  const randomRef = useRef(random)

  useEffect(() => {
    const rnd = randomRef.current
    const zone = shakeRef.current
    const tears = tearsRef.current
    const blocks = blocksRef.current
    const canvas = noiseRef.current
    if (!tears || !blocks || !canvas) return
    const timers = new Set<Timer>()
    const intervals: Timer[] = []
    const later = (fn: () => void, ms: number) => {
      const id = setTimeout(() => {
        timers.delete(id)
        fn()
      }, ms)
      timers.add(id)
      return id
    }
    const pick = (n: number) => Math.floor(rnd() * n)

    // ---- 잔 노이즈 ----
    const cols = Math.max(1, Math.min(NOISE_MAX_COLS, Math.ceil(window.innerWidth / NOISE_CELL)))
    const rows = Math.max(1, Math.min(NOISE_MAX_ROWS, Math.ceil(window.innerHeight / NOISE_CELL)))
    const drawNoise = noisePainter(canvas, cols, rows, rnd)
    drawNoise()
    intervals.push(setInterval(drawNoise, NOISE_MS))

    // ---- 깨진 색 블록: 한 번에 1~3개가 0.3~1.2초 머문다 ----
    const spawnBlock = () => {
      const b = document.createElement('i')
      b.dataset.block = ''
      b.className = 'signal-block'
      const w = 10 + rnd() * 70
      const h = 3 + rnd() * 12
      b.style.width = `${w.toFixed(0)}px`
      b.style.height = `${h.toFixed(0)}px`
      b.style.left = `calc((100% - ${w.toFixed(0)}px) * ${rnd().toFixed(3)})`
      b.style.top = `calc((100% - ${h.toFixed(0)}px) * ${rnd().toFixed(3)})`
      b.style.background = GLITCH_COLORS[pick(GLITCH_COLORS.length)]
      blocks.appendChild(b)
      later(() => b.remove(), 300 + rnd() * 900)
    }
    intervals.push(setInterval(() => {
      for (let k = pick(3); k >= 0; k--) spawnBlock()
    }, BLOCK_MS))

    // ---- 찢김: 가로 띠 몇 개(색이 틀어짐)·좌우 흔들림·순간 색상 뒤틀림 ----
    const settle = () => {
      tears.replaceChildren()
      if (zone) {
        zone.style.transform = ''
        zone.style.filter = ''
      }
    }
    let tickTimer: Timer | undefined
    const tick = () => {
      tears.replaceChildren()
      for (let k = 2 + pick(3); k > 0; k--) {
        const band = document.createElement('i')
        band.dataset.tear = ''
        band.className = 'signal-tear'
        band.style.top = `${(rnd() * 100).toFixed(1)}%`
        band.style.height = `${(2 + rnd() * 22).toFixed(0)}px`
        band.style.transform = `translateX(${((rnd() - 0.5) * 16).toFixed(0)}px)`
        tears.appendChild(band)
      }
      if (zone) {
        zone.style.transform = `translateX(${((rnd() - 0.5) * 10).toFixed(1)}px)`
        zone.style.filter = rnd() < 0.5 ? '' : `hue-rotate(${pick(200) - 100}deg)`
      }
      tickTimer = later(tick, 50 + rnd() * 40)
    }
    const burst = () => {
      const length = burstLength(rnd)
      tick()
      later(() => {
        if (tickTimer !== undefined) {
          clearTimeout(tickTimer)
          timers.delete(tickTimer)
        }
        settle()
        later(burst, burstGap(rnd))
      }, length)
    }
    later(burst, BURST.firstDelay)

    return () => {
      timers.forEach((id) => clearTimeout(id))
      intervals.forEach((id) => clearInterval(id))
      settle()
      blocks.replaceChildren()
    }
  }, [shakeRef])

  return (
    <div aria-hidden="true" data-testid="signal-loss" className="pointer-events-none fixed inset-0 z-30 overflow-hidden">
      <canvas ref={noiseRef} className="signal-noise absolute inset-0 h-full w-full" />
      <div className="signal-scan absolute inset-0" />
      <div ref={tearsRef} className="absolute inset-0" />
      <div ref={blocksRef} className="absolute inset-0" />
    </div>
  )
}
