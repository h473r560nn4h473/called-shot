import { defaultGroups, FOOD_GROUPS } from '@/lib/foodGroups'
import { loadJson, saveJson } from '@/lib/storage'
import type { FoodGroup, PickRadius } from '@/types/pick'

const OPTIONS_KEY = 'called-shot:pick-options'

export const RADII: { value: PickRadius; label: string }[] = [
  { value: 300, label: '300m' },
  { value: 500, label: '500m' },
  { value: 1000, label: '1km' },
  { value: 2000, label: '2km' },
]

/** 계시 범위: 반경과 가게 종류(칩 순서대로) */
export type PickOptions = { radius: PickRadius; groups: FoodGroup[] }

/** 저장해 둔 설정을 읽는다. 값이 없거나 잘못됐으면 기본값을 쓴다. */
export function loadOptions(): PickOptions {
  const saved = loadJson<{ radius?: unknown; groups?: unknown }>(OPTIONS_KEY)
  const radius = RADII.find(({ value }) => value === saved?.radius)?.value ?? 500
  const known = FOOD_GROUPS.map(({ value }) => value)
  const groups = Array.isArray(saved?.groups) ? known.filter((value) => (saved.groups as unknown[]).includes(value)) : []
  return { radius, groups: groups.length > 0 ? groups : defaultGroups() }
}

export function saveOptions(options: PickOptions) {
  saveJson(OPTIONS_KEY, options)
}

/** 범위 요약 줄 글자: "반경 500m 안 · 8개 갈래". 고른 분류가 하나여도 "1개 갈래"로 센다(분류는 늘 하나 이상이다). */
export function summaryText({ radius, groups }: PickOptions) {
  const label = RADII.find(({ value }) => value === radius)?.label
  return `반경 ${label} 안 · ${groups.length}개 갈래`
}
