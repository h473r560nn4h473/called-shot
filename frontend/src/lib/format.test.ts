import { expect, test } from 'vitest'
import { formatCategory, formatDistance, formatPrice, kakaoMapLink } from '@/lib/format'

test('업종 이름에서 맨 앞 대분류("음식"·"소매")를 뗀다', () => {
  expect(formatCategory('음식 › 한식 › 국/탕/찌개류')).toBe('한식 › 국/탕/찌개류')
  expect(formatCategory('소매 › 종합 소매 › 편의점')).toBe('종합 소매 › 편의점')
  expect(formatCategory('SNACK')).toBe('SNACK')
})

test('카카오맵 링크는 이름을 인코딩하고 좌표를 붙인다', () => {
  expect(kakaoMapLink('별 국밥', 37.5, 127)).toBe(
    'https://map.kakao.com/link/map/%EB%B3%84%20%EA%B5%AD%EB%B0%A5,37.5,127')
  // 쉼표는 링크의 구분자라 이름 안에서는 인코딩한다
  expect(kakaoMapLink('a,b', 1, 2)).toBe('https://map.kakao.com/link/map/a%2Cb,1,2')
})

test('1km 부터는 km 로 줄여 보인다', () => {
  expect(formatDistance(320)).toBe('320m')
  expect(formatDistance(1250)).toBe('1.3km')
})

test('가격에 천 단위 쉼표와 원을 붙인다', () => {
  expect(formatPrice(9000)).toBe('9,000원')
})
