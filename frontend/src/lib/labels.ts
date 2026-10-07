import type { AdminAction, AdminTargetType, UserStatus } from '@/types/admin'
import type { ModerationTargetType, ReportReason } from '@/types/content'

/** 서버의 코드 값을 화면에 보일 한국어로 */
export const REPORT_REASONS: Record<ReportReason, string> = {
  SPAM: '스팸·광고',
  ABUSE: '욕설·비하',
  OBSCENE: '음란물',
  FALSE_INFO: '거짓 정보',
  OTHER: '기타',
}

export const CONTENT_TYPES: Record<ModerationTargetType, string> = {
  REVIEW: '리뷰',
  POST: '글',
  COMMENT: '댓글',
  MENU: '메뉴',
}

export const USER_STATUSES: Record<UserStatus, string> = {
  ACTIVE: '활동 중',
  SUSPENDED: '정지',
  WITHDRAWN: '탈퇴',
}

export const ADMIN_ACTIONS: Record<AdminAction, string> = {
  HIDE: '숨김',
  UNHIDE: '숨김 해제',
  DELETE: '삭제',
  SUSPEND: '회원 정지',
  UNSUSPEND: '정지 해제',
  APPROVE_REVIEW: '리뷰 승인',
  REJECT_REVIEW: '리뷰 반려',
  RESOLVE_REPORT: '신고 처리',
  REJECT_REPORT: '신고 기각',
  APPROVE_MENU_SUBMISSION: '메뉴 신청 승인',
  REJECT_MENU_SUBMISSION: '메뉴 신청 반려',
  REMOVE_MENU_PHOTO: '메뉴판 사진 내림',
  UPDATE_MENU: '메뉴 수정',
  APPROVE_STORE_REPORT: '가게 제보 승인',
  REJECT_STORE_REPORT: '가게 제보 반려',
}

export const ADMIN_TARGETS: Record<AdminTargetType, string> = {
  USER: '회원',
  REVIEW: '리뷰',
  POST: '글',
  COMMENT: '댓글',
  MENU: '메뉴',
  MENU_SUBMISSION: '메뉴 신청',
  RESTAURANT: '음식점',
  STORE_REPORT: '가게 제보',
}
