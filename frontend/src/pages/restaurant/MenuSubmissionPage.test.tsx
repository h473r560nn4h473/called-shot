import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { myMenuSubmissions } from '@/api/me'
import { submitMenus } from '@/api/menuSubmission'
import { fetchRestaurant } from '@/api/restaurant'
import { tokenStore } from '@/auth/token'
import { logIn, page, restaurant } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/restaurant')
vi.mock('@/api/menuSubmission')
vi.mock('@/api/me')

const photo = new File(['m'], 'menu.jpg', { type: 'image/jpeg' })

beforeEach(() => {
  logIn()
  vi.mocked(fetchRestaurant).mockResolvedValue(restaurant())
  vi.mocked(myMenuSubmissions).mockResolvedValue(page([]))
})

afterEach(() => tokenStore.set(null))

test('메뉴판 사진과 메뉴 목록(가격은 비워도 됨)을 신청한다', async () => {
  vi.mocked(submitMenus).mockResolvedValue({ id: 1, restaurantId: 7, restaurantName: '별 국밥', photoUrl: null, status: 'PENDING', rejectReason: null, items: [], createdAt: '' })
  renderRoute('/restaurants/7/menu-submission')

  await userEvent.upload(await screen.findByLabelText('메뉴판 사진'), photo)
  await userEvent.type(screen.getByLabelText('메뉴 이름 1'), '순대국밥')
  await userEvent.type(screen.getByLabelText('가격 1'), '9000')
  await userEvent.click(screen.getByRole('button', { name: '메뉴 추가' }))
  await userEvent.type(screen.getByLabelText('메뉴 이름 2'), '공깃밥')
  await userEvent.click(screen.getByRole('button', { name: '신청하기' }))

  expect(submitMenus).toHaveBeenCalledWith(7, photo, [{ name: '순대국밥', price: 9000 }, { name: '공깃밥', price: null }])
  expect(await screen.findByRole('heading', { name: '품목 등록 신청' })).toBeInTheDocument()
})

test('사진이나 메뉴 이름이 없으면 보내기 전에 알려 준다', async () => {
  renderRoute('/restaurants/7/menu-submission')
  await userEvent.click(await screen.findByRole('button', { name: '신청하기' }))

  expect(screen.getByText('메뉴판 사진을 올려 주세요.')).toBeInTheDocument()
  expect(screen.getByText('메뉴 이름을 적어 주세요.')).toBeInTheDocument()
  expect(submitMenus).not.toHaveBeenCalled()
})
