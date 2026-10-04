/** 백엔드 응답 DTO 와 짝을 맞춘 타입. */
export type Page<T> = { content: T[]; page: number; size: number; totalElements: number; totalPages: number }

export type Author = { id: number | null; nickname: string; profileImageUrl: string | null }

export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

export type VoteType = 'UP' | 'DOWN'

export type Review = {
  id: number
  restaurantId: number
  restaurantName: string
  rating: number
  content: string
  visitDate: string
  status: ApprovalStatus
  rejectReason: string | null
  hidden: boolean
  author: Author
  menus: { id: number; name: string }[]
  photos: { id: number; url: string }[]
  upCount: number
  downCount: number
  myVote: VoteType | null
  commentCount: number
  createdAt: string
  updatedAt: string
}

export type PostType = 'NOTICE' | 'GENERAL'

export type PostSummary = {
  id: number
  type: PostType
  pinned: boolean
  title: string
  author: Author
  viewCount: number
  upCount: number
  downCount: number
  commentCount: number
  hidden: boolean
  createdAt: string
}

export type MenuSubmission = {
  id: number
  restaurantId: number
  restaurantName: string
  photoUrl: string | null
  status: ApprovalStatus
  rejectReason: string | null
  items: { id: number; name: string; price: number | null; status: ApprovalStatus }[]
  createdAt: string
}
