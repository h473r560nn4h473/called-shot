import { loadJson, saveJson } from '@/lib/storage'

const KEY = 'called-shot:location-consent'

/** 이 기기에서 위치기반서비스 이용약관에 동의했는가(비회원용. 회원은 가입 때 동의한다) */
export function hasLocationConsent(): boolean {
  return loadJson<boolean>(KEY) === true
}

export function saveLocationConsent() {
  saveJson(KEY, true)
}
