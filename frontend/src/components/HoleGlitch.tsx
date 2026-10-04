import { useEffect, useRef } from 'react'
import { BASE_SIZE } from '@/components/oracleBall/ballCanvas'
import { HOLE_BACKGROUND, HOLE_RIM } from '@/lib/ball/door'
import { CAP_RATIO } from '@/lib/ball/sphere'
import { HOLE_GLITCH, burstStep, chunkGap, chunkStay, holeBurstGap, holeBurstLength } from '@/lib/holeGlitch'
import { GLITCH_COLORS, noisePainter } from '@/lib/signalLoss'

type Props = {
  /** 공 지름(px). 구멍과 테두리 고리 크기를 여기서 잰다. */
  ballSize: number
  /** 0 이상 1 미만 난수(시험에서 고정 값으로 바꾼다) */
  random?: () => number
}

/** 노이즈 한 칸 크기(px): 작은 캔버스를 구멍 크기로 늘려 그린다 */
const NOISE_CELL = 2
/** 찢어질 때 자리를 옮기는 가로 띠 수 */
const TEARS = [0, 1]
/** 띠 안의 구멍 그림을 틀어 보이는 색 */
const TEAR_FILTER = 'hue-rotate(140deg) saturate(2.5) brightness(1.3)'

type Timer = ReturnType<typeof setTimeout>

/**
 * 기준 위치 없이 열린 빈 구멍 속 오류 효과: 잔 노이즈·주사선·이따금 찢어지는 가로 띠와 색 틀어짐·깨진 색 조각.
 * 모두 구멍 테두리 고리 안쪽 원(가장자리에서 고리 두께만큼 들인 원)에 가두고 그 원의 가장자리는 어둡게 덮어
 * 테두리를 침범하지 않는다. 글자는 넣지 않는다. 화면에 있는 동안만 타이머가 돌고 떨어질 때 모두 거둔다.
 */
