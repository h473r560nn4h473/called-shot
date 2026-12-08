import { act, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { nicknameExists } from '@/api/auth'
import { changeNickname, changeProfileImage, fetchMe, removeProfileImage } from '@/api/me'
import { tokenStore } from '@/auth/token'
import { logIn, ME } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'
import { SAVED_SHOWN_MS } from '@/pages/me/MeSubPages'

vi.mock('@/api/me')
vi.mock('@/api/auth')
vi.mock('@/api/notification')

const photo = () => new File(['p'], 'me.png', { type: 'image/png' })
const saveButton = () => screen.getByRole('button', { name: /저장/ })

beforeEach(() => {
  Object.assign(URL, { createObjectURL: vi.fn(() => 'blob:preview'), revokeObjectURL: vi.fn() })
  vi.mocked(nicknameExists).mockResolvedValue(false)
  vi.mocked(changeNickname).mockResolvedValue(ME)
  vi.mocked(changeProfileImage).mockResolvedValue(ME)
  vi.mocked(removeProfileImage).mockResolvedValue()
})

afterEach(() => {
  vi.useRealTimers()
  tokenStore.set(null)
})

async function openProfile(me = ME) {
  logIn(me)
  renderRoute('/me/profile')
  await screen.findByLabelText('별명')
}

test('아무것도 바꾸지 않으면 저장을 누를 수 없다', async () => {
  await openProfile()
  expect(saveButton()).toBeDisabled()
})

test('별명을 바꿔 저장하면 버튼이 저장했다고 바뀌어 잠시 눌리지 않다가 저장으로 돌아간다', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
  await openProfile()
  await user.clear(screen.getByLabelText('별명'))
  await user.type(screen.getByLabelText('별명'), '새별')
  vi.mocked(fetchMe).mockResolvedValue({ ...ME, nickname: '새별' })
  await user.click(saveButton())

  expect(changeNickname).toHaveBeenCalledWith('새별')
  const saved = await screen.findByRole('button', { name: /저장했어요/ })
  expect(saved).toBeDisabled()
  expect(screen.getByRole('status')).toHaveTextContent('저장했어요')

  act(() => vi.advanceTimersByTime(SAVED_SHOWN_MS))
  expect(saveButton()).toHaveTextContent(/^저장$/)
  expect(saveButton()).toBeDisabled()
  expect(screen.getByLabelText('별명')).toHaveValue('새별')
})

test('사진은 고를 때 올리지 않고 저장을 눌러야 별명과 함께 올린다', async () => {
  await openProfile()
  const file = photo()
  await userEvent.upload(screen.getByLabelText('사진 바꾸기'), file)

  expect(changeProfileImage).not.toHaveBeenCalled()
  expect(screen.getByAltText('대표 사진')).toHaveAttribute('src', 'blob:preview')

  await userEvent.clear(screen.getByLabelText('별명'))
  await userEvent.type(screen.getByLabelText('별명'), '새별')
  await userEvent.click(saveButton())

  expect(changeNickname).toHaveBeenCalledWith('새별')
  expect(changeProfileImage).toHaveBeenCalledWith(file)
  expect(await screen.findByRole('button', { name: /저장했어요/ })).toBeDisabled()
})

test('사진만 바꿔도 저장할 수 있고 별명은 보내지 않는다', async () => {
  await openProfile()
  await userEvent.upload(screen.getByLabelText('사진 바꾸기'), photo())
  await userEvent.click(saveButton())

  expect(changeProfileImage).toHaveBeenCalledTimes(1)
  expect(changeNickname).not.toHaveBeenCalled()
  expect(nicknameExists).not.toHaveBeenCalled()
  expect(await screen.findByRole('button', { name: /저장했어요/ })).toBeInTheDocument()
})

test('지우기도 저장을 눌러야 지운다', async () => {
  await openProfile({ ...ME, profileImageUrl: '/images/me.png' })
  await userEvent.click(screen.getByRole('button', { name: '지우기' }))

  expect(removeProfileImage).not.toHaveBeenCalled()
  expect(screen.queryByAltText('대표 사진')).not.toBeInTheDocument()

  await userEvent.click(saveButton())
  expect(removeProfileImage).toHaveBeenCalledTimes(1)
})

test('별명을 이미 누가 쓰고 있으면 사진도 올리지 않고 버튼 아래에 알린다', async () => {
  vi.mocked(nicknameExists).mockResolvedValue(true)
  await openProfile()
  await userEvent.upload(screen.getByLabelText('사진 바꾸기'), photo())
  await userEvent.clear(screen.getByLabelText('별명'))
  await userEvent.type(screen.getByLabelText('별명'), '남의별')
  await userEvent.click(saveButton())

  expect(await screen.findByRole('alert')).toHaveTextContent('이미 쓰고 있는 별명이에요.')
  expect(changeNickname).not.toHaveBeenCalled()
  expect(changeProfileImage).not.toHaveBeenCalled()
  expect(saveButton()).toBeEnabled()
})

test('별명은 바뀌고 사진에서 실패하면 사진 실패만 알리고 사진은 다시 저장할 수 있다', async () => {
  vi.mocked(changeProfileImage).mockRejectedValueOnce(new Error('boom'))
  await openProfile()
  await userEvent.upload(screen.getByLabelText('사진 바꾸기'), photo())
  await userEvent.clear(screen.getByLabelText('별명'))
  await userEvent.type(screen.getByLabelText('별명'), '새별')
  vi.mocked(fetchMe).mockResolvedValue({ ...ME, nickname: '새별' })
  await userEvent.click(saveButton())

  expect(await screen.findByRole('alert')).toHaveTextContent('사진을 바꾸지 못했어요.')
  expect(changeNickname).toHaveBeenCalledTimes(1)
  await userEvent.click(saveButton())
  expect(changeProfileImage).toHaveBeenCalledTimes(2)
  expect(changeNickname).toHaveBeenCalledTimes(1)
})

test('저장했다는 표시 중에 다시 고치면 바로 저장 버튼으로 돌아간다', async () => {
  await openProfile()
  await userEvent.upload(screen.getByLabelText('사진 바꾸기'), photo())
  await userEvent.click(saveButton())
  await screen.findByRole('button', { name: /저장했어요/ })

  await userEvent.type(screen.getByLabelText('별명'), '별')
  expect(saveButton()).toHaveTextContent(/^저장$/)
  expect(saveButton()).toBeEnabled()
})

test('너무 큰 사진은 고르는 순간 알리고 저장할 것으로 담지 않는다', async () => {
  await openProfile()
  const big = new File([new Uint8Array(10 * 1024 * 1024 + 1)], 'big.png', { type: 'image/png' })
  await userEvent.upload(screen.getByLabelText('사진 바꾸기'), big)

  expect(await screen.findByRole('alert')).toHaveTextContent('10MB')
  expect(saveButton()).toBeDisabled()
})
