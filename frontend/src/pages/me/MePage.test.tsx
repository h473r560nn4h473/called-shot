import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { fetchMe, myComments, myMenuSubmissions, myPosts, myReviews } from '@/api/me'
import { myStoreReports } from '@/api/storeReport'
import { tokenStore } from '@/auth/token'
import { ME } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'
import type { MyComment, PostSummary, Review } from '@/types/content'

vi.mock('@/api/me')
vi.mock('@/api/storeReport')

const page = <T,>(content: T[]) => ({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1 })
const review = (over: Partial<Review>): Review => ({
  id: 1, restaurantId: 10, restaurantName: '별 국밥', rating: 5, content: '맛있어요', visitDate: '2026-10-02',
  status: 'APPROVED', rejectReason: null, hidden: false, hasReceipt: true, author: { id: 1, nickname: '별지기', profileImageUrl: null },
  menus: [], photos: [], upCount: 0, downCount: 0, myVote: null, commentCount: 0,
  createdAt: '2026-10-02T12:00:00', updatedAt: '2026-10-02T12:00:00', ...over,
})

beforeEach(() => {
  vi.mocked(myReviews).mockResolvedValue(page([]))
  vi.mocked(myPosts).mockResolvedValue(page([]))
  vi.mocked(myComments).mockResolvedValue(page([]))
  vi.mocked(myMenuSubmissions).mockResolvedValue(page([]))
  vi.mocked(myStoreReports).mockResolvedValue(page([]))
})

afterEach(() => tokenStore.set(null))

test('로그인하지 않았으면 로그인으로 안내한다', () => {
  renderRoute('/me')

  expect(screen.getAllByRole('link', { name: '점등' }).map((a) => a.getAttribute('href'))).toContain('/login?next=%2Fme')
})

test('로그인하지 않아도 머리글은 성좌다', () => {
  renderRoute('/me')

  expect(screen.getByRole('heading', { name: '성좌' })).toBeInTheDocument()
})

test('성좌와 내 후기의 상태(공개·대기·반려·숨김)를 보여 준다', async () => {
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

  expect(await screen.findAllByText('별지기')).toHaveLength(2)
  expect(screen.getByText('me@calledshot.test')).toBeInTheDocument()
  expect(screen.getByText('카카오 연동')).toBeInTheDocument()
  expect(await screen.findByText('공개')).toBeInTheDocument()
  expect(screen.getByText('승인 대기')).toBeInTheDocument()
  expect(screen.getByText('반려')).toBeInTheDocument()
  expect(screen.getByText(/영수증이 흐려요/)).toBeInTheDocument()
  expect(screen.getByText('숨김')).toBeInTheDocument()
})