export default function HoleGlitch({ ballSize, random = Math.random }: Props) {
  const rootRef = useRef<HTMLDivElement>(null)
  const noiseRef = useRef<HTMLCanvasElement>(null)
  const tearsRef = useRef<HTMLDivElement>(null)
  const chunksRef = useRef<HTMLDivElement>(null)
  // 처음 받은 난수만 쓴다(효과 도중에 바뀌지 않게)
  const randomRef = useRef(random)
  const s = ballSize / BASE_SIZE
  const hole = ballSize * CAP_RATIO
  const rim = (HOLE_RIM * ballSize) / BASE_SIZE
  const inner = hole - 2 * rim
  // 안쪽 원과 띠에 구멍 바탕을 같은 자리로 깔아서 색이 틀어지지 않을 때는 구멍과 이음매 없이 보이게 한다
  const holeLook = { background: HOLE_BACKGROUND, backgroundSize: `${hole}px ${hole}px`, backgroundPosition: `${-rim}px ${-rim}px` }

  useEffect(() => {
    const rnd = randomRef.current
    const root = rootRef.current, canvas = noiseRef.current, tearBox = tearsRef.current, chunkBox = chunksRef.current
    if (!root || !canvas || !tearBox || !chunkBox) return
    const tears = Array.from(tearBox.querySelectorAll<HTMLElement>('[data-tear]'))
    const timers = new Set<Timer>()
    const later = (fn: () => void, ms: number) => {
      const id = setTimeout(() => {
        timers.delete(id)
        fn()
      }, ms)
      timers.add(id)
      return id
    }

    // ---- 잔 노이즈 ----
    const cells = Math.max(1, Math.ceil(inner / NOISE_CELL))
    const drawNoise = noisePainter(canvas, cells, cells, rnd)
    drawNoise()
    const noise = setInterval(drawNoise, HOLE_GLITCH.noiseMs)

    // ---- 찢김: 띠 두 개가 자리를 옮기고 안쪽 원의 색이 순간 틀어진다(테두리 색은 그대로) ----
    let stepTimer: Timer | undefined
    const step = () => {
      for (const band of tears) {
        const top = 5 + rnd() * 85
        band.style.top = `${top.toFixed(1)}%`
        band.style.height = `${((2 + rnd() * 10) * s).toFixed(1)}px`
        band.style.opacity = rnd() < 0.8 ? '1' : '0'
        // 띠 안의 구멍 그림을 제자리에 맞춘 뒤 옆으로 민다
        const copy = band.firstElementChild as HTMLElement | null
        if (copy) {
          copy.style.top = `${(-(top / 100) * inner).toFixed(1)}px`
          copy.style.transform = `translateX(${((rnd() - 0.5) * 10 * s).toFixed(1)}px)`
        }
      }
      const hue = rnd() < 0.5 ? 0 : Math.floor(rnd() * 220 - 110)
      root.style.filter = `hue-rotate(${hue}deg) saturate(1.6)`
      stepTimer = later(step, burstStep(rnd))
    }
    const settle = () => {
      tears.forEach((band) => (band.style.opacity = '0'))
      root.style.filter = ''
    }
    const burst = () => {
      step()
      later(() => {
        if (stepTimer !== undefined) {
          clearTimeout(stepTimer)
          timers.delete(stepTimer)
        }
        settle()
        later(burst, holeBurstGap(rnd))
      }, holeBurstLength(rnd))
    }
    later(burst, HOLE_GLITCH.firstBurst)

    // ---- 깨진 색 조각: 안쪽 원 가운데 쪽에 하나씩 나타났다 사라진다 ----
    const spawn = () => {
      const chunk = document.createElement('i')
      chunk.dataset.chunk = ''
      const w = (6 + rnd() * 34) * s
      const h = (2 + rnd() * 7) * s
      chunk.style.cssText = 'position:absolute;display:block;opacity:.8'
      chunk.style.width = `${w.toFixed(0)}px`
      chunk.style.height = `${h.toFixed(0)}px`
      chunk.style.left = `${(inner * 0.1 + rnd() * Math.max(0, inner * 0.8 - w)).toFixed(0)}px`
      chunk.style.top = `${(inner * 0.12 + rnd() * Math.max(0, inner * 0.76 - h)).toFixed(0)}px`
      chunk.style.background = GLITCH_COLORS[Math.floor(rnd() * GLITCH_COLORS.length)]
      chunkBox.appendChild(chunk)
      later(() => chunk.remove(), chunkStay(rnd))
      later(spawn, chunkGap(rnd))
    }
    later(spawn, HOLE_GLITCH.firstChunk)

    return () => {
      timers.forEach((id) => clearTimeout(id))
      clearInterval(noise)
      settle()
      chunkBox.replaceChildren()
    }
  }, [inner, s])

  return (
    <div
      ref={rootRef}
      aria-hidden="true"
      data-testid="hole-glitch"
      className="hole-glitch pointer-events-none absolute isolate overflow-hidden rounded-full"
      style={{ left: rim, top: rim, width: inner, height: inner, ...holeLook }}
    >
      <div ref={tearsRef}>
        {TEARS.map((i) => (
          <div key={i} data-tear="" className="hole-tear absolute right-0 left-0 overflow-hidden" style={{ opacity: 0 }}>
            <div className="absolute left-0" style={{ width: inner, height: inner, filter: TEAR_FILTER, ...holeLook }} />
          </div>
        ))}
      </div>
      <canvas ref={noiseRef} className="hole-noise absolute inset-0 h-full w-full" />
      <div className="hole-scan absolute inset-0" />
      <div ref={chunksRef} className="absolute inset-0" />
      {/* 안쪽 원 가장자리를 구멍처럼 어둡게 덮는다 */}
      <div data-edge="" className="absolute inset-0 rounded-full" style={{ boxShadow: `inset 0 0 ${12 * s}px ${6 * s}px #000` }} />
    </div>
  )
}
