import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { deleteComment, fetchComments, writeComment } from '@/api/comment'
import { tokenStore } from '@/auth/token'
import CommentThread from '@/components/comments/CommentThread'
import { logIn, ME, page } from '@/test/fixtures'
import { renderWithProviders } from '@/test/renderRoute'
import type { Comment } from '@/types/content'

vi.mock('@/api/comment')
vi.mock('@/api/report')
vi.mock('@/api/me')

const comment = (over: Partial<Comment>): Comment => ({
  id: 10, author: { id: 2, nickname: '파도타기', profileImageUrl: null }, mentionNickname: null, content: '맛있어 보여요',
  deleted: false, createdAt: '2026-10-03T12:00:00', updatedAt: '2026-10-03T12:00:00', replies: [], ...over,
})

const TARGET = { kind: 'reviews', id: 1 } as const

beforeEach(() => {
  vi.mocked(fetchComments).mockResolvedValue(page([
    comment({ replies: [comment({ id: 11, content: '저도 가 봤어요', mentionNickname: '파도타기', author: { id: ME.id, nickname: ME.nickname, profileImageUrl: null } })] }),
    comment({ id: 12, deleted: true, author: null, content: null }),
  ]))
})

afterEach(() => tokenStore.set(null))

test('답신과 답신, 지워진 답신 자리를 보여 준다', async () => {
  renderWithProviders(<CommentThread target={TARGET} />)

  expect(await screen.findByText('맛있어 보여요')).toBeInTheDocument()
  expect(screen.getByText('저도 가 봤어요')).toBeInTheDocument()
  expect(screen.getByText('@파도타기')).toBeInTheDocument()
  expect(screen.getByText('지워진 답신이에요.')).toBeInTheDocument()
  expect(fetchComments).toHaveBeenCalledWith(TARGET, 0)
})

test('로그인하면 답신을 쓸 수 있다', async () => {
  logIn()
  vi.mocked(writeComment).mockResolvedValue(comment({ id: 13 }))
  renderWithProviders(<CommentThread target={TARGET} />)

  await userEvent.type(await screen.findByLabelText('답신 쓰기'), '저도요')
  await userEvent.click(screen.getByRole('button', { name: '등록' }))

  expect(writeComment).toHaveBeenCalledWith(TARGET, '저도요')
})

test('답신은 고른 답신 아래에 단다', async () => {
  logIn()
  vi.mocked(writeComment).mockResolvedValue(comment({ id: 14 }))
  renderWithProviders(<CommentThread target={TARGET} />)

  const root = (await screen.findByText('맛있어 보여요')).closest('li')!
  await userEvent.click(within(root).getAllByRole('button', { name: '답신' })[0])
  await userEvent.type(screen.getByLabelText('답신에 답신 쓰기'), '네')
  await userEvent.click(screen.getByRole('button', { name: '답신 등록' }))

  expect(writeComment).toHaveBeenCalledWith(TARGET, '네', 10)
})

test('내 답신은 지울 수 있다', async () => {
  logIn()
  vi.mocked(deleteComment).mockResolvedValue()
  vi.spyOn(window, 'confirm').mockReturnValue(true)
  renderWithProviders(<CommentThread target={TARGET} />)

  const mine = (await screen.findByText('저도 가 봤어요')).closest('li')!
  await userEvent.click(within(mine).getByRole('button', { name: '삭제' }))

  expect(deleteComment).toHaveBeenCalledWith(11)
})

test('로그인하지 않았으면 쓰기 칸 대신 로그인 안내를 보여 준다', async () => {
  renderWithProviders(<CommentThread target={TARGET} />)

  expect(await screen.findByRole('link', { name: /점등/ })).toBeInTheDocument()
  expect(screen.queryByLabelText('답신 쓰기')).not.toBeInTheDocument()
})
