import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { fetchComments } from '@/api/comment'
import { deletePost, fetchPost, votePost } from '@/api/post'
import { tokenStore } from '@/auth/token'
import { logIn, ME, page } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'
import type { PostDetail } from '@/types/content'

vi.mock('@/api/post')
vi.mock('@/api/comment')
vi.mock('@/api/report')
vi.mock('@/api/me')
vi.mock('@/api/notification')

const detail = (over: Partial<PostDetail> = {}): PostDetail => ({
  id: 3, type: 'GENERAL', pinned: false, title: '비 오는 날 추천 메뉴', contentHtml: '<p>칼국수 어때요</p>',
  author: { id: 2, nickname: '파도타기', profileImageUrl: null }, viewCount: 12, upCount: 2, downCount: 0, myVote: null,
  commentCount: 0, hidden: false, createdAt: '2026-10-03T12:00:00', updatedAt: '2026-10-03T12:00:00', ...over,
})

beforeEach(() => {
  vi.mocked(fetchPost).mockResolvedValue(detail())
  vi.mocked(fetchComments).mockResolvedValue(page([]))
})

afterEach(() => tokenStore.set(null))

test('머리글은 교신이다', async () => {
  renderRoute('/board/3')

  expect(await screen.findByRole('heading', { name: '교신' })).toBeInTheDocument()
})

test('제목·발신인·본문과 답신을 보여 준다', async () => {
  renderRoute('/board/3')

  expect(await screen.findByRole('heading', { name: '비 오는 날 추천 메뉴' })).toBeInTheDocument()
  expect(screen.getByText('파도타기')).toBeInTheDocument()
  expect(screen.getByText('칼국수 어때요')).toBeInTheDocument()
  expect(await screen.findByText('첫 답신을 남겨 보세요.')).toBeInTheDocument()
})

test('추천하면 바뀐 수를 보여 준다', async () => {
  logIn()
  vi.mocked(votePost).mockResolvedValue({ upCount: 3, downCount: 0, myVote: 'UP' })
  renderRoute('/board/3')
  await userEvent.click(await screen.findByRole('button', { name: '추천 2' }))

  expect(votePost).toHaveBeenCalledWith(3, 'UP')
  expect(await screen.findByRole('button', { name: '추천 3' })).toHaveAttribute('aria-pressed', 'true')
})

test('내 서신은 고치거나 지울 수 있고, 지우면 목록으로 간다', async () => {
  logIn()
  vi.mocked(fetchPost).mockResolvedValue(detail({ author: { id: ME.id, nickname: ME.nickname, profileImageUrl: null } }))
  vi.mocked(deletePost).mockResolvedValue()
  vi.spyOn(window, 'confirm').mockReturnValue(true)
  renderRoute('/board/3')

  expect(await screen.findByRole('link', { name: '고치기' })).toHaveAttribute('href', '/board/3/edit')
  await userEvent.click(screen.getByRole('button', { name: '지우기' }))
  expect(deletePost).toHaveBeenCalledWith(3)
})

test('신고로 숨겨진 내 서신은 안내를 보여 주고 답신은 부르지 않는다', async () => {
  logIn()
  vi.mocked(fetchPost).mockResolvedValue(detail({ hidden: true, author: { id: ME.id, nickname: ME.nickname, profileImageUrl: null } }))
  renderRoute('/board/3')

  expect(await screen.findByText(/숨겨진 서신이에요/)).toBeInTheDocument()
  expect(fetchComments).not.toHaveBeenCalled()
})

test('새로고침 직후 비회원으로 받은 서신도 세션이 돌아오면 내 표를 다시 보여 준다', async () => {
  vi.mocked(fetchPost).mockResolvedValueOnce(detail()).mockResolvedValue(detail({ myVote: 'UP', upCount: 2 }))
  renderRoute('/board/3')
  expect(await screen.findByRole('button', { name: '추천 2' })).toHaveAttribute('aria-pressed', 'false')

  logIn()

  await waitFor(() => expect(screen.getByRole('button', { name: '추천 2' })).toHaveAttribute('aria-pressed', 'true'))
})

test('관리자는 일반 서신에 답신·신고·추천하지 않고 수만 본다', async () => {
  logIn({ ...ME, role: 'ADMIN' })
  renderRoute('/board/3')

  expect(await screen.findByLabelText('추천 2')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: /추천/ })).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: '서신 신고' })).not.toBeInTheDocument()
  expect(await screen.findByText('첫 답신을 남겨 보세요.')).toBeInTheDocument()
  expect(screen.queryByLabelText('답신 쓰기')).not.toBeInTheDocument()
})

test('관리자도 공지 아래에는 답신을 쓸 수 있다', async () => {
  logIn({ ...ME, role: 'ADMIN' })
  vi.mocked(fetchPost).mockResolvedValue(detail({ type: 'NOTICE' }))
  renderRoute('/board/3')

  expect(await screen.findByLabelText('답신 쓰기')).toBeInTheDocument()
})

test('번호가 아닌 주소는 없는 페이지로 알린다', async () => {
  renderRoute('/board/abc')

  expect(await screen.findByText('페이지를 찾을 수 없어요')).toBeInTheDocument()
  expect(fetchPost).not.toHaveBeenCalled()
})