test('대기·반려된 내 후기는 여기서 고치러 갈 수 있다', async () => {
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

test('내 후기와 내 서신을 각각 다음 쪽으로 넘기고 이전 후기도 고칠 수 있다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: [] })
  vi.mocked(myReviews).mockImplementation(async (number = 0) => ({
    ...page([review({ id: number ? 51 : 60, restaurantName: number ? '예전 후기 가게' : '최근 후기 가게', status: 'REJECTED' })]),
    page: number, size: 5, totalElements: 6, totalPages: 2,
  }))
  const post: PostSummary = { id: 1, type: 'GENERAL', pinned: false, title: '최근 서신', author: { id: 1, nickname: '별지기', profileImageUrl: null }, viewCount: 0, upCount: 0, downCount: 0, commentCount: 0, hidden: false, hasImage: false, createdAt: '2026-10-02T12:00:00' }
  vi.mocked(myPosts).mockImplementation(async (number = 0) => ({
    ...page([{ ...post, id: number ? 2 : 1, title: number ? '예전 서신' : '최근 서신' }]),
    page: number, size: 5, totalElements: 6, totalPages: 2,
  }))
  renderRoute('/me')

  await screen.findByText('최근 후기 가게')
  const reviews = () => within(screen.getByRole('heading', { name: '내 후기' }).closest('section')!)
  const posts = () => within(screen.getByRole('heading', { name: '내 서신' }).closest('section')!)
  await userEvent.click(reviews().getByRole('button', { name: '다음 쪽' }))
  expect(await screen.findByText('예전 후기 가게')).toBeInTheDocument()
  expect(reviews().getByRole('link', { name: '고치기' })).toHaveAttribute('href', '/reviews/51/edit')
  expect(myReviews).toHaveBeenCalledWith(1)
  await userEvent.click(posts().getByRole('button', { name: '다음 쪽' }))
  expect(await screen.findByText('예전 서신')).toBeInTheDocument()
  expect(screen.getByText('예전 후기 가게')).toBeInTheDocument()
  expect(myPosts).toHaveBeenCalledWith(1)
  await userEvent.click(reviews().getByRole('button', { name: '이전 쪽' }))
  expect(await screen.findByText('최근 후기 가게')).toBeInTheDocument()
  expect(screen.getByText('예전 서신')).toBeInTheDocument()
})

test('내 답신과 답신의 원문 링크를 보여 주고 다음 쪽을 조회한다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: [] })
  const comment: MyComment = { id: 1, content: '잘 먹었어요', hidden: false, createdAt: '2026-10-02T12:00:00', targetType: 'POST', targetId: 8, targetLabel: '점심 이야기', restaurantId: null }
  vi.mocked(myComments).mockImplementation(async (number = 0) => ({
    ...page(number ? [{ ...comment, id: 4, content: '오래된 답신', targetLabel: null }] : [
      comment,
      { ...comment, id: 2, content: '후기에 쓴 답신', targetType: 'REVIEW' as const, targetId: 20, targetLabel: '별 국밥', restaurantId: 7 },
      { ...comment, id: 3, content: '숨겨진 내 답신', hidden: true, targetLabel: null },
    ]), page: number, totalElements: 6, totalPages: 2,
  }))
  renderRoute('/me')

  expect(await screen.findByText('내 답신')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: '점심 이야기' })).toHaveAttribute('href', '/board/8')
  expect(screen.getByRole('link', { name: '별 국밥 후기' })).toHaveAttribute('href', '/restaurants/7')
  expect(screen.getByText('원문을 볼 수 없어요.')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /숨겨진 내 답신/ })).not.toBeInTheDocument()
  const comments = within(screen.getByRole('heading', { name: '내 답신' }).closest('section')!)
  await userEvent.click(comments.getByRole('button', { name: '다음 쪽' }))
  expect(await screen.findByText('오래된 답신')).toBeInTheDocument()
  expect(myComments).toHaveBeenCalledWith(1)
})

test('주소에 담긴 각 목록의 쪽수를 복원하고 답신 조회 실패를 알린다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: [] })
  vi.mocked(myComments).mockRejectedValue(new Error('연결 실패'))
  renderRoute('/me?reviewPage=3&postPage=2&commentPage=1')

  expect(await screen.findByText('내 답신을 불러오지 못했어요.')).toBeInTheDocument()
  expect(myReviews).toHaveBeenCalledWith(3)
  expect(myPosts).toHaveBeenCalledWith(2)
  expect(myComments).toHaveBeenCalledWith(1)
})

