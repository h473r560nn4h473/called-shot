import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError } from 'axios'
import { afterEach, expect, test, vi } from 'vitest'
import { authClient } from '@/api/client'
import { tokenStore } from '@/auth/token'
import { ME } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/notification')
vi.mock('@/api/post')
vi.mock('@/api/me', () => ({ fetchMe: vi.fn(async () => ME) }))

afterEach(() => {
  tokenStore.set(null)
  vi.restoreAllMocks()
})

test('점등하면 닉네임을 눌러 성좌·소등 메뉴를 열고, 소등하면 다시 점등 자리로 돌아간다', async () => {
  vi.spyOn(authClient, 'post').mockResolvedValue({})
  tokenStore.set('token')
  renderRoute('/board')
  const nav = screen.getByRole('navigation', { name: '주요 메뉴' })

  const opener = await within(nav).findByRole('button', { name: /별지기/ })
  expect(opener).toHaveAttribute('aria-expanded', 'false')
  await userEvent.click(opener)
  const menu = within(nav).getByRole('menu')
  expect(within(menu).getByRole('menuitem', { name: '성좌' })).toHaveAttribute('href', '/me')

  await userEvent.keyboard('{Escape}')
  expect(within(nav).queryByRole('menu')).not.toBeInTheDocument()
  expect(opener).toHaveFocus()

  await userEvent.click(opener)
  await userEvent.click(within(nav).getByRole('menuitem', { name: '소등' }))
  expect(authClient.post).toHaveBeenCalledWith('/auth/logout')
  expect(await within(nav).findByRole('link', { name: '점등' })).toHaveAttribute('href', '/login?next=%2Fboard')
})

test('소등 요청이 서버에 닿지 못하면 점등한 채로 두고 알린다', async () => {
  vi.spyOn(authClient, 'post').mockRejectedValue(new AxiosError('Network Error', 'ERR_NETWORK'))
  const alert = vi.spyOn(window, 'alert').mockImplementation(() => {})
  tokenStore.set('token')
  renderRoute('/board')
  const nav = screen.getByRole('navigation', { name: '주요 메뉴' })

  await userEvent.click(await within(nav).findByRole('button', { name: /별지기/ }))
  await userEvent.click(within(nav).getByRole('menuitem', { name: '소등' }))

  await vi.waitFor(() => expect(alert).toHaveBeenCalledWith('소등하지 못했어요. 연결을 확인하고 다시 눌러 주세요.'))
  expect(tokenStore.get()).toBe('token')
  expect(within(nav).getByRole('button', { name: /별지기/ })).toBeInTheDocument()
})
