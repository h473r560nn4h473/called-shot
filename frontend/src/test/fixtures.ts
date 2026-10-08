import { vi } from 'vitest'
import { fetchMe } from '@/api/me'
import { tokenStore } from '@/auth/token'
import type { Me } from '@/types/auth'
import type { Page, RestaurantDetail, Review } from '@/types/content'

/** 테스트에서 쓰는 응답 견본. 필요한 값만 덮어 쓴다. */
export const page = <T,>(content: T[], over: Partial<Page<T>> = {}): Page<T> =>
  ({ content, page: 0, size: 10, totalElements: content.length, totalPages: 1, ...over })

export const review = (over: Partial<Review> = {}): Review => ({
  id: 1, restaurantId: 7, restaurantName: '별 국밥', rating: 5, content: '국물이 진해요', visitDate: '2026-10-02',
  status: 'APPROVED', rejectReason: null, hidden: false, hasReceipt: true, author: { id: 2, nickname: '파도타기', profileImageUrl: null },
  menus: [], photos: [], upCount: 3, downCount: 0, myVote: null, commentCount: 0,
  createdAt: '2026-10-02T12:00:00', updatedAt: '2026-10-02T12:00:00', ...over,
})

export const restaurant = (over: Partial<RestaurantDetail> = {}): RestaurantDetail => ({
  id: 7, name: '별 국밥', foodGroup: 'KOREAN', category: '음식 › 한식 › 국/탕/찌개류', address: null, roadAddress: '바다로 1',
  lat: 37.501, lng: 127.002,
  menus: [{ id: 3, name: '순대국밥', price: 9000 }, { id: 4, name: '공깃밥', price: null }],
  menuBoardPhotoUrl: null, rating: { average: 4.3, count: 12 }, ...over,
})

export const ME: Me = { id: 1, email: 'me@calledshot.test', nickname: '별지기', role: 'USER', profileImageUrl: null, hasPassword: true, socialProviders: [] }

/** 로그인한 상태로 만든다. '@/api/me' 를 vi.mock 한 테스트에서 쓴다. */
export function logIn(me: Me = ME) {
  tokenStore.set('token')
  vi.mocked(fetchMe).mockResolvedValue(me)
}

export function allowLocation(lat = 37.5, lng = 127.0) {
  Object.defineProperty(navigator, 'geolocation', {
    configurable: true,
    value: { getCurrentPosition: (ok: PositionCallback) => ok({ coords: { latitude: lat, longitude: lng } } as GeolocationPosition) },
  })
}

export function denyLocation() {
  Object.defineProperty(navigator, 'geolocation', {
    configurable: true,
    value: { getCurrentPosition: (_: PositionCallback, fail: PositionErrorCallback) => fail({ code: 1 } as GeolocationPositionError) },
  })
}
