import { client } from '@/api/client'
import type { Page, Review, ReviewSort, VoteResult, VoteType } from '@/types/content'

export type ReviewInput = {
  rating: number
  content: string
  visitDate: string
  menuIds: number[]
  /** 고칠 때 남길 기존 사진(이 순서대로) */
  keepPhotoIds?: number[]
}

export async function restaurantReviews(restaurantId: number, sort: ReviewSort, page = 0): Promise<Page<Review>> {
  return (await client.get<Page<Review>>(`/restaurants/${restaurantId}/reviews`, { params: { sort, page, size: 10 } })).data
}

/** 내용은 JSON 파트(request)로 영수증·사진은 파일 파트로 한 요청에 담는다. */
function reviewForm(input: ReviewInput, receipt: File | undefined, photos: File[]) {
  const form = new FormData()
  form.append('request', new Blob([JSON.stringify(input)], { type: 'application/json' }))
  if (receipt) form.append('receipt', receipt)
  photos.forEach((photo) => form.append('photos', photo))
  return form
}

export async function writeReview(restaurantId: number, input: ReviewInput, receipt: File, photos: File[]): Promise<Review> {
  return (await client.post<Review>(`/restaurants/${restaurantId}/reviews`, reviewForm(input, receipt, photos))).data
}

export async function editReview(id: number, input: ReviewInput, receipt: File | undefined, photos: File[]): Promise<Review> {
  return (await client.put<Review>(`/reviews/${id}`, reviewForm(input, receipt, photos))).data
}

export async function deleteReview(id: number): Promise<void> {
  await client.delete(`/reviews/${id}`)
}

/** 같은 표를 다시 누르면 취소된다(서버가 처리). */
export async function voteReview(id: number, type: VoteType): Promise<VoteResult> {
  return (await client.post<VoteResult>(`/reviews/${id}/votes`, { type })).data
}
