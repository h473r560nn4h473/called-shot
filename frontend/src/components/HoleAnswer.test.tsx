import { render } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import HoleAnswer from '@/components/HoleAnswer'

describe('HoleAnswer', () => {
  it('menuPriceStoreOrder', () => {
    const { container } = render(<HoleAnswer menu="순대국밥" price="9,000원" store="달무리 국밥" srText="달무리 국밥, 순대국밥 9,000원" />)
    const root = container.firstElementChild as HTMLElement
    expect(root).toHaveAttribute('aria-hidden', 'true')
    expect(root.textContent).toBe('순대국밥9,000원달무리 국밥')
    expect(root.textContent).not.toContain('달무리 국밥, ')
    expect(root.style.width).toBe('104px')
  })

  it('columnGrowsWithHole', () => {
    const { container } = render(<HoleAnswer holeRadius={(170 * 63) / 130} menu="순대국밥" price="9,000원" store="달무리 국밥" srText="" />)
    const root = container.firstElementChild as HTMLElement
    expect(root.style.width).toBe('148px')
    expect((root.children[1] as HTMLElement).style.maxWidth).toBe('100px')
  })
})
