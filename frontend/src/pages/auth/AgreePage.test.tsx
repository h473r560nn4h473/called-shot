import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { listPosts } from '@/api/post'
import { agreeToTerms, myReviews, withdraw } from '@/api/me'
import { tokenStore } from '@/auth/token'
import { logIn, ME, page } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/me')
vi.mock('@/api/post')
vi.mock('@/api/notification')

beforeEach(() => {
  logIn({ ...ME, email: null, hasPassword: false, socialProviders: ['kakao'], termsAgreed: false })
  vi.mocked(listPosts).mockResolvedValue({ notices: [], posts: page([]) } as never)
  vi.mocked(agreeToTerms).mockResolvedValue()
  vi.mocked(withdraw).mockResolvedValue()
})

afterEach(() => tokenStore.set(null))

test('약관에 동의하지 않은 회원은 다른 화면으로 가도 동의 화면으로 온다', async () => {
  renderRoute('/board')

  expect(await screen.findByRole('heading', { name: '약관 동의' })).toBeInTheDocument()
})

test('동의 화면에서도 약관 페이지는 열린다', async () => {
  renderRoute('/privacy')

  expect(await screen.findByRole('heading', { name: '개인정보처리방침' })).toBeInTheDocument()
  expect(screen.queryByRole('heading', { name: '약관 동의' })).not.toBeInTheDocument()
})

test('모두 동의해야 시작할 수 있고 동의하면 기록한다', async () => {
  renderRoute('/agree')

  const start = await screen.findByRole('button', { name: '동의하고 시작' })
  expect(start).toBeDisabled()
  await userEvent.click(screen.getByLabelText('모두 동의'))
  await userEvent.click(start)

  await waitFor(() => expect(agreeToTerms).toHaveBeenCalled())
})

test('동의하지 않으면 확인 뒤 소멸한다', async () => {
  vi.spyOn(window, 'confirm').mockReturnValue(true)
  renderRoute('/agree')

  await userEvent.click(await screen.findByRole('button', { name: '동의하지 않음' }))

  await waitFor(() => expect(withdraw).toHaveBeenCalledWith({ confirmation: '소멸합니다' }))
  expect(tokenStore.get()).toBeNull()
})

test('비밀번호가 있는 회원이 동의하지 않으면 소멸 화면으로 간다', async () => {
  logIn({ ...ME, termsAgreed: false })
  vi.mocked(myReviews).mockResolvedValue(page([]))
  renderRoute('/agree')

  await userEvent.click(await screen.findByRole('button', { name: '동의하지 않음' }))

  expect(await screen.findByLabelText('비밀번호')).toBeInTheDocument()
  expect(withdraw).not.toHaveBeenCalled()
})
