import { screen, within } from '@testing-library/react'
import { expect, test, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/me')

test.each([
  ['/terms', '이용약관', '제1조 (목적)'],
  ['/privacy', '개인정보처리방침', '11. 개인정보 보호책임자·위치정보관리책임자'],
  ['/location-terms', '위치기반서비스 이용약관', '제5조 (개인위치정보의 이용과 보유)'],
  ['/credits', '출처와 오픈소스', '데이터'],
])('%s 는 비회원도 볼 수 있다', async (path, title, clause) => {
  renderRoute(path)

  expect(await screen.findByRole('heading', { name: title })).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: clause })).toBeInTheDocument()
})

test('모든 화면 아래에 약관 링크 네 개가 있다', async () => {
  renderRoute('/board')

  const footer = await screen.findByRole('navigation', { name: '약관과 방침' })
  expect(within(footer).getAllByRole('link').map((a) => a.getAttribute('href')))
    .toEqual(['/terms', '/privacy', '/location-terms', '/credits'])
})

test('개인정보처리방침에 운영자 연락처가 있다', async () => {
  renderRoute('/privacy')

  expect(await screen.findAllByText(/detrahant666@gmail\.com/)).not.toHaveLength(0)
})
