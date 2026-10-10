import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { fetchNotifications, readAllNotifications, readNotification, unreadNotificationCount } from '@/api/notification'
import { fetchPost } from '@/api/post'
import { tokenStore } from '@/auth/token'
import { logIn, page } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'
import type { AppNotification } from '@/types/content'

vi.mock('@/api/notification')
vi.mock('@/api/post')
vi.mock('@/api/comment')
vi.mock('@/api/me')

const notification = (over: Partial<AppNotification>): AppNotification => ({
  id: 1, type: 'COMMENT', message: '파도타기님이 회원님의 글에 댓글을 남겼어요.', actor: null,
  destination: { type: 'POST', id: 3 }, read: false, createdAt: '2026-10-03T12:00:00', ...over,
})

beforeEach(() => {
  logIn()
  vi.mocked(unreadNotificationCount).mockResolvedValue(2)
  vi.mocked(fetchNotifications).mockResolvedValue(page([
    notification({}),
    notification({ id: 2, type: 'ACCOUNT_SUSPENDED', message: '운영 정책에 따라 계정 이용이 정지됐어요.', destination: null, read: true }),
  ]))
  vi.mocked(readNotification).mockResolvedValue()
  vi.mocked(readAllNotifications).mockResolvedValue()
})

afterEach(() => tokenStore.set(null))

test('종에 읽지 않은 알림 수를 보여 준다', async () => {
  renderRoute('/board')

  expect(await screen.findByRole('link', { name: '알림 2개 안 읽음' })).toHaveAttribute('href', '/notifications')
})

test('알림을 누르면 읽음으로 바꾸고 그 화면으로 간다', async () => {
  vi.mocked(fetchPost).mockReturnValue(new Promise(() => {}))
  renderRoute('/notifications')
  await userEvent.click(await screen.findByRole('button', { name: /댓글을 남겼어요/ }))

  expect(readNotification).toHaveBeenCalledWith(1)
  await waitFor(() => expect(fetchPost).toHaveBeenCalledWith(3))
})

test('모두 읽음', async () => {
  renderRoute('/notifications')
  await userEvent.click(await screen.findByRole('button', { name: '모두 읽음' }))

  expect(readAllNotifications).toHaveBeenCalled()
})

test('로그인하지 않았으면 로그인으로 안내한다', async () => {
  tokenStore.set(null)
  renderRoute('/notifications')

  expect((await screen.findAllByRole('link', { name: '점등' })).map((a) => a.getAttribute('href'))).toContain('/login?next=%2Fnotifications')
})
