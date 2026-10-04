/** 뽑기·주소 찾기 응답과 짝을 맞춘 타입. */
export type PickRadius = 300 | 500 | 1000 | 2000

/** 가게 종류. 화면 이름과 기본값은 lib/foodGroups 에 있다. */
export type FoodGroup =
  | 'KOREAN' | 'CHINESE' | 'JAPANESE' | 'WESTERN' | 'WORLD' | 'FAST_FOOD' | 'SNACK' | 'ETC'
  | 'CAFETERIA' | 'BAR' | 'CAFE' | 'CONVENIENCE'

export type PickResult = {
  restaurant: { id: number; name: string; foodGroup: FoodGroup; category: string; lat: number; lng: number }
  /** 메뉴가 없는 가게면 기본 메뉴(물)가 오고 편의점이면 흔한 상품 종류가 온다(둘 다 가격 없음이며 isDefault=true). */
  menu: { id: number | null; name: string; price: number | null; isDefault: boolean }
  distanceM: number
}

export type Place = { lat: number; lng: number; label: string }
