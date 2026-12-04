import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { report } from '@/api/report'
import { fetchRestaurant, searchRestaurants } from '@/api/restaurant'
import { deleteReview, restaurantReviews, voteReview } from '@/api/review'
import { tokenStore } from '@/auth/token'
import { kakaoMapLink } from '@/lib/format'
import { saveLocationConsent } from '@/lib/locationConsent'
import { allowLocation, logIn, ME, page, restaurant, review } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/restaurant')
vi.mock('@/api/review')
vi.mock('@/api/report')
vi.mock('@/api/comment')
vi.mock('@/api/me')

beforeEach(() => {
  localStorage.clear()
  saveLocationConsent()
  allowLocation()
  vi.mocked(fetchRestaurant).mockResolvedValue(restaurant())
  vi.mocked(restaurantReviews).mockResolvedValue(page([review()]))
})

afterEach(() => tokenStore.set(null))

test('가게 정보와 메뉴판, 별점, 공개 후기를 보여 준다', async () => {
  renderRoute('/restaurants/7')

  expect(await screen.findByRole('heading', { name: '별 국밥' })).toBeInTheDocument()
  const board = screen.getByRole('region', { name: '차림표' })
  expect(within(board).getByText('순대국밥')).toBeInTheDocument()
  expect(within(board).getByText('9,000')).toBeInTheDocument()
  expect(screen.getByText(/4\.3/)).toBeInTheDocument()
  expect(await screen.findByText('국물이 진해요')).toBeInTheDocument()
  expect(screen.getByText('영수증 인증')).toHaveClass('text-ok')
  expect(screen.getByRole('link', { name: '후기 쓰기' })).toHaveAttribute('href', '/restaurants/7/reviews/new')
  expect(restaurantReviews).toHaveBeenCalledWith(7, 'latest', 0)
})

test('카카오맵 길찾기, 가게 정보 출처, 제보하기 링크를 보여 준다', async () => {
  renderRoute('/restaurants/7')

  expect(await screen.findByRole('link', { name: '카카오맵에서 길찾기' }))
    .toHaveAttribute('href', kakaoMapLink('별 국밥', 37.501, 127.002))
  expect(screen.getByText('가게 정보: 소상공인시장진흥공단 상가정보')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: '정보가 다른가요? 제보하기' })).toHaveAttribute('href', '/restaurants/7/report')
  // 카카오맵은 보조이고 리뷰 쓰기가 주 단추다
  expect(screen.getByRole('link', { name: '카카오맵에서 길찾기' }).className).not.toContain('--color-violet')
  expect(screen.getByRole('link', { name: '후기 쓰기' }).className).toContain('--color-violet')
})

test('편의점은 메뉴판에 흔한 상품 종류를 보여 주고 품목 등록 신청을 받지 않는다', async () => {
  vi.mocked(fetchRestaurant).mockResolvedValue(restaurant({ foodGroup: 'CONVENIENCE', category: '소매 › 종합 소매 › 편의점', menus: [] }))
  renderRoute('/restaurants/7')

  const board = await screen.findByRole('region', { name: '차림표' })
  expect(within(board).getAllByRole('listitem')).toHaveLength(7)
  expect(within(board).getByText('삼각김밥')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /품목 등록 신청/ })).not.toBeInTheDocument()
})

test('메뉴가 없는 가게면 품목 등록 신청으로 안내한다', async () => {
  vi.mocked(fetchRestaurant).mockResolvedValue(restaurant({ menus: [] }))
  renderRoute('/restaurants/7')

  expect(await screen.findByText('아직 등록된 품목이 없어요.')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: /품목 등록 신청/ })).toHaveAttribute('href', '/restaurants/7/menu-submission')
})

test('추천순으로 바꾸면 다시 불러온다', async () => {
  renderRoute('/restaurants/7')
  await userEvent.click(await screen.findByRole('button', { name: '추천순' }))

  expect(restaurantReviews).toHaveBeenLastCalledWith(7, 'recommended', 0)
})

