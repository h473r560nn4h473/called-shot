import { render as baseRender, screen } from '@testing-library/react'
import type { ReactElement } from 'react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import ResultConstellation from '@/components/ResultConstellation'

// "가게 보기"는 앱 안 이동 링크라서 라우터 안에서 그린다
const render = (ui: ReactElement) => baseRender(ui, { wrapper: MemoryRouter })

describe('ResultConstellation', () => {
  it('hiddenLinksUntilShow', () => {
    render(<ResultConstellation show={false} storeHref="/stores/1" kakaoHref="https://map.kakao.com/x" />)
    const links = screen.getAllByRole('link', { hidden: true })
    expect(links).toHaveLength(2)
    for (const a of links) {
      expect(a).toHaveAttribute('inert')
      expect(a.className).toContain('pointer-events-none')
    }
  })

  it('showGivesTwoLinks', () => {
    render(<ResultConstellation show storeHref="/stores/1" kakaoHref="https://map.kakao.com/x" />)
    const store = screen.getByRole('link', { name: '가게 보기' })
    const kakao = screen.getByRole('link', { name: '카카오맵' })
    // 가게 화면은 같은 탭에서 앱 안으로 이동한다
    expect(store).toHaveAttribute('href', '/stores/1')
    expect(store).not.toHaveAttribute('target')
    expect(kakao).toHaveAttribute('href', 'https://map.kakao.com/x')
    expect(kakao).toHaveAttribute('target', '_blank')
    expect(kakao).toHaveAttribute('rel', 'noopener noreferrer')
    expect(store).not.toHaveAttribute('inert')
    expect(kakao.textContent).toBe('카카오맵')
  })

  it('ballSizeShiftsDown', () => {
    const { rerender } = render(<ResultConstellation show storeHref="/a" kakaoHref="/b" />)
    const box = screen.getByTestId('result-constellation')
    expect(box.style.marginTop).toBe('14px')
    rerender(<ResultConstellation show storeHref="/a" kakaoHref="/b" ballSize={340} />)
    expect(box.style.marginTop).toBe('65px')
  })

  it('delaysOnlyWhenShownAndHidesAtOnce', () => {
    const { rerender } = render(<ResultConstellation show storeHref="/a" kakaoHref="/b" />)
    expect(screen.getByRole('link', { name: '카카오맵' }).style.transitionDelay).toBe('1.55s')
    // 공을 닫기 시작하면 선·별과 함께 링크도 바로 사라진다
    rerender(<ResultConstellation show={false} storeHref="/a" kakaoHref="/b" />)
    for (const name of ['가게 보기', '카카오맵']) {
      const link = screen.getByRole('link', { name, hidden: true })
      expect(link.style.transition).toBe('none')
      expect(link).toHaveAttribute('inert')
    }
  })

  it('reducedMotionShowsAtOnce', () => {
    const { container } = render(<ResultConstellation show reducedMotion storeHref="/a" kakaoHref="/b" />)
    const lines = container.querySelectorAll('path[stroke]')
    expect(lines.length).toBe(7)
    for (const line of lines) {
      expect(line.getAttribute('stroke-dashoffset')).toBe('0')
      expect((line as SVGPathElement).style.animation).toBe('')
    }
    const stars = Array.from(container.querySelectorAll<SVGGElement>('svg > g')).filter((g) => g.style.transformBox === 'fill-box')
    expect(stars).toHaveLength(7)
    for (const star of stars) {
      expect(star.style.opacity).toBe('1')
      expect(star.style.animation).toBe('')
    }
    for (const name of ['가게 보기', '카카오맵']) {
      const link = screen.getByRole('link', { name })
      expect(link.style.transition).toBe('none')
      expect(link.style.transitionDelay).toBe('')
    }
  })

  it('animatesWithoutReducedMotion', () => {
    const { container } = render(<ResultConstellation show storeHref="/a" kakaoHref="/b" />)
    const line = container.querySelector<SVGPathElement>('path[stroke]')!
    expect(line.style.animation).toContain('constDraw')
    expect(line.getAttribute('stroke-dashoffset')).not.toBe('0')
  })

  it('reducedMotionStaysDimUntilShow', () => {
    const { container } = render(<ResultConstellation show={false} reducedMotion storeHref="/a" kakaoHref="/b" />)
    const line = container.querySelector<SVGPathElement>('path[stroke]')!
    expect(line.getAttribute('stroke-dashoffset')).not.toBe('0')
  })
})
