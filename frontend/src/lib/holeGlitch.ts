/**
 * 기준 위치 없이 굴렸을 때 빈 구멍 안에서 도는 오류 효과의 시간(ms).
 * 찢김은 시작 뒤 조금 있다가 처음 오고 그 뒤로는 끝난 때부터 쉼을 두고 다음이 온다. 깨진 조각도 같은 식이다.
 */
export const HOLE_GLITCH = {
  /** 잔 노이즈를 새로 그리는 간격 */
  noiseMs: 70,
  firstBurst: 500,
  minBurst: 150,
  maxBurst: 350,
  minGap: 800,
  maxGap: 2000,
  /** 찢기는 동안 띠 자리를 바꾸는 간격 */
  minStep: 50,
  maxStep: 90,
  firstChunk: 700,
  minChunkStay: 200,
  maxChunkStay: 800,
  minChunkGap: 500,
  maxChunkGap: 1400,
}

function between(random: () => number, min: number, max: number) {
  return min + random() * (max - min)
}

/** 한 번 찢기는 길이: 0.15~0.35초 */
export function holeBurstLength(random: () => number) {
  return between(random, HOLE_GLITCH.minBurst, HOLE_GLITCH.maxBurst)
}

/** 찢김이 끝나고 다음 찢김까지: 0.8~2초 */
export function holeBurstGap(random: () => number) {
  return between(random, HOLE_GLITCH.minGap, HOLE_GLITCH.maxGap)
}

/** 찢기는 동안 띠가 한 자리에 머무는 길이 */
export function burstStep(random: () => number) {
  return between(random, HOLE_GLITCH.minStep, HOLE_GLITCH.maxStep)
}

/** 깨진 조각 하나가 머무는 길이: 0.2~0.8초 */
export function chunkStay(random: () => number) {
  return between(random, HOLE_GLITCH.minChunkStay, HOLE_GLITCH.maxChunkStay)
}

/** 다음 깨진 조각이 나타날 때까지 */
export function chunkGap(random: () => number) {
  return between(random, HOLE_GLITCH.minChunkGap, HOLE_GLITCH.maxChunkGap)
}

/** totalMs 동안의 찢김 시간표. 구멍과 같은 규칙(처음 기다림 → 길이 → 쉼)으로 만든다. */
export function planHoleBursts(random: () => number, totalMs: number): Array<{ start: number; end: number }> {
  const out: Array<{ start: number; end: number }> = []
  let t = HOLE_GLITCH.firstBurst
  while (t < totalMs) {
    const end = t + holeBurstLength(random)
    out.push({ start: t, end })
    t = end + holeBurstGap(random)
  }
  return out
}
