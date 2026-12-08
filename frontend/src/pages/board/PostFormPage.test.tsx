import { fireEvent, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { fetchComments } from '@/api/comment'
import { editPost, fetchPost, uploadPostImage, writePost } from '@/api/post'
import { tokenStore } from '@/auth/token'
import { logIn, ME, page } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'
import type { PostDetail } from '@/types/content'

vi.mock('@/api/post')
vi.mock('@/api/comment')
vi.mock('@/api/me')
vi.mock('@/api/notification')

const saved = (over: Partial<PostDetail> = {}): PostDetail => ({
  id: 5, type: 'GENERAL', pinned: false, title: '점심 추천', contentHtml: '<p>국밥</p><p><img src="/uploads/post/a.jpg"></p>',
  author: { id: ME.id, nickname: ME.nickname, profileImageUrl: null }, viewCount: 0, upCount: 0, downCount: 0, myVote: null,
  commentCount: 0, hidden: false, createdAt: '2026-10-03T12:00:00', updatedAt: '2026-10-03T12:00:00', ...over,
})

beforeEach(() => {
  logIn()
  vi.mocked(fetchComments).mockResolvedValue(page([]))
})

afterEach(() => tokenStore.set(null))

test('제목과 본문, 사진을 담아 글을 올리고 글로 간다', async () => {
  vi.mocked(uploadPostImage).mockResolvedValue({ id: 1, url: '/uploads/post/b.jpg' })
  vi.mocked(writePost).mockResolvedValue(saved({ id: 6 }))
  vi.mocked(fetchPost).mockResolvedValue(saved({ id: 6 }))
  renderRoute('/board/new')

  await userEvent.type(await screen.findByLabelText('제목'), '점심 추천')
  await userEvent.type(screen.getByLabelText('본문'), '국밥')
  await userEvent.upload(screen.getByLabelText('사진 넣기'), new File(['p'], 'p.jpg', { type: 'image/jpeg' }))
  expect(await screen.findByRole('img', { name: '넣은 사진 1' })).toHaveAttribute('src', '/uploads/post/b.jpg')
  await userEvent.click(screen.getByRole('button', { name: '서신 올리기' }))

  expect(writePost).toHaveBeenCalledWith({ type: 'GENERAL', title: '점심 추천', contentHtml: '<p>국밥</p><p><img src="/uploads/post/b.jpg"></p>', pinned: false })
  expect(await screen.findByRole('heading', { name: '점심 추천' })).toBeInTheDocument()
})

test('올리기 버튼은 다른 쓰기 화면처럼 아래에 하나만 있다', async () => {
  renderRoute('/board/new')
  await screen.findByLabelText('제목')

  expect(screen.getAllByRole('button', { name: /올리기/ })).toHaveLength(1)
})

test('제목·본문이 비면 보내기 전에 알려 준다', async () => {
  renderRoute('/board/new')
  await userEvent.click(await screen.findByRole('button', { name: '서신 올리기' }))

  expect(screen.getByText('제목을 적어 주세요.')).toBeInTheDocument()
  expect(screen.getByText('본문을 적어 주세요.')).toBeInTheDocument()
  expect(writePost).not.toHaveBeenCalled()
})

test('관리자는 공지만 올리고 상단에 고정할 수 있다', async () => {
  logIn({ ...ME, role: 'ADMIN' })
  vi.mocked(writePost).mockResolvedValue(saved({ id: 7, type: 'NOTICE' }))
  vi.mocked(fetchPost).mockResolvedValue(saved({ id: 7, type: 'NOTICE' }))
  renderRoute('/board/new')

  await userEvent.click(await screen.findByRole('checkbox', { name: '목록 맨 위에 고정' }))
  await userEvent.type(screen.getByLabelText('제목'), '안내')
  await userEvent.type(screen.getByLabelText('본문'), '공지입니다')
  await userEvent.click(screen.getByRole('button', { name: '서신 올리기' }))

  expect(writePost).toHaveBeenCalledWith({ type: 'NOTICE', title: '안내', contentHtml: '<p>공지입니다</p>', pinned: true })
})

test('내 글을 고치면 저장된 본문과 사진을 채워 둔다', async () => {
  vi.mocked(fetchPost).mockResolvedValue(saved())
  vi.mocked(editPost).mockResolvedValue(saved())
  renderRoute('/board/5/edit')

  expect(await screen.findByLabelText('본문')).toHaveValue('국밥')
  await userEvent.clear(screen.getByLabelText('제목'))
  await userEvent.type(screen.getByLabelText('제목'), '점심 추천(수정)')
  await userEvent.click(screen.getByRole('button', { name: '고친 서신 올리기' }))

  expect(editPost).toHaveBeenCalledWith(5, { title: '점심 추천(수정)', contentHtml: '<p>국밥</p><p><img src="/uploads/post/a.jpg"></p>', pinned: false })
})

test('본문 중간의 커서 자리에 사진을 넣는다', async () => {
  vi.mocked(uploadPostImage).mockResolvedValue({ id: 1, url: '/uploads/post/b.jpg' })
  vi.mocked(writePost).mockResolvedValue(saved({ id: 6 }))
  vi.mocked(fetchPost).mockResolvedValue(saved({ id: 6 }))
  renderRoute('/board/new')

  await userEvent.type(await screen.findByLabelText('제목'), '사진 사이')
  const body = screen.getByLabelText('본문') as HTMLTextAreaElement
  await userEvent.type(body, '첫 문단{enter}{enter}둘째 문단')
  body.setSelectionRange(4, 4)
  fireEvent.keyUp(body)
  await userEvent.upload(screen.getByLabelText('사진 넣기'), new File(['p'], 'p.jpg', { type: 'image/jpeg' }))
  expect(await screen.findByRole('img', { name: '넣은 사진 1' })).toBeInTheDocument()
  expect(screen.getByLabelText('본문 이어 쓰기 2')).toHaveValue('둘째 문단')
  await userEvent.click(screen.getByRole('button', { name: '서신 올리기' }))

  expect(writePost).toHaveBeenCalledWith({ type: 'GENERAL', title: '사진 사이', contentHtml: '<p>첫 문단</p><p><img src="/uploads/post/b.jpg"></p><p>둘째 문단</p>', pinned: false })
})
