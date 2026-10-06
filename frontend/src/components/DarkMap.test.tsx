import { render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import DarkMap, { DARK_MAP_FILTER } from '@/components/DarkMap'

const kakao = vi.hoisted(() => ({
  key: undefined as string | undefined,
  added: [] as Array<() => void>,
  removed: [] as Array<() => void>,
}))

vi.mock('@/lib/kakaoMaps', () => ({
  get KAKAO_JS_KEY() { return kakao.key },
  loadKakaoMaps: vi.fn(async () => ({
    LatLng: class {
      lat: number
      lng: number
      constructor(lat: number, lng: number) {
        this.lat = lat
        this.lng = lng
      }
    },
    LatLngBounds: class { extend() {} },
    Map: class {
      // 진짜 지도처럼 칸 안에 그림 층을 하나 붙인다
      constructor(container: HTMLElement) {
        const layer = document.createElement('div')
        layer.dataset.fakeMap = ''
        container.append(layer)
      }
      relayout() {}
      setBounds() {}
      getProjection() { return { containerPointFromCoords: (p: { lat: number }) => ({ x: p.lat, y: 20 }) } }
    },
    event: {
      addListener(_map: unknown, _type: string, handler: () => void) { kakao.added.push(handler) },
      removeListener(_map: unknown, _type: string, handler: () => void) { kakao.removed.push(handler) },
    },
  })),
}))

const to = { lat: 40, lng: 127, name: '별 국밥' }

// 앞 테스트의 화면이 치워지며 떼는 리스너가 섞이지 않게 시작할 때 비운다
beforeEach(() => {
  kakao.added = []
  kakao.removed = []
})
afterEach(() => { kakao.key = undefined })

test('지도 키가 없으면 대체 지도에 가게 표시를 보여 준다', () => {
  render(<DarkMap from={null} to={to} />)

  expect(screen.getByRole('img', { name: '별 국밥 위치 지도' })).toBeInTheDocument()
  expect(screen.getByText('✦')).toBeInTheDocument()
  expect(document.querySelector('[data-mark="me"]')).toBeNull()
})

test('필터는 지도 그림 층에만 걸고 가게·내 표시는 그 밖에 둔다', async () => {
  kakao.key = 'test-key'
  render(<DarkMap from={{ lat: 10, lng: 126, label: '여기' }} to={to} />)

  const tiles = document.querySelector<HTMLElement>('[data-layer="tiles"]')!
  const overlays = document.querySelector<HTMLElement>('[data-layer="overlays"]')!
  expect(tiles.style.filter).toBe(DARK_MAP_FILTER)
  await waitFor(() => expect(document.querySelector<HTMLElement>('[data-mark="store"]')?.style.left).toBe('40px'))
  expect(overlays.style.filter).toBe('')
  expect(tiles.contains(overlays)).toBe(false)
  expect(overlays.contains(document.querySelector('[data-mark="store"]'))).toBe(true)
  expect(overlays.contains(document.querySelector('[data-mark="me"]'))).toBe(true)
  expect(tiles.querySelector('[data-mark]')).toBeNull()
})

test('가게가 바뀌면 앞 지도를 비우고 리스너를 떼며, 화면을 떠날 때도 거둔다', async () => {
  kakao.key = 'test-key'
  const { rerender, unmount } = render(<DarkMap from={null} to={to} />)
  const tiles = document.querySelector<HTMLElement>('[data-layer="tiles"]')!
  await waitFor(() => expect(kakao.added).toHaveLength(1))
  expect(tiles.querySelectorAll('[data-fake-map]')).toHaveLength(1)

  rerender(<DarkMap from={null} to={{ ...to, lat: 41 }} />)
  await waitFor(() => expect(kakao.added).toHaveLength(2))
  expect(kakao.removed).toEqual([kakao.added[0]])
  expect(tiles.querySelectorAll('[data-fake-map]')).toHaveLength(1)

  unmount()
  expect(kakao.removed).toEqual(kakao.added)
  expect(tiles.childElementCount).toBe(0)
})
