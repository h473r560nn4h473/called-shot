import { client } from '@/api/client'
import type { FoodGroup, PickRadius, PickResult, Place } from '@/types/pick'

/** groups 는 쉼표로 이어 보낸다(예: KOREAN 과 BAR 를 쉼표 하나로 이은 값). */
export async function pick(params: { lat: number; lng: number; radius: PickRadius; groups: FoodGroup[] }): Promise<PickResult> {
  const { groups, ...rest } = params
  return (await client.get<PickResult>('/picks', { params: { ...rest, groups: groups.join(',') } })).data
}

export async function geocode(query: string): Promise<Place> {
  return (await client.get<Place>('/geocode', { params: { query } })).data
}
