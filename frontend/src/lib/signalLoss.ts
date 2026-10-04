import { useSyncExternalStore } from 'react'

/**
 * 드문 계시 화면에서 공 밖(머리글·탭·별·성운·작은곰자리)의 상태.
 * off: 평소. out: 깜빡이다 꺼짐. back: 닫힌 뒤 천천히 돌아오는 중(또는 돌아온 뒤).
 */
export type SignalState = 'off' | 'out' | 'back'

let current: SignalState = 'off'
const listeners = new Set<() => void>()

/** 계시 화면이 정한다. 탭 막대처럼 다른 곳에 있는 조각은 useSignal 로 따른다. */
export function setSignal(next: SignalState) {
  if (current === next) return
  current = next
  listeners.forEach((listener) => listener())
}

function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

export function useSignal(): SignalState {
  return useSyncExternalStore(subscribe, () => current)
}

/** 화면이 찢어지는 때(ms): 처음은 화면이 꺼진 뒤 조금 있다가 오고 그 뒤로는 끝난 때부터 쉼을 두고 다음이 온다. */
export const BURST = { firstDelay: 700, minLength: 250, maxLength: 600, minGap: 600, maxGap: 1600 }

/** 한 번 찢어지는 길이: 0.25~0.6초 */
export function burstLength(random: () => number) {
  return BURST.minLength + random() * (BURST.maxLength - BURST.minLength)
}

/** 찢김이 끝나고 다음 찢김까지 쉬는 길이: 0.6~1.6초. 가장 짧아도 시작끼리 0.85초 떨어져 1초에 두 번을 넘지 않는다. */
export function burstGap(random: () => number) {
  return BURST.minGap + random() * (BURST.maxGap - BURST.minGap)
}

/** totalMs 동안의 찢김 시간표. 화면과 같은 규칙(처음 기다림 → 길이 → 쉼)으로 만든다. */
export function planBursts(random: () => number, totalMs: number): Array<{ start: number; end: number }> {
  const out: Array<{ start: number; end: number }> = []
  let t = BURST.firstDelay
  while (t < totalMs) {
    const end = t + burstLength(random)
    out.push({ start: t, end })
    t = end + burstGap(random)
  }
  return out
}

/** 깨진 색 조각에 쓰는 색: 분홍·초록·파랑·검정·흰색 */
export const GLITCH_COLORS = ['#ff2e88', '#2effa8', '#3a6bff', '#000', '#f4efff']

/**
 * 캔버스에 잔 노이즈를 그리는 함수를 만든다. 회색 점을 반쯤만 찍고 픽셀마다 빠른 난수(xorshift)를 쓴다.
 * 그릴 수 없는 캔버스면 아무것도 하지 않는다.
 */
export function noisePainter(canvas: HTMLCanvasElement, cols: number, rows: number, random: () => number): () => void {
  canvas.width = cols
  canvas.height = rows
  const ctx = canvas.getContext('2d')
  const image = ctx?.createImageData(cols, rows)
  let seed = Math.floor(random() * 0xffffffff) | 1
  return () => {
    if (!ctx || !image) return
    const px = new Uint32Array(image.data.buffer)
    for (let i = 0; i < px.length; i++) {
      seed ^= seed << 13
      seed ^= seed >>> 17
      seed ^= seed << 5
      const v = seed & 255
      px[i] = seed & 256 ? (0xff000000 | (v << 16) | (v << 8) | v) >>> 0 : 0
    }
    ctx.putImageData(image, 0, 0)
  }
}
