import { screen, within } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { fetchMe, myMenuSubmissions, myPosts, myReviews } from '@/api/me'
import { myStoreReports } from '@/api/storeReport'
import { tokenStore } from '@/auth/token'
import { renderRoute } from '@/test/renderRoute'
import type { Review } from '@/types/content'

vi.mock('@/api/me')
vi.mock('@/api/storeReport')

const page = <T,>(content: T[]) => ({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1 })
const review = (over: Partial<Review>): Review => ({
  id: 1, restaurantId: 10, restaurantName: '별 국밥', rating: 5, content: '맛있어요', visitDate: '2026-10-02',
  status: 'APPROVED', rejectReason: null, hidden: false, author: { id: 1, nickname: '별지기', profileImageUrl: null },
  menus: [], photos: [], upCount: 0, downCount: 0, myVote: null, commentCount: 0,
  createdAt: '2026-10-02T12:00:00', updatedAt: '2026-10-02T12:00:00', ...over,
})

beforeEach(() => {
  vi.mocked(myReviews).mockResolvedValue(page([]))
  vi.mocked(myPosts).mockResolvedValue(page([]))
  vi.mocked(myMenuSubmissions).mockResolvedValue(page([]))
  vi.mocked(myStoreReports).mockResolvedValue(page([]))
})

afterEach(() => tokenStore.set(null))

test('로그인하지 않았으면 로그인으로 안내한다', () => {
  renderRoute('/me')

  expect(screen.getByRole('link', { name: '로그인' })).toHaveAttribute('href', '/login?next=%2Fme')
})

test('로그인하지 않아도 머리글은 성좌다', () => {
  renderRoute('/me')

  expect(screen.getByRole('heading', { name: '성좌' })).toBeInTheDocument()
})

test('성좌와 내 리뷰의 상태(공개·대기·반려·숨김)를 보여 준다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: ['kakao'] })
  vi.mocked(myReviews).mockResolvedValue(page([
    review({ id: 1, status: 'APPROVED' }),
    review({ id: 2, restaurantName: '고둥 칼국수', status: 'PENDING' }),
    review({ id: 3, restaurantName: '모래 중식당', status: 'REJECTED', rejectReason: '영수증이 흐려요' }),
    review({ id: 4, restaurantName: '파도 분식', status: 'APPROVED', hidden: true }),
  ]))
  vi.mocked(myPosts).mockResolvedValue(page([]))
  renderRoute('/me')

  expect(await screen.findByText('별지기')).toBeInTheDocument()
  expect(screen.getByText('me@calledshot.test')).toBeInTheDocument()
  expect(screen.getByText('카카오 연동')).toBeInTheDocument()
  expect(await screen.findByText('공개')).toBeInTheDocument()
  expect(screen.getByText('승인 대기')).toBeInTheDocument()
  expect(screen.getByText('반려')).toBeInTheDocument()
  expect(screen.getByText(/영수증이 흐려요/)).toBeInTheDocument()
  expect(screen.getByText('숨김')).toBeInTheDocument()
})

test('대기·반려된 내 리뷰는 여기서 고치러 갈 수 있다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: [] })
  vi.mocked(myReviews).mockResolvedValue(page([
    review({ id: 2, restaurantName: '고둥 칼국수', status: 'PENDING' }),
    review({ id: 3, restaurantName: '모래 중식당', status: 'REJECTED', rejectReason: '영수증이 흐려요' }),
  ]))
  vi.mocked(myPosts).mockResolvedValue(page([]))
  renderRoute('/me')

  const links = await screen.findAllByRole('link', { name: '고치기' })
  expect(links.map((a) => a.getAttribute('href'))).toEqual(['/reviews/2/edit', '/reviews/3/edit'])
})

test('profileUsesMiniBallAndStatusBadges: 공 그림·활동 수·상태 배지·반려 사유가 보인다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: ['kakao'] })
  vi.mocked(myReviews).mockResolvedValue(page([
    review({ id: 1, status: 'APPROVED' }),
    review({ id: 2, restaurantName: '고둥 칼국수', status: 'PENDING' }),
    review({ id: 3, restaurantName: '모래 중식당', status: 'REJECTED', rejectReason: '영수증이 흐려요' }),
  ]))
  vi.mocked(myMenuSubmissions).mockResolvedValue({ ...page([]), totalElements: 4 })
  vi.mocked(myStoreReports).mockResolvedValue({ ...page([]), totalElements: 2 })
  const { container } = renderRoute('/me')

  expect(await screen.findByText('별지기')).toBeInTheDocument()
  expect(container.querySelector('img')).toBeNull()
  expect(container.querySelector('header span[aria-hidden="true"].rounded-full')).not.toBeNull()
  expect(screen.getByText('공개')).toHaveClass('text-ok')
  expect(screen.getByText('승인 대기')).toHaveClass('text-gold')
  expect(screen.getByText('반려')).toHaveClass('text-bad')
  expect(screen.getByText(/영수증이 흐려요/)).toBeInTheDocument()
  const counts = screen.getByRole('list', { name: '활동' })
  expect(within(counts).getByText('메뉴 제보').previousSibling).toHaveTextContent('4')
  expect(within(counts).getByText('가게 제보').previousSibling).toHaveTextContent('2')
  expect(within(counts).getByText('리뷰').previousSibling).toHaveTextContent('3')
})
