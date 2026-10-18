import { screen, waitFor } from '@testing-library/react'
import { AxiosError } from 'axios'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { myReview } from '@/api/me'
import { fetchRestaurant } from '@/api/restaurant'
import { editReview, restaurantReviews, writeReview } from '@/api/review'
import { tokenStore } from '@/auth/token'
import { todayIso } from '@/lib/format'
import { logIn, ME, page, restaurant, review } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/restaurant')
vi.mock('@/api/review')
vi.mock('@/api/me')

const receipt = new File(['r'], 'receipt.jpg', { type: 'image/jpeg' })

beforeEach(() => {
  vi.mocked(fetchRestaurant).mockResolvedValue(restaurant())
  vi.mocked(restaurantReviews).mockResolvedValue(page([]))
})

afterEach(() => tokenStore.set(null))

test('별점·먹은 메뉴·내용·영수증을 담아 후기를 올린다', async () => {
  logIn()
  vi.mocked(writeReview).mockResolvedValue(review({ status: 'PENDING' }))
  renderRoute('/restaurants/7/reviews/new')

  await userEvent.click(await screen.findByRole('button', { name: '별점 4점' }))
  await userEvent.click(screen.getByRole('button', { name: '순대국밥' }))
  await userEvent.type(screen.getByLabelText('내용'), '국물이 진해요')
  await userEvent.upload(screen.getByLabelText('영수증 사진'), receipt)
  await userEvent.click(screen.getByRole('button', { name: '후기 올리기' }))

  expect(writeReview).toHaveBeenCalledWith(7, { rating: 4, content: '국물이 진해요', visitDate: todayIso(), menuIds: [3] }, receipt, [])
  expect(await screen.findByText(/후기를 올렸어요/)).toBeInTheDocument()
})

test('별점과 영수증이 없으면 보내기 전에 알려 준다', async () => {
  logIn()
  renderRoute('/restaurants/7/reviews/new')
  await userEvent.type(await screen.findByLabelText('내용'), '국물이 진해요')
  await userEvent.click(screen.getByRole('button', { name: '후기 올리기' }))

  expect(screen.getByText('별점을 골라 주세요.')).toBeInTheDocument()
  expect(screen.getByText('영수증 사진을 올려 주세요.')).toBeInTheDocument()
  expect(writeReview).not.toHaveBeenCalled()
})

test('로그인하지 않았으면 로그인으로 안내한다', async () => {
  renderRoute('/restaurants/7/reviews/new')

  expect((await screen.findAllByRole('link', { name: '점등' })).map((a) => a.getAttribute('href'))).toContain(`/login?next=${encodeURIComponent('/restaurants/7/reviews/new')}`)
})

test('반려된 후기를 고쳐 다시 올린다(영수증은 바꿀 때만)', async () => {
  logIn()
  vi.mocked(myReview).mockResolvedValue(review({
    id: 5, status: 'REJECTED', rejectReason: '영수증이 흐려요', rating: 3, content: '보통이에요',
    author: { id: ME.id, nickname: ME.nickname, profileImageUrl: null }, menus: [{ id: 3, name: '순대국밥' }],
    photos: [{ id: 30, url: '/images/30.webp' }],
  }))
  vi.mocked(editReview).mockResolvedValue(review({ id: 5, status: 'PENDING' }))
  renderRoute('/reviews/5/edit')

  expect(await screen.findByText(/영수증이 흐려요/)).toBeInTheDocument()
  expect(myReview).toHaveBeenCalledWith(5)
  expect(screen.getByLabelText('내용')).toHaveValue('보통이에요')
  await userEvent.click(screen.getByRole('button', { name: '별점 5점' }))
  await userEvent.click(screen.getByRole('button', { name: '고쳐서 올리기' }))

  expect(editReview).toHaveBeenCalledWith(5, { rating: 5, content: '보통이에요', visitDate: '2026-10-02', menuIds: [3], keepPhotoIds: [30] }, undefined, [])
})

