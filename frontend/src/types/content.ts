/** 백엔드 응답 DTO 와 짝을 맞춘 타입. */
import type { FoodGroup } from '@/types/pick'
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

export type RestaurantSummary = {
  id: number; name: string; foodGroup: FoodGroup; category: string; address: string | null; distanceM: number
}

export type RestaurantDetail = {
  id: number
  name: string
  foodGroup: FoodGroup
  category: string
  address: string | null
  roadAddress: string | null
  lat: number
  lng: number
  menus: { id: number; name: string; price: number | null }[]
  /** 가장 최근에 승인된 메뉴판 사진 */
  menuBoardPhotoUrl: string | null
  /** 공개 리뷰의 평균 별점(리뷰가 없으면 null)과 개수 */
  rating: { average: number | null; count: number }
}

export type ReviewSort = 'latest' | 'recommended'

export type VoteResult = { upCount: number; downCount: number; myVote: VoteType | null }

export type Comment = {
  id: number
  author: Author | null
  /** 답글이 가리키는 사람 */
  mentionNickname: string | null
  content: string | null
  /** 지워진 댓글은 자리만 남고 내용·작성자가 비어 온다 */
  deleted: boolean
  createdAt: string
  updatedAt: string | null
  replies: Comment[] | null
}

export type ModerationTargetType = 'REVIEW' | 'POST' | 'COMMENT' | 'MENU'

export type ReportReason = 'SPAM' | 'ABUSE' | 'OBSCENE' | 'FALSE_INFO' | 'OTHER'

/** 가게 제보: 새 가게·폐업·정보 수정 */
export type StoreReportType = 'NEW' | 'CLOSURE' | 'UPDATE'

/** 내 가게 제보. evidenceCount 는 남아 있는 증거 사진 수(처리 30일 뒤 지운다). */
export type StoreReport = {
  id: number
  type: StoreReportType
  status: ApprovalStatus
  restaurantId: number | null
  restaurantName: string | null
  name: string | null
  foodGroup: FoodGroup | null
  address: string | null
  description: string | null
  rejectReason: string | null
  evidenceCount: number
  createdAt: string
}