test('추천을 누르면 바뀐 수와 내 표를 보여 준다', async () => {
  logIn()
  vi.mocked(voteReview).mockResolvedValue({ upCount: 4, downCount: 0, myVote: 'UP' })
  renderRoute('/restaurants/7')
  await userEvent.click(await screen.findByRole('button', { name: '추천 3' }))

  expect(voteReview).toHaveBeenCalledWith(1, 'UP')
  expect(await screen.findByRole('button', { name: '추천 4' })).toHaveAttribute('aria-pressed', 'true')
})

test('로그인하지 않고 추천을 누르면 로그인 화면으로 보낸다', async () => {
  renderRoute('/restaurants/7')
  await userEvent.click(await screen.findByRole('button', { name: '추천 3' }))

  expect(await screen.findByRole('heading', { name: '점등' })).toBeInTheDocument()
  expect(voteReview).not.toHaveBeenCalled()
})

test('후기를 신고할 수 있다', async () => {
  logIn()
  vi.mocked(report).mockResolvedValue()
  renderRoute('/restaurants/7')
  await userEvent.click(await screen.findByRole('button', { name: '후기 신고' }))

  const dialog = await screen.findByRole('dialog', { name: '신고하기' })
  await userEvent.click(within(dialog).getByRole('radio', { name: '거짓 정보' }))
  await userEvent.click(within(dialog).getByRole('button', { name: '신고 보내기' }))

  expect(report).toHaveBeenCalledWith({ targetType: 'REVIEW', targetId: 1, reason: 'FALSE_INFO', detail: undefined })
  expect(await screen.findByText('신고를 받았어요. 확인한 뒤 처리할게요.')).toBeInTheDocument()
})

test('내 후기에는 고치기·지우기가 있다', async () => {
  logIn()
  vi.mocked(restaurantReviews).mockResolvedValue(page([review({ author: { id: ME.id, nickname: ME.nickname, profileImageUrl: null } })]))
  vi.mocked(deleteReview).mockResolvedValue()
  vi.spyOn(window, 'confirm').mockReturnValue(true)
  renderRoute('/restaurants/7')

  expect(await screen.findByRole('link', { name: '고치기' })).toHaveAttribute('href', '/reviews/1/edit')
  expect(screen.queryByRole('button', { name: '후기 신고' })).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '지우기' }))
  expect(deleteReview).toHaveBeenCalledWith(1)
})

test('넓은 화면에서도 목록 칸 없이 가게 상세 한 칸만 보여 준다', async () => {
  const original = window.matchMedia
  window.matchMedia = vi.fn(() => ({ matches: true, addEventListener() {}, removeEventListener() {} })) as unknown as typeof window.matchMedia
  try {
    renderRoute('/restaurants/7')

    expect(await screen.findByRole('heading', { name: '별 국밥' })).toBeInTheDocument()
    expect(screen.queryByRole('search')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('가게 이름')).not.toBeInTheDocument()
    expect(searchRestaurants).not.toHaveBeenCalled()
    expect(screen.getByRole('heading', { name: '별 국밥' }).closest('.wide')).not.toBeNull()
    expect(screen.getByRole('button', { name: '뒤로' })).toBeInTheDocument()
  }
  finally {
    window.matchMedia = original
  }
})

test('메뉴 행마다 ✦ 가 있고 대표 메뉴만 밝으며 가격은 금색이다', async () => {
  renderRoute('/restaurants/7')

  const board = await screen.findByRole('region', { name: '차림표' })
  const stars = within(board).getAllByText('✦')
  expect(stars).toHaveLength(2)
  expect(stars[0]).not.toHaveClass('text-[#8c84c4]')
  expect(stars[1]).toHaveClass('text-[#8c84c4]')
  expect(within(board).getByText('9,000')).toHaveClass('text-gold')
})

test('보물 지도 그림 없이 어두운 지도 칸을 보여 준다', async () => {
  const { container } = renderRoute('/restaurants/7')

  await screen.findByRole('heading', { name: '별 국밥' })
  expect(container.querySelector('svg[data-treasure], .treasure-map')).toBeNull()
  expect(screen.getByRole('img', { name: /지도/ })).toBeInTheDocument()
})

test('번호가 아닌 주소는 없는 페이지로 알린다', async () => {
  renderRoute('/restaurants/abc')

  expect(await screen.findByText('페이지를 찾을 수 없어요')).toBeInTheDocument()
})
