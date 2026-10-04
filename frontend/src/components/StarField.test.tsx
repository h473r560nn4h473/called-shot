import { render } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import StarField from '@/components/StarField'
import { BACKGROUND, BACKGROUND_BALL_Y, placeStar } from '@/lib/constellations'

/** 같은 씨앗이면 같은 수열을 내놓는 난수 */
function seeded(seed: number) {
  let a = seed
  return () => {
    a = (a + 0x6d2b79f5) | 0
    let t = Math.imul(a ^ (a >>> 15), 1 | a)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

const TW_COUNT = 19
const total = BACKGROUND.reduce((n, c) => n + c.stars.length, 0)

describe('StarField', () => {
  it('fiveCrossStars', () => {
    expect(BACKGROUND.flatMap((c) => c.stars).filter((s) => s[3]).length).toBe(5)
    const { container } = render(<StarField bright={false} random={() => 0.9} reducedMotion={false} />)
    expect(container.querySelectorAll('[data-star] span').length).toBe(10)
  })

  it('aboutHalfTwinkle', () => {
    const { container } = render(<StarField bright={false} random={seeded(7)} reducedMotion={false} />)
    const stars = container.querySelectorAll('[data-star]')
    expect(stars.length).toBe(total)
    const tw = container.querySelectorAll('.tw')
    expect(tw.length).toBe(TW_COUNT)
    const again = render(<StarField bright={false} random={seeded(7)} reducedMotion={false} />)
    expect(again.container.querySelectorAll('.tw').length).toBe(tw.length)
  })

  it('brightSetsBrightFlag', () => {
    const { container, rerender } = render(<StarField bright={false} random={() => 0.9} reducedMotion={false} />)
    const root = container.firstElementChild as HTMLElement
    expect(root).toHaveAttribute('data-bright', 'false')
    rerender(<StarField bright random={() => 0.9} reducedMotion={false} />)
    expect(root).toHaveAttribute('data-bright', 'true')
  })

  it('dimsAtOnceWhenBrightEnds', () => {
    const { container, rerender } = render(<StarField bright random={seeded(3)} reducedMotion={false} />)
    const stars = Array.from(container.querySelectorAll<HTMLElement>('[data-star]'))
    // 밝아질 때는 별마다 다른 순간(0.2~1.6초 뒤)에
    const delays = new Set(stars.map((s) => s.style.transition))
    expect(delays.size).toBeGreaterThan(5)
    // 공이 닫히면 기다리지 않고 한꺼번에 어두워진다
    rerender(<StarField bright={false} random={seeded(3)} reducedMotion={false} />)
    stars.forEach((s) => expect(s.style.transition).toBe('--o .4s ease, box-shadow .4s ease'))
  })

  it('reducedMotionHasNoTwinkle', () => {
    const { container } = render(<StarField bright={false} random={() => 0.1} reducedMotion />)
    expect(container.querySelectorAll('.tw').length).toBe(0)
    expect(container.querySelectorAll('[style*="animation"]').length).toBe(0)
  })

  it('computesOncePerMount', () => {
    let calls = 0
    const random = () => { calls++; return 0.2 }
    const { rerender } = render(<StarField bright={false} random={random} reducedMotion={false} />)
    const after = calls
    rerender(<StarField bright random={random} reducedMotion={false} />)
    expect(calls).toBe(after)
  })
})

describe('StarField wide frame', () => {
  const firstStar = BACKGROUND[0].stars[0]

  it('phoneKeepsCoordinates', () => {
    const { container } = render(<StarField bright={false} random={() => 0.9} reducedMotion={false} />)
    const star = container.querySelector<HTMLElement>('[data-star]')!
    expect(star.style.left).toBe(`${firstStar[0]}px`)
    expect(star.style.top).toBe(`${firstStar[1]}px`)
  })

  it('wideSpreadsAroundBallCentre', () => {
    const scale = 340 / 238
    const { container } = render(<StarField bright={false} random={() => 0.9} reducedMotion={false} around={{ ballY: 346.5, scale }} />)
    const star = container.querySelector<HTMLElement>('[data-star]')!
    // 공 중심(x 160·y 247.5)에서의 거리가 배율만큼 늘고 중심은 새 공 중심으로 옮겨 간다
    expect(parseFloat(star.style.left)).toBeCloseTo(160 + (firstStar[0] - 160) * scale, 3)
    expect(parseFloat(star.style.top)).toBeCloseTo(346.5 + (firstStar[1] - BACKGROUND_BALL_Y) * scale, 3)
    // 별 크기는 그대로
    expect(star.style.width).toBe(`${firstStar[2]}px`)
  })

  it('pointAtBallCentreMovesToNewCentre', () => {
    expect(placeStar(160, BACKGROUND_BALL_Y, { ballY: 346.5, scale: 340 / 238 })).toEqual({ x: 160, y: 346.5 })
    expect(placeStar(30, 40)).toEqual({ x: 30, y: 40 })
  })
})
