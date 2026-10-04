import { expect, test } from 'vitest'
import { defaultGroups, FOOD_GROUPS, foodGroupLabel } from '@/lib/foodGroups'

test('종류는 12개이고, 술집·카페·편의점·구내식당을 뺀 8개가 기본으로 켜진다', () => {
  expect(FOOD_GROUPS).toHaveLength(12)
  expect(defaultGroups()).toEqual(['KOREAN', 'CHINESE', 'JAPANESE', 'WESTERN', 'WORLD', 'FAST_FOOD', 'SNACK', 'ETC'])
})

test('종류 이름을 화면 이름으로 바꾼다', () => {
  expect(foodGroupLabel('CAFETERIA')).toBe('구내식당·뷔페')
  expect(foodGroupLabel('CONVENIENCE')).toBe('편의점')
})
