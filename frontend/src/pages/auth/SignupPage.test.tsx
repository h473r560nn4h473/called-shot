import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import { confirmVerification, login, nicknameExists, requestVerification, signup } from '@/api/auth'
import { tokenStore } from '@/auth/token'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/auth')
vi.mock('@/api/me', () => ({ fetchMe: vi.fn(() => new Promise(() => {})) }))

beforeEach(() => {
  tokenStore.set(null)
  vi.mocked(requestVerification).mockResolvedValue()
  vi.mocked(confirmVerification).mockResolvedValue('verified-token')
  vi.mocked(nicknameExists).mockResolvedValue(false)
  vi.mocked(signup).mockResolvedValue()
  vi.mocked(login).mockResolvedValue({ accessToken: 'token-1', expiresIn: 1800 })
})

/** 첫 단계: 약관을 모두 동의하고 다음으로 */
async function agreeAll() {
  await userEvent.click(screen.getByLabelText('모두 동의'))
  await userEvent.click(screen.getByRole('button', { name: '다음' }))
}

test('전자우편 → 인증코드 → 비밀번호·별명 순서로 가입하고 바로 로그인한다', async () => {
  renderRoute('/signup')
  await agreeAll()

  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  expect(requestVerification).toHaveBeenCalledWith('me@calledshot.test', 'SIGNUP')

  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))
  expect(confirmVerification).toHaveBeenCalledWith('me@calledshot.test', 'SIGNUP', '123456')

  await userEvent.type(await screen.findByLabelText('비밀번호'), 'password1')
  await userEvent.type(screen.getByLabelText('비밀번호 확인'), 'password1')
  await userEvent.type(screen.getByLabelText('별명'), '별지기')
  await userEvent.click(screen.getByRole('button', { name: '가입하기' }))

  await waitFor(() => expect(tokenStore.get()).toBe('token-1'))
  expect(signup).toHaveBeenCalledWith({ verificationToken: 'verified-token', password: 'password1', nickname: '별지기', agreedToTerms: true })
  expect(login).toHaveBeenCalledWith('me@calledshot.test', 'password1')
})

test('가입은 됐는데 이어지는 점등이 실패하면 점등 화면에서 가입됐다고 알린다', async () => {
  vi.mocked(login).mockRejectedValue(new Error('Network Error'))
  renderRoute('/signup')
  await agreeAll()
  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))
  await userEvent.type(await screen.findByLabelText('비밀번호'), 'password1')
  await userEvent.type(screen.getByLabelText('비밀번호 확인'), 'password1')
  await userEvent.type(screen.getByLabelText('별명'), '별지기')

  await userEvent.click(screen.getByRole('button', { name: '가입하기' }))

  expect(await screen.findByText('성좌 등록을 마쳤어요. 점등해 주세요.')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '점등' })).toBeInTheDocument()
})

test('비밀번호 규칙에 맞지 않으면 보내기 전에 알려 준다', async () => {
  renderRoute('/signup')
  await agreeAll()
  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))

  await userEvent.type(await screen.findByLabelText('비밀번호'), 'short')
  await userEvent.type(screen.getByLabelText('별명'), '별지기')
  await userEvent.click(screen.getByRole('button', { name: '가입하기' }))

  expect(await screen.findByText(/영문과 숫자를 모두 포함/)).toBeInTheDocument()
  expect(signup).not.toHaveBeenCalled()
})

test('이미 쓰는 별명이면 알려 준다', async () => {
  vi.mocked(nicknameExists).mockResolvedValue(true)
  renderRoute('/signup')
  await agreeAll()
  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))

  await userEvent.type(await screen.findByLabelText('비밀번호'), 'password1')
  await userEvent.type(screen.getByLabelText('비밀번호 확인'), 'password1')
  await userEvent.type(screen.getByLabelText('별명'), '별지기')
  await userEvent.click(screen.getByRole('button', { name: '가입하기' }))

  expect(await screen.findByText('이미 쓰고 있는 별명이에요.')).toBeInTheDocument()
  expect(signup).not.toHaveBeenCalled()
})

