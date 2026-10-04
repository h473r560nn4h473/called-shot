import { expect, test } from 'vitest'
import { bezier } from '@/lib/ease'

test('matchesCssEndpointsAndOvershoot', () => {
  expect(bezier(0.45, 0, 0.2, 1.12, 0)).toBe(0)
  expect(bezier(0.45, 0, 0.2, 1.12, 1)).toBe(1)
  // 문이 열릴 때는 끝에서 살짝 지나쳤다 돌아온다
  let max = 0
  for (let i = 0; i <= 1000; i++) max = Math.max(max, bezier(0.45, 0, 0.2, 1.12, i / 1000))
  expect(max).toBeGreaterThan(1.005)
  expect(max).toBeLessThan(1.012)
})

test('closingCurveStaysWithinZeroAndOne', () => {
  for (let i = 0; i <= 100; i++) {
    const y = bezier(0.4, 0, 0.2, 1, i / 100)
    expect(y).toBeGreaterThanOrEqual(0)
    expect(y).toBeLessThanOrEqual(1)
  }
  // CSS ease-in-out 계열이라 가운데에서는 절반을 넘는다
  expect(bezier(0.4, 0, 0.2, 1, 0.5)).toBeGreaterThan(0.5)
})
