import { client } from '@/api/client'
import type { MenuSubmission } from '@/types/content'

export type MenuItemInput = { name: string; price: number | null }

/** 메뉴판 사진(file)과 메뉴 목록(JSON 파트 request)을 한 요청에 담는다. */
export async function submitMenus(restaurantId: number, photo: File, items: MenuItemInput[]): Promise<MenuSubmission> {
  const form = new FormData()
  form.append('file', photo)
  form.append('request', new Blob([JSON.stringify({ items })], { type: 'application/json' }))
  return (await client.post<MenuSubmission>(`/restaurants/${restaurantId}/menu-submissions`, form)).data
}
