/** 가입과 동의 화면에서 받는 동의 항목. 넷 다 필수다 */
export type Consent = { age: boolean; terms: boolean; privacy: boolean; location: boolean }

export const NO_CONSENT: Consent = { age: false, terms: false, privacy: false, location: false }

export function allAgreed(consent: Consent): boolean {
  return consent.age && consent.terms && consent.privacy && consent.location
}
