import { client } from '@/api/client'
import type { Page, StoreReport, StoreReportType } from '@/types/content'
import type { FoodGroup } from '@/types/pick'

export type StoreReportInput = {
  type: StoreReportType
  restaurantId?: number
  name?: string
  foodGroup?: FoodGroup
  address?: string
  description?: string
}

/** 제보 내용(JSON 파트 request)과 증거 사진(evidence 파트로 0~3장)을 한 요청에 담는다. */
export async function submitStoreReport(input: StoreReportInput, evidence: File[]): Promise<StoreReport> {
  const form = new FormData()
  form.append('request', new Blob([JSON.stringify(input)], { type: 'application/json' }))
  evidence.forEach((file) => form.append('evidence', file))
  return (await client.post<StoreReport>('/store-reports', form)).data
}

export async function myStoreReports(page = 0): Promise<Page<StoreReport>> {
  return (await client.get<Page<StoreReport>>('/users/me/store-reports', { params: { page } })).data
}

export async function cancelStoreReport(id: number): Promise<void> {
  await client.delete(`/store-reports/${id}`)
}
