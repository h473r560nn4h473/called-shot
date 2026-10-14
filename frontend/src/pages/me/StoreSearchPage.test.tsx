import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { fetchMe, myComments, myMenuSubmissions, myPosts, myReviews } from '@/api/me'
import { searchRestaurants } from '@/api/restaurant'
import { myStoreReports } from '@/api/storeReport'
import { tokenStore } from '@/auth/token'
import { saveLocationConsent } from '@/lib/locationConsent'
import { allowLocation, logIn, page } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/restaurant')
vi.mock('@/api/me')
vi.mock('@/api/storeReport')

beforeEach(() => {
  localStorage.clear()
  saveLocationConsent()
  allowLocation()
  vi.mocked(myReviews).mockResolvedValue(page([]))
  vi.mocked(myPosts).mockResolvedValue(page([]))
  vi.mocked(myComments).mockResolvedValue(page([]))
  vi.mocked(myMenuSubmissions).mockResolvedValue(page([]))
  vi.mocked(myStoreReports).mockResolvedValue(page([]))
  vi.mocked(fetchMe).mockReturnValue(new Promise(() => {}))
  vi.mocked(searchRestaurants).mockResolvedValue([
    { id: 7, name: '별 국밥', foodGroup: 'KOREAN', category: '음식 › 한식 › 국/탕/찌개류', address: '바다로 1', distanceM: 320 },
  ])
})

afterEach(() => tokenStore.set(null))

test('로그인한 성좌에는 가게 검색 줄이 있고 누르면 검색 화면이 열린다', async () => {
  logIn()
  renderRoute('/me')

  await userEvent.click(await screen.findByRole('link', { name: /가게 검색/ }))

  expect(await screen.findByRole('heading', { name: '가게 검색' })).toBeInTheDocument()
  expect(screen.getByLabelText('가게 이름')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '뒤로' }))
  expect(await screen.findAllByText('별지기')).toHaveLength(2)
})

test('로그인하지 않은 성좌에는 가게 검색 줄이 없다', () => {
  renderRoute('/me')

  expect(screen.queryByText(/가게 검색/)).not.toBeInTheDocument()
})

test('로그인하지 않았으면 검색 화면에서 로그인으로 안내한다', () => {
  renderRoute('/me/stores')

  expect(screen.getAllByRole('link', { name: '점등' }).map((a) => a.getAttribute('href'))).toContain('/login?next=%2Fme%2Fstores')
})

test('가게 이름으로 찾으면 내 위치에서 가까운 순으로 보여 주고 상세로 간다', async () => {
  logIn()
  renderRoute('/me/stores')
  await userEvent.type(await screen.findByLabelText('가게 이름'), '국밥')
  await userEvent.click(screen.getByRole('button', { name: '찾기' }))

  const link = await screen.findByRole('link', { name: /별 국밥/ })
  expect(link).toHaveAttribute('href', '/restaurants/7')
  expect(link).toHaveTextContent('한식 › 국/탕/찌개류 · 320m')
  const report = screen.getByRole('link', { name: /새 가게 제보/ })
  expect(report).toHaveAttribute('href', '/store-reports/new')
  expect(link.compareDocumentPosition(report) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  expect(searchRestaurants).toHaveBeenCalledWith({ query: '국밥', lat: 37.5, lng: 127.0 })
})

test('주소창에 검색어가 있으면 바로 찾는다', async () => {
  logIn()
  renderRoute(`/me/stores?q=${encodeURIComponent('국밥')}`)

  expect(await screen.findByRole('link', { name: /별 국밥/ })).toBeInTheDocument()
  expect(screen.getByLabelText('가게 이름')).toHaveValue('국밥')
  expect(screen.getByText(/에서 가까운 순/)).toBeInTheDocument()
})

test('찾는 가게가 없으면 알려 주고 새 가게 제보 링크를 보여 준다', async () => {
  logIn()
  vi.mocked(searchRestaurants).mockResolvedValue([])
  renderRoute(`/me/stores?q=${encodeURIComponent('없는집')}`)

  expect(await screen.findByText('찾는 가게가 없어요.')).toBeInTheDocument()
  expect(screen.getAllByRole('link', { name: /새 가게 제보/ })).toHaveLength(1)
})

test('예전 가게 목록 주소는 검색 화면으로 넘어간다', async () => {
  logIn()
  renderRoute(`/restaurants?q=${encodeURIComponent('국밥')}`)

  expect(await screen.findByRole('heading', { name: '가게 검색' })).toBeInTheDocument()
  expect(await screen.findByLabelText('가게 이름')).toHaveValue('국밥')
})

test('로그인하지 않았으면 예전 가게 목록 주소는 성좌로 넘어간다', () => {
  renderRoute('/restaurants')

  expect(screen.getAllByRole('link', { name: '점등' }).map((a) => a.getAttribute('href'))).toContain('/login?next=%2Fme')
})

test('위치 변경을 누르면 주소 찾기가 열린다', async () => {
  logIn()
  renderRoute('/me/stores')
  await userEvent.click(await screen.findByRole('button', { name: '위치 변경' }))
  expect(screen.getByText('주소 찾기')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: '위치 바꾸기' })).not.toBeInTheDocument()
})
