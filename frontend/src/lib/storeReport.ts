import type { StoreReportType } from '@/types/content'

/** 가게 제보 종류의 화면 이름 */
export const STORE_REPORT_TYPES: Record<StoreReportType, string> = {
  NEW: '새 가게',
  CLOSURE: '폐업',
  UPDATE: '정보 수정',
}
