import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import { geocode } from '@/api/pick'
import PlaceForm from '@/components/PlaceForm'
import { loadPostcode } from '@/lib/postcode'
import { allowLocation } from '@/test/fixtures'
import { fakePostcode } from '@/test/postcode'

vi.mock('@/api/pick')
vi.mock('@/lib/postcode')

beforeEach(() => {
  allowLocation()
  vi.mocked(loadPostcode).mockReset()
})

const setup = () => {
  const props = { denied: false, canCancel: true, onFound: vi.fn(), onHere: vi.fn(), onCancel: vi.fn() }
  render(<PlaceForm {...props} />)
  return props
}

test('pickedAddressBecomesPlace: 고른 도로명 주소로 좌표를 받고 건물 이름을 위치 이름으로 쓴다', async () => {
  fakePostcode({ roadAddress: '세종대로 110', buildingName: '서울특별시청' })
  vi.mocked(geocode).mockResolvedValue({ lat: 37.5663, lng: 126.9779, label: '세종대로 110' })

  const { onFound } = setup()

  await waitFor(() => expect(onFound).toHaveBeenCalledWith({ lat: 37.5663, lng: 126.9779, label: '서울특별시청' }))
  expect(geocode).toHaveBeenCalledWith('세종대로 110')
})

test('건물 이름이 없으면 도로명 주소를 위치 이름으로 쓴다', async () => {
  fakePostcode({ roadAddress: '세종대로 110', buildingName: '' })
  vi.mocked(geocode).mockResolvedValue({ lat: 1, lng: 2, label: '세종대로 110' })

  const { onFound } = setup()

  await waitFor(() => expect(onFound).toHaveBeenCalledWith({ lat: 1, lng: 2, label: '세종대로 110' }))
})

test('주소를 변환하지 못하면 오류를 보여 주고 위치는 정하지 않는다', async () => {
  fakePostcode({ roadAddress: '없는길 1', buildingName: '' })
  vi.mocked(geocode).mockRejectedValue(new Error('x'))

  const { onFound } = setup()

  expect(await screen.findByText('그곳을 찾지 못했어요.')).toBeInTheDocument()
  expect(onFound).not.toHaveBeenCalled()
})

test('postcodeScriptFailureShowsError: 스크립트를 못 불러와도 오류 문구가 보이고 현재 위치 쓰기는 된다', async () => {
  vi.mocked(loadPostcode).mockRejectedValue(new Error('blocked'))

  const { onHere } = setup()

  expect(await screen.findByText('주소 찾기 창을 열지 못했어요. 잠시 뒤 다시 해 주세요.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '현재 위치 쓰기' }))
  expect(onHere).toHaveBeenCalledTimes(1)
})
