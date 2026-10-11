import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { listPosts } from '@/api/post'
import { tokenStore } from '@/auth/token'
import { page } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'
import type { PostSummary } from '@/types/content'

vi.mock('@/api/post')
vi.mock('@/api/me')
vi.mock('@/api/notification')

const post = (over: Partial<PostSummary>): PostSummary => ({
  id: 1, type: 'GENERAL', pinned: false, title: '회사 앞 국밥집 후기', author: { id: 2, nickname: '파도타기', profileImageUrl: null },
  viewCount: 10, upCount: 5, downCount: 0, commentCount: 8, hidden: false, hasImage: false, createdAt: '2026-10-03T12:00:00', ...over,
})

beforeEach(() => {
  vi.mocked(listPosts).mockResolvedValue({
    pinned: [post({ id: 9, type: 'NOTICE', pinned: true, title: 'Called Shot 이용 안내', author: { id: 1, nickname: '운영자', profileImageUrl: null } })],
    posts: page([post({}), post({ id: 2, title: '<b>태그</b>는 글자 그대로', commentCount: 0 })], { totalPages: 3 }),
  })
})

afterEach(() => tokenStore.set(null))

test('고정 공지와 서신 목록(답신 수·발신인)을 보여 주고, 제목의 태그는 글자 그대로 둔다', async () => {
  renderRoute('/board')

  const notice = await screen.findByRole('link', { name: /Called Shot 이용 안내/ })
  expect(notice).toHaveAttribute('href', '/board/9')
  expect(within(notice).getByText('공지')).toBeInTheDocument()
  const first = screen.getByRole('link', { name: /회사 앞 국밥집 후기/ })
  expect(first).toHaveTextContent('파도타기')
  expect(within(first).getByLabelText('답신 8개')).toBeInTheDocument()
  expect(screen.getByText('<b>태그</b>는 글자 그대로')).toBeInTheDocument()
  expect(listPosts).toHaveBeenCalledWith({ q: undefined, field: 'title_content', page: 0 })
})

test('머리글은 교신이다', async () => {
  renderRoute('/board')

  expect(await screen.findByRole('heading', { name: '교신' })).toBeInTheDocument()
})

test('검색하면 주소에 검색어를 남기고 그 조건으로 다시 불러온다', async () => {
  renderRoute('/board')
  await userEvent.selectOptions(await screen.findByLabelText('검색 범위'), 'author')
  await userEvent.type(screen.getByLabelText('검색어'), '파도')
  await userEvent.click(screen.getByRole('button', { name: '검색' }))

  expect(listPosts).toHaveBeenLastCalledWith({ q: '파도', field: 'author', page: 0 })
})

test('다음 쪽으로 넘긴다', async () => {
  renderRoute('/board')
  await userEvent.click(await screen.findByRole('button', { name: '다음 쪽' }))

  expect(listPosts).toHaveBeenLastCalledWith({ q: undefined, field: 'title_content', page: 1 })
})

test('서신 쓰기는 로그인한 사람만 갈 수 있다', async () => {
  renderRoute('/board')
  await userEvent.click(await screen.findByRole('link', { name: '서신 쓰기' }))

  expect((await screen.findAllByRole('link', { name: '점등' })).map((a) => a.getAttribute('href'))).toContain(`/login?next=${encodeURIComponent('/board/new')}`)
})

test('noticeBadgeAndWriteButton: 공지는 금색 배지로, 서신 쓰기는 이름표만 있는 둥근 단추로 보인다', async () => {
  renderRoute('/board')

  const notice = await screen.findByRole('link', { name: /Called Shot 이용 안내/ })
  expect(within(notice).getByText('공지')).toHaveClass('text-gold')
  expect(within(notice).getByText('공지').closest('li')).toHaveClass('bg-glass-strong')
  expect(within(screen.getByRole('link', { name: /회사 앞 국밥집 후기/ })).getByLabelText('답신 8개')).toHaveClass('text-pink')
  const write = screen.getByRole('link', { name: '서신 쓰기' })
  expect(write).toHaveAttribute('aria-label', '서신 쓰기')
  expect(write).toHaveAttribute('href', '/board/new')
  expect(write).toHaveClass('rounded-full', 'fixed')
})

test('본문에 사진이 있는 서신만 사진 표시에 불이 켜진다', async () => {
  vi.mocked(listPosts).mockResolvedValue({
    pinned: [],
    posts: page([post({ id: 1, title: '사진 있는 서신', hasImage: true }), post({ id: 2, title: '글만 있는 서신' })]),
  })
  renderRoute('/board')

  const withImage = await screen.findByRole('link', { name: /사진 있는 서신/ })
  expect(within(withImage).getByRole('img', { name: '사진 있음' })).toBeInTheDocument()
  const textOnly = screen.getByRole('link', { name: /글만 있는 서신/ })
  expect(within(textOnly).queryByRole('img', { name: '사진 있음' })).not.toBeInTheDocument()
})
