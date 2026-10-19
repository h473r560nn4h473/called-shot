/** 지금 약관 판(서버 TermsVersion 과 같게)과 시행일 */
export const TERMS_VERSION = '2026-11'
export const TERMS_EFFECTIVE = '2026년 10월 19일'
export const OPERATOR_EMAIL = 'detrahant666@gmail.com'

/** 약관 페이지 주소. 바닥글과 동의 칸이 함께 쓴다 */
export const LEGAL_LINKS = [
  { to: '/terms', label: '이용약관' },
  { to: '/privacy', label: '개인정보처리방침' },
  { to: '/location-terms', label: '위치기반서비스 이용약관' },
  { to: '/credits', label: '출처' },
] as const

export const LEGAL_PATHS: readonly string[] = LEGAL_LINKS.map((link) => link.to)