test('profileUsesMiniBallAndStatusBadges: 공 그림·활동 수·상태 배지·반려 사유가 보이고 내 답신 목록도 그대로다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: ['kakao'] })
  vi.mocked(myReviews).mockResolvedValue(page([
    review({ id: 1, status: 'APPROVED' }),
    review({ id: 2, restaurantName: '고둥 칼국수', status: 'PENDING' }),
    review({ id: 3, restaurantName: '모래 중식당', status: 'REJECTED', rejectReason: '영수증이 흐려요' }),
  ]))
  vi.mocked(myMenuSubmissions).mockResolvedValue({ ...page([]), totalElements: 4 })
  vi.mocked(myStoreReports).mockResolvedValue({ ...page([]), totalElements: 2 })
  const comment: MyComment = { id: 1, content: '잘 먹었어요', hidden: false, createdAt: '2026-10-02T12:00:00', targetType: 'POST', targetId: 8, targetLabel: '점심 이야기', restaurantId: null }
  vi.mocked(myComments).mockResolvedValue(page([comment]))
  const { container } = renderRoute('/me')

  expect(await screen.findAllByText('별지기')).toHaveLength(2)
  expect(container.querySelector('img')).toBeNull()
  expect(container.querySelector('header span[aria-hidden="true"].rounded-full')).not.toBeNull()
  expect(screen.getByText('공개')).toHaveClass('text-ok')
  expect(screen.getByText('승인 대기')).toHaveClass('text-gold')
  expect(screen.getByText('반려')).toHaveClass('text-bad')
  expect(screen.getByText(/영수증이 흐려요/)).toBeInTheDocument()
  const counts = screen.getByRole('list', { name: '활동' })
  expect(within(counts).getByText('품목 제보').previousSibling).toHaveTextContent('4')
  expect(within(counts).getByText('가게 제보').previousSibling).toHaveTextContent('2')
  expect(within(counts).getByText('후기').previousSibling).toHaveTextContent('3')
  expect(await screen.findByText('내 답신')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: '점심 이야기' })).toHaveAttribute('href', '/board/8')
})

test('관리자 성좌에는 가게 검색과 소등만 있고, 관리자 화면은 종 옆의 눈으로 간다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'admin@calledshot.test', nickname: '조율자 α', role: 'ADMIN', profileImageUrl: null, hasPassword: true, socialProviders: [] })
  renderRoute('/me')

  expect(await screen.findByRole('link', { name: /가게 검색/ })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /소등/ })).toBeInTheDocument()
  for (const name of [/별명·대표 사진/, /비밀번호 바꾸기/, /외부 계정 연동/, /품목 등록 신청 내역/, /내 가게 제보/, /소멸/]) {
    expect(screen.queryByRole('link', { name })).not.toBeInTheDocument()
  }
  expect(screen.getByRole('link', { name: '관리자 화면' })).toHaveAttribute('href', '/admin')
})

test('일반 회원에게는 관리자 화면으로 가는 눈이 없다', async () => {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue({ id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: [] })
  renderRoute('/me')

  expect(await screen.findByRole('link', { name: /소멸/ })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: '관리자 화면' })).not.toBeInTheDocument()
})

test('앱을 열며 로그인을 되살리는 동안에는 점등 안내 대신 기다린다', () => {
  tokenStore.setRestoring(true)
  try {
    renderRoute('/me')

    expect(screen.queryByText('점등이 필요해요')).not.toBeInTheDocument()
    expect(screen.getByRole('status', { name: '불러오는 중' })).toBeInTheDocument()
  }
  finally {
    tokenStore.setRestoring(false)
  }
})

test('내 정보를 받지 못하면 멈춰 있지 않고 알린 뒤 다시 받아 볼 수 있다', async () => {
  vi.mocked(fetchMe).mockRejectedValueOnce(new Error('Network Error'))
  vi.mocked(fetchMe).mockResolvedValue({ ...ME })
  tokenStore.set('token')
  renderRoute('/me')

  expect(await screen.findByText('내 정보를 불러오지 못했어요.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '다시 받기' }))

  expect(await screen.findByText('me@calledshot.test')).toBeInTheDocument()
})

test('내 정보를 받지 못하면 성좌 아래 화면도 멈춰 있지 않고 알린다', async () => {
  vi.mocked(fetchMe).mockRejectedValue(new Error('Network Error'))
  tokenStore.set('token')
  renderRoute('/me/menu-submissions')

  expect(await screen.findByText('내 정보를 불러오지 못했어요.')).toBeInTheDocument()
})

test('신청 목록을 받지 못하면 빈 화면 대신 알린다', async () => {
  vi.mocked(fetchMe).mockResolvedValue({ ...ME })
  vi.mocked(myMenuSubmissions).mockRejectedValue(new Error('Network Error'))
  tokenStore.set('token')
  renderRoute('/me/menu-submissions')

  expect(await screen.findByText('목록을 불러오지 못했어요.')).toBeInTheDocument()
})
