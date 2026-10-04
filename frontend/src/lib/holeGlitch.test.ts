import { expect, test } from 'vitest'
import { HOLE_GLITCH, chunkGap, chunkStay, holeBurstGap, holeBurstLength, planHoleBursts } from '@/lib/holeGlitch'

test('burstAndChunkTimesStayInSpecRange', () => {
  for (const r of [0, 0.5, 0.999999]) {
    // 찢김은 0.15~0.35초이고 다음 찢김까지 0.8~2초
    expect(holeBurstLength(() => r)).toBeGreaterThanOrEqual(150)
    expect(holeBurstLength(() => r)).toBeLessThanOrEqual(350)
    expect(holeBurstGap(() => r)).toBeGreaterThanOrEqual(800)
    expect(holeBurstGap(() => r)).toBeLessThanOrEqual(2000)
    // 깨진 조각은 0.2~0.8초 머문다
    expect(chunkStay(() => r)).toBeGreaterThanOrEqual(200)
    expect(chunkStay(() => r)).toBeLessThanOrEqual(800)
    expect(chunkGap(() => r)).toBeGreaterThan(0)
  }
  // 잔 노이즈는 약 0.07초마다 바뀐다
  expect(HOLE_GLITCH.noiseMs).toBe(70)
})

test('planFollowsTheSameRuleAsTheHole', () => {
  expect(planHoleBursts(() => 0, 3000)).toEqual([
    { start: 500, end: 650 },
    { start: 1450, end: 1600 },
    { start: 2400, end: 2550 },
  ])
  const slow = planHoleBursts(() => 0.999999, 6000)
  slow.forEach((b, i) => {
    expect(b.end - b.start).toBeLessThanOrEqual(350)
    if (i > 0) expect(b.start - slow[i - 1].end).toBeLessThanOrEqual(2000)
  })
})
