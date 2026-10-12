import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { withdraw } from '@/api/me'
import { tokenStore } from '@/auth/token'
import { logIn, ME } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/me')
vi.mock('@/api/notification')

afterEach(() => tokenStore.set(null))

test('소멸하면 끝났다는 화면을 띄우고, 확인을 눌러야 첫 화면으로 간다', async () => {
  vi.mocked(withdraw).mockResolvedValue()
  logIn({ ...ME, email: null, hasPassword: false, socialProviders: ['kakao'] })
  renderRoute('/me/withdraw')

  await userEvent.type(await screen.findByLabelText(/소멸합니다/), '소멸합니다')
  await userEvent.click(screen.getByRole('button', { name: '소멸' }))

  expect(withdraw).toHaveBeenCalledWith({ confirmation: '소멸합니다' })
  expect(await screen.findByText('당신의 성좌가 소멸했습니다.')).toBeInTheDocument()
  expect(tokenStore.get()).toBeNull()
  expect(screen.queryByText('점등이 필요해요')).not.toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: '확인' }))
  expect(await screen.findByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
})
