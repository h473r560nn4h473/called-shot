import { client } from '@/api/client'
import type { RestaurantDetail, RestaurantSummary } from '@/types/content'

export async function searchRestaurants(params: { query: string; lat: number; lng: number }): Promise<RestaurantSummary[]> {
  return (await client.get<RestaurantSummary[]>('/restaurants/search', { params })).data
}

export async function fetchRestaurant(id: number): Promise<RestaurantDetail> {
  return (await client.get<RestaurantDetail>(`/restaurants/${id}`)).data
}
