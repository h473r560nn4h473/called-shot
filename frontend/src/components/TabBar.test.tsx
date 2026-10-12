import { screen, within } from '@testing-library/react'
import { expect, test, vi } from 'vitest'
import { tokenStore } from '@/auth/token'
import { logIn } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/notification')
vi.mock('@/api/me', () => ({ fetchMe: vi.fn(() => new Promise(() => {})) }))

test('labelsAreRevelationShopBoardMe', () => {
  renderRoute('/board')

  const nav = screen.getByRole('navigation', { name: '주요 메뉴' })
  const names = within(nav).getAllByRole('link').map((a) => a.textContent?.replace(/[∞☰◔]/g, '').trim())
  expect(names.filter((name) => name !== 'Called Shot')).toEqual(['계시', '교신', '점등'])
  expect(nav).not.toHaveTextContent('뽑기')
})

function forceWide() {
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('min-width'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  return () => { window.matchMedia = original }
}

test('넓은 화면의 점등 자리는 메뉴 줄을 가득 채우지 않는다', () => {
  renderRoute('/')

  const lightUp = within(screen.getByRole('navigation', { name: '주요 메뉴' })).getByRole('link', { name: '점등' })
  expect(lightUp.className).toMatch(/(^|\s)lg:w-auto(\s|$)/)
})

test('wideNavIsTopBarAndTransparentOnRevelation', () => {
  const restore = forceWide()
  logIn()
  try {
    const board = renderRoute('/board')
    let nav = screen.getByRole('navigation', { name: '주요 메뉴' })
    const current = within(nav).getByRole('link', { name: /교신/ })
    expect(current).toHaveAttribute('aria-current', 'page')
    expect(current.className).toContain('lg:after:bg-gold')
    expect(within(nav).queryByRole('link', { name: /가게/ })).not.toBeInTheDocument()
    expect(nav.className).toContain('lg:top-0')
    expect(nav.className).toContain('lg:h-[60px]')
    expect(nav.className).toContain('lg:bg-[rgba(6,5,14,.94)]')
    expect(nav.className).not.toContain('lg:bg-transparent')
    board.unmount()

    renderRoute('/')
    nav = screen.getByRole('navigation', { name: '주요 메뉴' })
    expect(nav.className).toContain('lg:bg-transparent')
    expect(nav.className).not.toContain('lg:bg-[rgba(6,5,14,.94)]')
    // 키보드로 옮겨 가는 순서가 보이는 순서와 같다: 탭 → 종 → 성좌(자리를 바꾸는 order 없이)
    const order = Array.from(nav.querySelectorAll('a, button')).map((el) => el.getAttribute('aria-label') ?? el.textContent?.replace(/[∞☰◔]/g, '').trim())
    expect(order).toEqual(['Called Shot', '계시', '교신', expect.stringMatching(/^알림/), '성좌'])
    expect(nav.innerHTML).not.toMatch(/[\s:"]order-/)
  }
  finally {
    tokenStore.set(null)
    restore()
  }
})
