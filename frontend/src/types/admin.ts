/** 관리자 API 응답과 짝을 맞춘 타입. */
import type { Role } from '@/types/auth'
import type { ApprovalStatus, Author, ModerationTargetType, ReportReason, Review, StoreReportType } from '@/types/content'
import type { FoodGroup } from '@/types/pick'

export type DailyCount = { date: string; count: number }

export type Dashboard = {
  days: number
  dailySignups: DailyCount[]
  dailyPicks: DailyCount[]
  topRestaurants: { id: number; name: string; pickCount: number }[]
  topMenus: { id: number; name: string; restaurantId: number; restaurantName: string; pickCount: number }[]
  pendingReviews: number
  pendingReports: number
  publicReviews: number
  posts: number
}

/** receiptUrl 은 관리자 토큰이 있어야 받을 수 있는 영수증 주소(이미 지워졌으면 null) */
export type AdminReview = { review: Review; receiptUrl: string | null }

export type AdminMenuSubmission = {
  id: number
  restaurantId: number
  restaurantName: string
  photoUrl: string | null
  status: ApprovalStatus
  rejectReason: string | null
  items: { id: number; name: string; price: number | null; status: ApprovalStatus }[]
  createdAt: string
  submitterId: number | null
  submitterNickname: string
}

export type ReportGroup = {
  targetType: ModerationTargetType
  targetId: number
  reportCount: number
  lastReportedAt: string
  preview: string | null
  targetHidden: boolean
  targetDeleted: boolean
}

export type ReportDetail = {
  targetType: ModerationTargetType
  targetId: number
  ownerId: number | null
  preview: string | null
  hidden: boolean
  deleted: boolean
  reports: { id: number; reporter: Author; reason: ReportReason; detail: string | null; createdAt: string }[]
}

export type ContentFilter = 'ALL' | 'HIDDEN' | 'DELETED'

export type ModeratedContent = {
  id: number
  ownerId: number | null
  preview: string
  open: boolean
  reportable: boolean
  hidden: boolean
  deleted: boolean
  createdAt: string
}

export type UserStatus = 'ACTIVE' | 'SUSPENDED' | 'WITHDRAWN'

export type AdminUser = {
  id: number
  email: string | null
  nickname: string
  role: Role
  status: UserStatus
  suspendedUntil: string | null
  createdAt: string
}

export type AdminRestaurant = {
  id: number
  name: string
  /** 공공데이터에서 가져왔는지 회원 제보로 생겼는지 */
  source: 'PUBLIC_DATA' | 'MEMBER'
  category: string
  roadAddress: string | null
  hidden: boolean
  hiddenReason: string | null
}

export type AdminAction =
  | 'HIDE' | 'UNHIDE' | 'DELETE' | 'SUSPEND' | 'UNSUSPEND' | 'APPROVE_REVIEW' | 'REJECT_REVIEW'
  | 'RESOLVE_REPORT' | 'REJECT_REPORT' | 'APPROVE_MENU_SUBMISSION' | 'REJECT_MENU_SUBMISSION' | 'REMOVE_MENU_PHOTO' | 'UPDATE_MENU'
  | 'APPROVE_STORE_REPORT' | 'REJECT_STORE_REPORT'

export type AdminTargetType = 'USER' | 'REVIEW' | 'POST' | 'COMMENT' | 'MENU' | 'MENU_SUBMISSION' | 'RESTAURANT' | 'STORE_REPORT'

/**
 * 심사할 가게 제보. restaurant* 는 지금 가게 정보이고 name·foodGroup·address·lat·lng 는 제보 내용(정보 수정이면 바꿀 칸만).
 * evidenceIds 는 폐업 증거 사진 id(관리자 API 로만 받는다).
 */
export type AdminStoreReport = {
  id: number
  type: StoreReportType
  status: ApprovalStatus
  userId: number
  nickname: string | null
  restaurantId: number | null
  restaurantName: string | null
  restaurantFoodGroup: FoodGroup | null
  restaurantAddress: string | null
  name: string | null
  foodGroup: FoodGroup | null
  address: string | null
  lat: number | null
  lng: number | null
  description: string | null
  rejectReason: string | null
  evidenceIds: number[]
  createdAt: string
}

export type ActionLog = {
  id: number
  admin: Author
  action: AdminAction
  targetType: AdminTargetType
  targetId: number
  memo: string | null
  createdAt: string
}
