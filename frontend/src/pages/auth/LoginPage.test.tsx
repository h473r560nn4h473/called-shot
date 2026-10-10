import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, AxiosHeaders } from 'axios'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { login } from '@/api/auth'
import { tokenStore } from '@/auth/token'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/auth')
vi.mock('@/api/me', () => ({ fetchMe: vi.fn(() => new Promise(() => {})) }))

function serverError(status: number, code: string, message: string) {
  const config = { headers: new AxiosHeaders() }
  return new AxiosError('fail', 'ERR', config, null, { data: { code, message, fieldErrors: [] }, status, statusText: '', headers: {}, config })
}

beforeEach(() => tokenStore.set(null))
afterEach(() => vi.mocked(login).mockReset())

test('전자우편·비밀번호로 로그인하면 토큰을 받고 뽑기 화면으로 간다', async () => {
  vi.mocked(login).mockResolvedValue({ accessToken: 'token-1', expiresIn: 1800 })
  renderRoute('/login')

  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.type(screen.getByLabelText('비밀번호'), 'password1')
  await userEvent.click(screen.getByRole('button', { name: '점등' }))

  await waitFor(() => expect(tokenStore.get()).toBe('token-1'))
  expect(login).toHaveBeenCalledWith('me@calledshot.test', 'password1')
})

test('로그인에 실패하면 서버가 준 안내를 보여 준다', async () => {
  vi.mocked(login).mockRejectedValue(serverError(401, 'INVALID_CREDENTIALS', '전자우편 또는 비밀번호가 올바르지 않습니다.'))
  renderRoute('/login')

  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.type(screen.getByLabelText('비밀번호'), 'wrong1234')
  await userEvent.click(screen.getByRole('button', { name: '점등' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('전자우편 또는 비밀번호가 올바르지 않습니다.')
  expect(tokenStore.get()).toBeNull()
})

test('외부 로그인 버튼은 서버의 외부 로그인 시작 주소로 간다', () => {
  renderRoute('/login')

  expect(screen.getByRole('link', { name: /카카오/ })).toHaveAttribute('href', '/api/oauth2/authorization/kakao')
  expect(screen.getByRole('link', { name: /네이버/ })).toHaveAttribute('href', '/api/oauth2/authorization/naver')
  expect(screen.getByRole('link', { name: /구글/ })).toHaveAttribute('href', '/api/oauth2/authorization/google')
})

test('외부 로그인이 정지 계정으로 실패해 돌아오면 이유를 알려 준다', () => {
  renderRoute('/login?error=suspended')

  expect(screen.getByRole('alert')).toHaveTextContent('이용이 정지된 계정')
})

test('socialButtonsKeepBrandColors', () => {
  renderRoute('/login')

  expect(screen.getByRole('link', { name: /카카오/ })).toHaveClass('bg-[#FEE500]')
  expect(screen.getByRole('link', { name: /네이버/ })).toHaveClass('bg-[#03C75A]')
  const google = screen.getByRole('link', { name: /구글/ })
  expect(google).toHaveClass('bg-white')
  expect(google).toHaveClass('border-[#dadce0]')
})

test('brandShowsCalledShot', () => {
  renderRoute('/login')

  // 위쪽 메뉴에도 같은 글자가 있어서 로그인 화면 안쪽의 큰 로고 글자를 찾는다
  const brand = screen.getAllByText('Called Shot').filter((el) => el.classList.contains('text-xl'))
  expect(brand).toHaveLength(1)
  expect(brand[0]).toHaveClass('font-logo')
  expect(screen.getByRole('link', { name: '비밀번호 찾기' })).toBeInTheDocument()
})
