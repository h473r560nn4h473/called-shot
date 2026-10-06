import { client } from '@/api/client'
import type { ModerationTargetType, ReportReason } from '@/types/content'

export async function report(input: { targetType: ModerationTargetType; targetId: number; reason: ReportReason; detail?: string }): Promise<void> {
  await client.post('/reports', input)
}
