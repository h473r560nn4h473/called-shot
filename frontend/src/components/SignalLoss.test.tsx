import { act, render, screen } from '@testing-library/react'
import { createRef } from 'react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import SignalLoss from '@/components/SignalLoss'

beforeEach(() => {
  vi.useFakeTimers()
})

afterEach(() => {
  vi.useRealTimers()
})

function setup(random: () => number = () => 0.5) {
  const zone = document.createElement('div')
  document.body.appendChild(zone)
  const ref = createRef<HTMLElement>()
  ;(ref as { current: HTMLElement | null }).current = zone
  const view = render(<SignalLoss shakeRef={ref} random={random} />)
  return { zone, view, overlay: () => screen.getByTestId('signal-loss') }
}

function tears() {
  return screen.getByTestId('signal-loss').querySelectorAll('[data-tear]')
}

function blocks() {
  return screen.getByTestId('signal-loss').querySelectorAll('[data-block]')
}

test('overlayCoversScreenWithoutTakingPresses', () => {
  const { overlay } = setup()
  expect(overlay()).toHaveAttribute('aria-hidden', 'true')
  expect(overlay().className).toContain('fixed')
  expect(overlay().className).toContain('inset-0')
  expect(overlay().className).toContain('pointer-events-none')
  // 노이즈는 작은 캔버스를 늘려 그린다
  const noise = overlay().querySelector('canvas')!
  expect(noise.width).toBeLessThanOrEqual(400)
  expect(noise.height).toBeLessThanOrEqual(300)
})

test('blocksComeAndGoAndNoTextEverAppears', () => {
  const { overlay } = setup()
  let seenBlocks = 0
  let seenTears = 0
  for (let t = 0; t < 8000; t += 20) {
    act(() => vi.advanceTimersByTime(20))
    seenBlocks = Math.max(seenBlocks, blocks().length)
    seenTears = Math.max(seenTears, tears().length)
    expect(overlay().textContent).toBe('')
  }
  expect(seenBlocks).toBeGreaterThan(0)
  expect(seenTears).toBeGreaterThan(0)
  // 블록은 0.3~1.2초 머물다 사라진다
  const colors = new Set(Array.from(blocks()).map((b) => (b as HTMLElement).style.background))
  colors.forEach((c) => expect(c).not.toBe(''))
})

test('burstsShakeTheBallAtMostTwicePerSecond', () => {
  // 0만 내는 난수: 가장 짧은 쉼·가장 짧은 찢김·가장 잦은 경우
  const { zone } = setup(() => 0)
  const starts: number[] = []
  let was = false
  for (let t = 0; t < 10_000; t += 10) {
    act(() => vi.advanceTimersByTime(10))
    const now = tears().length > 0
    if (now && !was) starts.push(t)
    if (now) expect(zone.style.transform).not.toBe('')
    was = now
  }
  expect(starts.length).toBeGreaterThan(3)
  const most = Math.max(...starts.map((s) => starts.filter((u) => u >= s && u < s + 1000).length))
  expect(most).toBeLessThanOrEqual(2)
})

test('burstEndsCleanly', () => {
  const { zone } = setup(() => 0)
  // 첫 찢김은 0.7초 뒤에 0.25초 동안
  act(() => vi.advanceTimersByTime(750))
  expect(tears().length).toBeGreaterThan(0)
  act(() => vi.advanceTimersByTime(300))
  expect(tears()).toHaveLength(0)
  expect(zone.style.transform).toBe('')
  expect(zone.style.filter).toBe('')
})

test('unmountClearsEveryTimerAndResetsTheBall', () => {
  const { zone, view } = setup(() => 0)
  act(() => vi.advanceTimersByTime(800))
  expect(vi.getTimerCount()).toBeGreaterThan(0)
  view.unmount()
  expect(vi.getTimerCount()).toBe(0)
  expect(zone.style.transform).toBe('')
  expect(zone.style.filter).toBe('')
})
