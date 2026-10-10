import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { fetchRestaurant } from '@/api/restaurant'
import { cancelStoreReport, myStoreReports, submitStoreReport } from '@/api/storeReport'
import { tokenStore } from '@/auth/token'
import { logIn, page, restaurant } from '@/test/fixtures'
import { fakePostcode } from '@/test/postcode'
import { renderRoute } from '@/test/renderRoute'
import type { StoreReport } from '@/types/content'

vi.mock('@/api/restaurant')
vi.mock('@/api/storeReport')
vi.mock('@/api/me')
vi.mock('@/lib/postcode')

const photo = (name: string) => new File(['e'], name, { type: 'image/jpeg' })

const REPORT: StoreReport = {
  id: 5, type: 'CLOSURE', status: 'PENDING', restaurantId: 7, restaurantName: '별 국밥', name: null, foodGroup: null,
  address: null, description: '간판이 내려갔어요', rejectReason: null, evidenceCount: 1, createdAt: '2026-10-05T12:00:00',
}

beforeEach(() => {
  fakePostcode({ roadAddress: '서울 영등포구 문래로 1', buildingName: '' })
  logIn()
  vi.mocked(fetchRestaurant).mockResolvedValue(restaurant())
  vi.mocked(submitStoreReport).mockResolvedValue(REPORT)
  vi.mocked(myStoreReports).mockResolvedValue(page([REPORT]))
})

afterEach(() => tokenStore.set(null))

test('새 가게는 이름·종류·주소를 모두 적어야 제보된다', async () => {
  renderRoute('/store-reports/new')

  await userEvent.click(await screen.findByRole('button', { name: '제보하기' }))
  expect(screen.getByText('이름·종류·주소를 모두 입력해 주세요.')).toBeInTheDocument()
  expect(submitStoreReport).not.toHaveBeenCalled()

  await userEvent.type(screen.getByLabelText('가게 이름'), '새 분식')
  await userEvent.selectOptions(screen.getByLabelText('종류'), 'SNACK')
  await userEvent.click(screen.getByRole('button', { name: '주소 찾기' }))
  expect(await screen.findByText('서울 영등포구 문래로 1')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '제보하기' }))

  expect(submitStoreReport).toHaveBeenCalledWith({ type: 'NEW', name: '새 분식', foodGroup: 'SNACK', address: '서울 영등포구 문래로 1' }, [])
  expect(await screen.findByRole('heading', { name: '내 가게 제보' })).toBeInTheDocument()
})

test('addressComesFromPostcode: 주소는 우편번호 창에서 고른 값으로만 채워지고 손으로 쓰는 칸은 없다', async () => {
  renderRoute('/store-reports/new')

  expect(await screen.findByLabelText('가게 이름')).toBeInTheDocument()
  expect(screen.queryByRole('textbox', { name: '주소' })).not.toBeInTheDocument()
  expect(screen.getByText('주소를 골라 주세요.')).toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: '주소 찾기' }))

  expect(await screen.findByText('서울 영등포구 문래로 1')).toBeInTheDocument()
  expect(screen.queryByRole('textbox', { name: '주소' })).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: '주소 다시 찾기' })).toBeInTheDocument()
})

test('폐업 제보는 증거 사진이 1장 이상 있어야 하고 3장까지 올린다', async () => {
  renderRoute('/restaurants/7/report')

  expect(await screen.findByText('별 국밥')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '제보하기' }))
  expect(screen.getByText('증거 사진을 1장 이상 올려 주세요.')).toBeInTheDocument()

  await userEvent.upload(screen.getByLabelText('증거 사진'), [photo('1.jpg'), photo('2.jpg'), photo('3.jpg'), photo('4.jpg')])
  expect(screen.getAllByRole('button', { name: /사진 \d 빼기/ })).toHaveLength(3)
  expect(screen.getByText('증거 사진은 3장까지 올릴 수 있어요.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '사진 3 빼기' }))
  await userEvent.click(screen.getByRole('button', { name: '사진 2 빼기' }))
  await userEvent.type(screen.getByLabelText('설명 (선택)'), '간판이 내려갔어요')
  await userEvent.click(screen.getByRole('button', { name: '제보하기' }))

  expect(submitStoreReport).toHaveBeenCalledWith(
    { type: 'CLOSURE', restaurantId: 7, description: '간판이 내려갔어요' }, [expect.objectContaining({ name: '1.jpg' })])
})

test('정보 수정은 바꿀 칸이 하나는 있어야 한다', async () => {
  renderRoute('/restaurants/7/report')

  await userEvent.click(await screen.findByRole('tab', { name: '정보 수정' }))
  await userEvent.click(screen.getByRole('button', { name: '제보하기' }))
  expect(screen.getByText('바꿀 이름·종류·주소 중 하나 이상을 입력해 주세요.')).toBeInTheDocument()

  await userEvent.type(screen.getByLabelText('가게 이름'), '순대국밥집')
  await userEvent.click(screen.getByRole('button', { name: '제보하기' }))

  expect(submitStoreReport).toHaveBeenCalledWith({ type: 'UPDATE', restaurantId: 7, name: '순대국밥집' }, [])
})

test('로그인하지 않았으면 로그인으로 안내한다', async () => {
  tokenStore.set(null)
  renderRoute('/store-reports/new')

  expect((await screen.findAllByRole('link', { name: '점등' })).map((a) => a.getAttribute('href'))).toContain(`/login?next=${encodeURIComponent('/store-reports/new')}`)
})

test('내 가게 제보에서 처리 전 제보를 취소할 수 있다', async () => {
  vi.mocked(cancelStoreReport).mockResolvedValue()
  renderRoute('/me/store-reports')

  const card = (await screen.findByText('별 국밥')).closest('section')!
  expect(within(card).getByText('폐업')).toBeInTheDocument()
  await userEvent.click(within(card).getByRole('button', { name: '제보 취소' }))

  expect(cancelStoreReport).toHaveBeenCalledWith(5)
})
