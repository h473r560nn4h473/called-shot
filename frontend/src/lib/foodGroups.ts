import type { FoodGroup } from '@/types/pick'

/** 뽑기 칩 순서와 이름. defaultOn 이 아닌 종류는 켜야 뽑기 후보에 들어간다. */
export const FOOD_GROUPS: { value: FoodGroup; label: string; defaultOn: boolean }[] = [
  { value: 'KOREAN', label: '한식', defaultOn: true },
  { value: 'CHINESE', label: '중식', defaultOn: true },
  { value: 'JAPANESE', label: '일식', defaultOn: true },
  { value: 'WESTERN', label: '양식', defaultOn: true },
  { value: 'WORLD', label: '아시아·세계', defaultOn: true },
  { value: 'FAST_FOOD', label: '패스트푸드', defaultOn: true },
  { value: 'SNACK', label: '분식', defaultOn: true },
  { value: 'ETC', label: '기타', defaultOn: true },
  { value: 'CAFETERIA', label: '구내식당·뷔페', defaultOn: false },
  { value: 'BAR', label: '술집', defaultOn: false },
  { value: 'CAFE', label: '카페·빵집', defaultOn: false },
  { value: 'CONVENIENCE', label: '편의점', defaultOn: false },
]

export function defaultGroups(): FoodGroup[] {
  return FOOD_GROUPS.filter((group) => group.defaultOn).map((group) => group.value)
}

export function foodGroupLabel(value: FoodGroup): string {
  return FOOD_GROUPS.find((group) => group.value === value)?.label ?? value
}

/** 편의점은 메뉴 대신 흔한 상품 종류를 보여 준다(서버의 뽑기 목록과 같은 순서). */
export const CONVENIENCE_MENUS = ['도시락', '김밥', '삼각김밥', '샌드위치', '햄버거', '컵라면', '샐러드']