test('영수증이 정리돼 없는 반려 후기는 고칠 때 영수증을 처음부터 필수로 받는다', async () => {
  logIn()
  vi.mocked(myReview).mockResolvedValue(review({
    id: 6, status: 'REJECTED', rejectReason: '영수증이 흐려요', hasReceipt: false,
    author: { id: ME.id, nickname: ME.nickname, profileImageUrl: null },
  }))
  renderRoute('/reviews/6/edit')

  expect(await screen.findByText(/영수증이 지워져서 다시 올려야 해요/)).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '고쳐서 올리기' }))

  expect(screen.getByText('영수증 사진을 올려 주세요.')).toBeInTheDocument()
  expect(editReview).not.toHaveBeenCalled()
})

test('수정할 후기 조회가 실패하면 계속 로딩하지 않고 오류를 보여 준다', async () => {
  logIn()
  vi.mocked(myReview).mockRejectedValue(new Error('연결 실패'))
  renderRoute('/reviews/500/edit')

  expect(await screen.findByText('고칠 후기를 불러오지 못했어요.')).toBeInTheDocument()
  expect(myReview).toHaveBeenCalledWith(500)
})

test('영수증 칸에 필수 표시와 금색 점선 칸이 있다', async () => {
  logIn()
  renderRoute('/restaurants/7/reviews/new')

  const label = await screen.findByText('영수증')
  expect(label.parentElement).toHaveTextContent('필수')
  expect(screen.getByLabelText('영수증 사진').closest('label')).toHaveClass('border-dashed', 'border-gold/55')
})

test('보낸 뒤 응답을 못 받으면 문제가 생겼다고 알리고 올라가지 않았다면 다시 작성하라고 한다', async () => {
  logIn()
  vi.mocked(writeReview).mockRejectedValue(new AxiosError('Network Error', 'ERR_NETWORK'))
  renderRoute('/restaurants/7/reviews/new')

  await userEvent.click(await screen.findByRole('button', { name: '별점 4점' }))
  await userEvent.type(screen.getByLabelText('내용'), '국물이 진해요')
  await userEvent.upload(screen.getByLabelText('영수증 사진'), receipt)
  await userEvent.click(screen.getByRole('button', { name: '후기 올리기' }))

  expect(await screen.findByText('보내는 중에 문제가 생겼어요. 후기가 올라가지 않았다면 다시 작성해 주세요.')).toBeInTheDocument()
  // 쓰던 내용은 그대로 남는다
  expect(screen.getByLabelText('내용')).toHaveValue('국물이 진해요')
})

test('10MB 가 넘는 사진은 고를 때 바로 알려 주고 넣지 않는다', async () => {
  logIn()
  renderRoute('/restaurants/7/reviews/new')
  const big = new File([new Uint8Array(10 * 1024 * 1024 + 1)], 'big.jpg', { type: 'image/jpeg' })

  await userEvent.upload(await screen.findByLabelText('영수증 사진'), big)

  expect(screen.getByText('사진은 한 장에 10MB 이하만 올릴 수 있어요.')).toBeInTheDocument()
  expect(screen.getByText('영수증 사진 올리기')).toBeInTheDocument()
})

test('쓰던 내용이 있으면 나가기 전에 묻고 남기로 하면 그대로 둔다', async () => {
  logIn()
  const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false)
  renderRoute('/restaurants/7/reviews/new')

  await userEvent.type(await screen.findByLabelText('내용'), '국물이 진해요')
  await userEvent.click(screen.getByRole('button', { name: '뒤로' }))

  expect(confirm).toHaveBeenCalledWith('쓰던 내용이 사라져요. 나갈까요?')
  expect(screen.getByLabelText('내용')).toHaveValue('국물이 진해요')
  confirm.mockRestore()
})

test('아무것도 쓰지 않았으면 묻지 않고 나간다', async () => {
  logIn()
  const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false)
  renderRoute('/restaurants/7/reviews/new')

  await screen.findByLabelText('내용')
  await userEvent.click(screen.getByRole('button', { name: '뒤로' }))

  await waitFor(() => expect(screen.queryByLabelText('내용')).not.toBeInTheDocument())
  expect(confirm).not.toHaveBeenCalled()
  confirm.mockRestore()
})
