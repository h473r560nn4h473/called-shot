import { act, render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { BURST, burstGap, burstLength, planBursts, setSignal, useSignal } from '@/lib/signalLoss'

afterEach(() => act(() => setSignal('off')))

/** 늘 같은 수열을 내는 간단한 난수 */
function seeded(seed: number) {
  let s = seed
  return () => {
    s = (s * 1103515245 + 12345) % 2147483648
    return s / 2147483648
  }
}

/** 어느 1초 구간에서든 찢김이 몇 번 시작하는지 가장 많은 수 */
function mostPerSecond(starts: number[]) {
  return Math.max(...starts.map((t) => starts.filter((u) => u >= t && u < t + 1000).length))
}

test('burstLengthAndGapStayInSpecRange', () => {
  for (const r of [0, 0.5, 0.999999]) {
    expect(burstLength(() => r)).toBeGreaterThanOrEqual(250)
    expect(burstLength(() => r)).toBeLessThanOrEqual(600)
    expect(burstGap(() => r)).toBeGreaterThanOrEqual(600)
    expect(burstGap(() => r)).toBeLessThanOrEqual(1600)
  }
  expect(BURST.firstDelay).toBeGreaterThanOrEqual(600)
})

test('burstsNeverExceedTwoPerSecond', () => {
  for (const random of [() => 0, () => 0.999999, seeded(1), seeded(42), seeded(2026)]) {
    const plan = planBursts(random, 60_000)
    expect(plan.length).toBeGreaterThan(10)
    expect(mostPerSecond(plan.map((b) => b.start))).toBeLessThanOrEqual(2)
    // 찢김끼리 겹치지 않고 끝난 뒤 0.6초 이상 쉰다
    plan.slice(1).forEach((b, i) => expect(b.start - plan[i].end).toBeGreaterThanOrEqual(600))
  }
})

function Probe() {
  return <p data-testid="probe">{useSignal()}</p>
}

test('signalStoreNotifiesSubscribers', () => {
  render(<Probe />)
  expect(screen.getByTestId('probe')).toHaveTextContent('off')
  act(() => setSignal('out'))
  expect(screen.getByTestId('probe')).toHaveTextContent('out')
  act(() => setSignal('back'))
  expect(screen.getByTestId('probe')).toHaveTextContent('back')
})
