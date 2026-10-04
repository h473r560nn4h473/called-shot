import { render, waitFor } from '@testing-library/react'
import { beforeEach, expect, test, vi } from 'vitest'
import PostcodeSearch from '@/components/PostcodeSearch'
import { loadPostcode, type PostcodeApi } from '@/lib/postcode'
import { fakePostcode } from '@/test/postcode'

vi.mock('@/lib/postcode')

beforeEach(() => {
  vi.mocked(loadPostcode).mockReset()
})

test('pickSendsRoadAddress: 고른 도로명 주소와 건물 이름을 그대로 넘긴다', async () => {
  const embed = vi.fn()
  const Fake = vi.fn(function (this: unknown, options: { oncomplete: (r: { roadAddress: string; buildingName: string }) => void }) {
    return { embed: () => {
      embed()
      options.oncomplete({ roadAddress: '세종대로 110', buildingName: '서울특별시청' })
    } }
  })
  vi.mocked(loadPostcode).mockResolvedValue(Fake as unknown as PostcodeApi)
  const onPick = vi.fn()

  render(<PostcodeSearch onPick={onPick} onError={vi.fn()} />)

  await waitFor(() => expect(onPick).toHaveBeenCalledWith({ roadAddress: '세종대로 110', buildingName: '서울특별시청' }))
  expect(embed).toHaveBeenCalledTimes(1)
  expect(Fake.mock.calls[0][0]).toMatchObject({ width: '100%', height: '100%', theme: { bgColor: '#0d0b20', emphTextColor: '#ffd77a' } })
})

test('스크립트를 못 불러오면 onError 로 알린다', async () => {
  vi.mocked(loadPostcode).mockImplementation(() => Promise.reject(new Error('x')))
  const onError = vi.fn()

  render(<PostcodeSearch onPick={vi.fn()} onError={onError} />)

  await waitFor(() => expect(onError).toHaveBeenCalledWith('주소 찾기 창을 열지 못했어요. 잠시 뒤 다시 해 주세요.'))
})

test('지번을 고르면 짐작한 도로명 주소, 그것도 없으면 지번 주소를 넘긴다', async () => {
  fakePostcode({ roadAddress: '', autoRoadAddress: '세종대로 110', jibunAddress: '태평로1가 31', buildingName: '' })
  const onPick = vi.fn()
  const { unmount } = render(<PostcodeSearch onPick={onPick} onError={vi.fn()} />)
  await waitFor(() => expect(onPick).toHaveBeenCalledWith({ roadAddress: '세종대로 110', buildingName: '' }))
  unmount()

  fakePostcode({ roadAddress: '', autoRoadAddress: '', jibunAddress: '태평로1가 31', buildingName: '' })
  const onJibun = vi.fn()
  render(<PostcodeSearch onPick={onJibun} onError={vi.fn()} />)
  await waitFor(() => expect(onJibun).toHaveBeenCalledWith({ roadAddress: '태평로1가 31', buildingName: '' }))
})
