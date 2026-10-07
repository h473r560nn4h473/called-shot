import { client } from '@/api/client'
import type { AppNotification, Page } from '@/types/content'

export async function fetchNotifications(page = 0): Promise<Page<AppNotification>> {
  return (await client.get<Page<AppNotification>>('/notifications', { params: { page, size: 20 } })).data
}

export async function unreadNotificationCount(): Promise<number> {
  return (await client.get<{ count: number }>('/notifications/unread-count')).data.count
}

export async function readNotification(id: number): Promise<void> {
  await client.post(`/notifications/${id}/read`)
}

export async function readAllNotifications(): Promise<void> {
  await client.post('/notifications/read-all')
}
