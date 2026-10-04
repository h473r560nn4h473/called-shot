import { act, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import HoleGlitch from '@/components/HoleGlitch'
import { CAP_RATIO } from '@/lib/ball/sphere'

beforeEach(() => {
  vi.useFakeTimers()
})

afterEach(() => {
  vi.useRealTimers()
})

function setup(ballSize = 238, random: () => number = () => 0.3) {
  const view = render(<HoleGlitch ballSize={ballSize} random={random} />)
  return { view, root: () => screen.getByTestId('hole-glitch') }
}

function tick(ms: number) {
  act(() => vi.advanceTimersByTime(ms))
}

function shownTears() {
  return Array.from(screen.getByTestId('hole-glitch').querySelectorAll<HTMLElement>('[data-tear]')).filter((t) => t.style.opacity === '1')
}

function chunks() {
  return Array.from(screen.getByTestId('hole-glitch').querySelectorAll<HTMLElement>('[data-chunk]'))
}

test('staysInsideTheInnerCircleWithoutText', () => {
  const { root } = setup()
  const el = root()
  expect(el).toHaveAttribute('aria-hidden', 'true')
  // 구멍 테두리 고리 안쪽 원: 가장자리에서 3.5px 들인 원에 가두고 그 가장자리를 어둡게 덮는다
  expect(el.style.left).toBe('3.5px')
  expect(el.style.top).toBe('3.5px')
  expect(parseFloat(el.style.width)).toBeCloseTo(238 * CAP_RATIO - 7)
  expect(el.className).toContain('rounded-full')
  expect(el.className).toContain('overflow-hidden')
  expect(el.querySelector('[data-edge]')).not.toBeNull()
  for (let t = 0; t < 5000; t += 50) {
    tick(50)
    expect(el.textContent).toBe('')
  }
})

test('rimScalesWithTheBall', () => {
  const { root } = setup(340)
  expect(root().style.left).toBe('5px')
  const inner = 340 * CAP_RATIO - 10
  // 노이즈는 작은 캔버스를 늘려 그린다
  const canvas = root().querySelector('canvas')!
  expect(canvas.width).toBeLessThan(inner)
})

test('burstTearsBandsAndJoltsTheInnerCircle', () => {
  const { root } = setup()
  tick(490)
  expect(shownTears()).toHaveLength(0)
  expect(root().style.filter).toBe('')
  // 0.5초 뒤 첫 찢김: 띠 두 개가 자리를 옮기고 안쪽 원의 색이 틀어진다
  tick(30)
  expect(shownTears()).toHaveLength(2)
  expect(root().style.filter).toContain('hue-rotate')
  expect(shownTears()[0].style.top).not.toBe('')
  // 찢김 길이 0.15+0.3×0.2=0.21초가 지나면 띠와 색 틀어짐이 사라진다
  tick(260)
  expect(shownTears()).toHaveLength(0)
  expect(root().style.filter).toBe('')
})

test('chunksComeAndGoInsideTheCircle', () => {
  setup()
  tick(690)
  expect(chunks()).toHaveLength(0)
  tick(20)
  expect(chunks()).toHaveLength(1)
  const chunk = chunks()[0]
  expect(chunk.style.background).not.toBe('')
  // 0.2+0.3×0.6=0.38초 머물다 사라진다
  tick(360)
  expect(chunks()).toHaveLength(1)
  tick(40)
  expect(chunks()).toHaveLength(0)
})

test('unmountStopsEveryTimer', () => {
  const { view } = setup()
  tick(1000)
  expect(vi.getTimerCount()).toBeGreaterThan(0)
  view.unmount()
  expect(vi.getTimerCount()).toBe(0)
})