test('stepsShowDoneMark', async () => {
  renderRoute('/signup')
  await agreeAll()
  expect(screen.getAllByText('✓')).toHaveLength(1)

  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))

  await waitFor(() => expect(screen.getAllByText('✓')).toHaveLength(2))
})

test('비밀번호 확인이 다르면 보내기 전에 알려 준다', async () => {
  renderRoute('/signup')
  await agreeAll()
  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))

  await userEvent.type(await screen.findByLabelText('비밀번호'), 'password1')
  await userEvent.type(screen.getByLabelText('비밀번호 확인'), 'password2')
  await userEvent.type(screen.getByLabelText('별명'), '별지기')
  await userEvent.click(screen.getByRole('button', { name: '가입하기' }))

  expect(await screen.findByText('비밀번호가 서로 달라요.')).toBeInTheDocument()
  expect(signup).not.toHaveBeenCalled()
})

test('비밀번호 확인은 칸을 벗어날 때 처음 알려 주고, 고치면 바로 사라진다', async () => {
  renderRoute('/signup')
  await agreeAll()
  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))

  await userEvent.type(await screen.findByLabelText('비밀번호'), 'password1')
  const confirm = screen.getByLabelText('비밀번호 확인')
  await userEvent.type(confirm, 'password')
  // 치는 동안에는 조용하다
  expect(screen.queryByText('비밀번호가 서로 달라요.')).not.toBeInTheDocument()

  await userEvent.tab()
  expect(screen.getByText('비밀번호가 서로 달라요.')).toBeInTheDocument()

  await userEvent.type(confirm, '1')
  expect(screen.queryByText('비밀번호가 서로 달라요.')).not.toBeInTheDocument()
  expect(signup).not.toHaveBeenCalled()
})

test('비밀번호 규칙도 칸을 벗어날 때 알려 주고, 빈 칸을 지나치기만 하면 알리지 않는다', async () => {
  renderRoute('/signup')
  await agreeAll()
  await userEvent.type(screen.getByLabelText('전자우편'), 'me@calledshot.test')
  await userEvent.click(screen.getByRole('button', { name: '인증코드 받기' }))
  await userEvent.type(await screen.findByLabelText('인증코드'), '123456')
  await userEvent.click(screen.getByRole('button', { name: '확인' }))

  const password = await screen.findByLabelText('비밀번호')
  await userEvent.click(password)
  await userEvent.tab()
  expect(password).not.toHaveAttribute('aria-invalid')

  await userEvent.type(password, 'short')
  await userEvent.tab()
  expect(password).toHaveAttribute('aria-invalid', 'true')
})


test('약관 단계는 약관마다 본문 상자와 동의 칸이 있고 넷 다 체크해야 넘어간다', async () => {
  renderRoute('/signup')

  for (const name of ['이용약관 (필수) 본문', '개인정보 수집·이용 (필수) 본문', '위치기반서비스 이용약관 (필수) 본문']) {
    expect(screen.getByRole('region', { name })).toBeInTheDocument()
  }
  const next = screen.getByRole('button', { name: '다음' })
  expect(next).toBeDisabled()
  await userEvent.click(screen.getByRole('checkbox', { name: '만 14세 이상입니다 (필수)' }))
  await userEvent.click(screen.getByRole('checkbox', { name: '이용약관에 동의합니다' }))
  await userEvent.click(screen.getByRole('checkbox', { name: '개인정보 수집·이용에 동의합니다' }))
  expect(next).toBeDisabled()
  await userEvent.click(screen.getByRole('checkbox', { name: '위치기반서비스 이용약관에 동의합니다' }))
  expect(screen.getByRole('checkbox', { name: '모두 동의' })).toBeChecked()
  await userEvent.click(next)

  expect(screen.getByLabelText('전자우편')).toBeInTheDocument()
})
