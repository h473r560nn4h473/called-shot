import { client } from '@/api/client'
import type {
  ActionLog, AdminAction, AdminMenuSubmission, AdminRestaurant, AdminReview, AdminStoreReport, AdminTargetType, AdminUser, ContentFilter,
  Dashboard, ModeratedContent, ReportDetail, ReportGroup, UserStatus,
} from '@/types/admin'
import type { ApprovalStatus, ModerationTargetType, Page, StoreReportType } from '@/types/content'

const PAGE_SIZE = 20

export async function fetchDashboard(days: 7 | 30): Promise<Dashboard> {
  return (await client.get<Dashboard>('/admin/dashboard', { params: { days } })).data
}

// ---- 리뷰 승인 ----

export async function reviewQueue(status: ApprovalStatus, page: number): Promise<Page<AdminReview>> {
  return (await client.get<Page<AdminReview>>('/admin/reviews', { params: { status, page, size: PAGE_SIZE } })).data
}

/** 영수증은 관리자 토큰이 있어야 받을 수 있어 img 주소로 바로 못 쓴다. 파일로 받아 화면용 주소를 만든다. */
export async function fetchReceipt(receiptUrl: string): Promise<Blob> {
  return (await client.get<Blob>(receiptUrl.replace(/^\/api/, ''), { responseType: 'blob' })).data
}

/** updatedAt: 관리자가 확인한 리뷰의 수정 시각. 그 뒤에 작성자가 고쳤으면 409 */
export async function approveReview(id: number, updatedAt: string): Promise<void> {
  await client.post(`/admin/reviews/${id}/approve`, { updatedAt })
}

export async function rejectReview(id: number, reason: string, updatedAt: string): Promise<void> {
  await client.post(`/admin/reviews/${id}/reject`, { reason, updatedAt })
}

// ---- 가게 제보 ----

/** type 을 비우면 모든 종류 */
export async function storeReportQueue(status: ApprovalStatus, type: StoreReportType | undefined, page: number): Promise<Page<AdminStoreReport>> {
  return (await client.get<Page<AdminStoreReport>>('/admin/store-reports', { params: { status, type, page, size: PAGE_SIZE } })).data
}

/** 증거 사진도 영수증처럼 관리자 토큰이 있어야 받을 수 있다. */
export async function fetchStoreReportEvidence(id: number, imageId: number): Promise<Blob> {
  return (await client.get<Blob>(`/admin/store-reports/${id}/evidence/${imageId}`, { responseType: 'blob' })).data
}

export async function approveStoreReport(id: number): Promise<void> {
  await client.post(`/admin/store-reports/${id}/approve`)
}

export async function rejectStoreReport(id: number, reason: string): Promise<void> {
  await client.post(`/admin/store-reports/${id}/reject`, { reason })
}

// ---- 메뉴 등록 신청 ----

export async function menuSubmissionQueue(status: ApprovalStatus, page: number): Promise<Page<AdminMenuSubmission>> {
  return (await client.get<Page<AdminMenuSubmission>>('/admin/menu-submissions', { params: { status, page, size: PAGE_SIZE } })).data
}

/** 고른 메뉴만 승인하고 나머지는 반려한다(모두 반려하려면 빈 목록). */
export async function reviewMenuSubmission(id: number, approvedItemIds: number[], rejectReason?: string): Promise<void> {
  await client.post(`/admin/menu-submissions/${id}/review`, { approvedItemIds, rejectReason })
}

export async function removeMenuPhoto(id: number): Promise<void> {
  await client.delete(`/admin/menu-submissions/${id}/photo`)
}

// ---- 신고 ----

export async function reportQueue(page: number): Promise<Page<ReportGroup>> {
  return (await client.get<Page<ReportGroup>>('/admin/reports', { params: { page, size: PAGE_SIZE } })).data
}

export async function reportDetail(type: ModerationTargetType, id: number): Promise<ReportDetail> {
  return (await client.get<ReportDetail>(`/admin/reports/${type}/${id}`)).data
}

/** 신고를 받아들여 대상을 숨긴다 */
export async function resolveReport(type: ModerationTargetType, id: number): Promise<void> {
  await client.post(`/admin/reports/${type}/${id}/resolve`)
}

/** 신고를 기각한다(자동 숨김됐다면 다시 보이게) */
export async function rejectReport(type: ModerationTargetType, id: number): Promise<void> {
  await client.post(`/admin/reports/${type}/${id}/reject`)
}

// ---- 콘텐츠 ----

export async function contents(type: ModerationTargetType, filter: ContentFilter, page: number): Promise<Page<ModeratedContent>> {
  return (await client.get<Page<ModeratedContent>>(`/admin/contents/${type}`, { params: { filter, page, size: PAGE_SIZE } })).data
}

export async function hideContent(type: ModerationTargetType, id: number): Promise<void> {
  await client.post(`/admin/contents/${type}/${id}/hide`)
}

export async function unhideContent(type: ModerationTargetType, id: number): Promise<void> {
  await client.post(`/admin/contents/${type}/${id}/unhide`)
}

export async function deleteContent(type: ModerationTargetType, id: number): Promise<void> {
  await client.delete(`/admin/contents/${type}/${id}`)
}

// ---- 회원 ----

export async function searchUsers(params: { q?: string; status?: UserStatus; page: number }): Promise<Page<AdminUser>> {
  return (await client.get<Page<AdminUser>>('/admin/users', { params: { ...params, size: PAGE_SIZE } })).data
}

/** days 를 비우면 무기한 정지 */
export async function suspendUser(id: number, days: number | null, reason: string): Promise<void> {
  await client.post(`/admin/users/${id}/suspend`, { days, reason })
}

export async function unsuspendUser(id: number): Promise<void> {
  await client.post(`/admin/users/${id}/unsuspend`)
}

// ---- 음식점 ----

export async function searchAdminRestaurants(params: { q?: string; hidden?: boolean; page: number }): Promise<Page<AdminRestaurant>> {
  return (await client.get<Page<AdminRestaurant>>('/admin/restaurants', { params: { ...params, size: PAGE_SIZE } })).data
}

export async function hideRestaurant(id: number, reason: string): Promise<void> {
  await client.post(`/admin/restaurants/${id}/hide`, { reason })
}

export async function unhideRestaurant(id: number): Promise<void> {
  await client.post(`/admin/restaurants/${id}/unhide`)
}

// ---- 메뉴 ----

/** 승인된 메뉴의 이름·가격을 고친다. price 를 비우면(null) 가격을 모르는 메뉴가 된다. */
export async function updateMenu(id: number, name: string, price: number | null): Promise<void> {
  await client.put(`/admin/menus/${id}`, { name, price })
}

// ---- 조치 이력 ----

export async function actionLogs(params: { action?: AdminAction; targetType?: AdminTargetType; page: number }): Promise<Page<ActionLog>> {
  return (await client.get<Page<ActionLog>>('/admin/action-logs', { params: { ...params, size: PAGE_SIZE } })).data
}
