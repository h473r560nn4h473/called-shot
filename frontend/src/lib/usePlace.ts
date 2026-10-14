import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '@/auth/useAuth'
import { hasLocationConsent, saveLocationConsent } from '@/lib/locationConsent'
import { loadJson, saveJson } from '@/lib/storage'
import type { Place } from '@/types/pick'

const SAVED_KEY = 'called-shot:place'

export type PlaceState =
  | { status: 'locating' }
  | { status: 'ready'; place: Place; manual: boolean }
  /** 위치를 받지 못해 주소를 물어야 하는 상태 */
  | { status: 'needAddress' }
  /** 현재 위치를 쓰기 전에 위치 이용 동의를 받아야 하는 상태(동의 전에는 브라우저에 묻지 않는다) */
  | { status: 'needConsent' }

export type PlaceHandle = {
  state: PlaceState
  choose: (place: Place) => void
  locateHere: () => void
  /** 위치 이용 동의를 받으면 기억하고 현재 위치를 묻는다 */
  agreeLocation: () => void
  /** 동의하지 않으면 주소로 찾게 한다 */
  declineLocation: () => void
}

/**
 * 계시·가게 검색의 기준 위치. 직접 찾은 곳이 저장돼 있으면 그곳을 쓰고 아니면 브라우저 위치를 쓴다.
 * 위치 권한이 없거나 받을 수 없으면 주소로 찾게 한다.
 */
export function usePlace(): PlaceHandle {
  const [state, setState] = useState<PlaceState>(() => {
    const saved = loadJson<Place>(SAVED_KEY)
    if (saved) return { status: 'ready', place: saved, manual: true }
    if (!('geolocation' in navigator)) return { status: 'needAddress' }
    return hasLocationConsent() ? { status: 'locating' } : { status: 'needConsent' }
  })
  // 가입 때 위치기반서비스 이용약관에 동의한 회원은 다시 묻지 않는다
  const agreedMember = useAuth().me?.termsAgreed === true

  /** 브라우저에 위치를 묻는다. 답은 콜백으로만 온다. */
  const requestPosition = useCallback(() => {
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => setState({ status: 'ready', place: { lat: coords.latitude, lng: coords.longitude, label: '현재 위치' }, manual: false }),
      () => setState({ status: 'needAddress' }),
      { timeout: 10_000, maximumAge: 300_000 },
    )
  }, [])

  const [startedLocating] = useState(state.status === 'locating')
  useEffect(() => {
    if (startedLocating) requestPosition()
  }, [startedLocating, requestPosition])

  // 회원 정보는 조금 늦게 오므로 동의를 기다리던 중이면 그때 묻는다. 답이 오기 전까지는 위치를 찾는 중으로 보인다
  const waitingMember = agreedMember && state.status === 'needConsent'
  useEffect(() => {
    if (waitingMember) requestPosition()
  }, [waitingMember, requestPosition])

  const choose = useCallback((place: Place) => {
    saveJson(SAVED_KEY, place)
    setState({ status: 'ready', place, manual: true })
  }, [])

  const locateHere = useCallback(() => {
    saveJson(SAVED_KEY, undefined)
    if (!('geolocation' in navigator)) {
      setState({ status: 'needAddress' })
      return
    }
    if (!agreedMember && !hasLocationConsent()) {
      setState({ status: 'needConsent' })
      return
    }
    setState({ status: 'locating' })
    requestPosition()
  }, [agreedMember, requestPosition])

  const agreeLocation = useCallback(() => {
    saveLocationConsent()
    setState({ status: 'locating' })
    requestPosition()
  }, [requestPosition])

  const declineLocation = useCallback(() => setState({ status: 'needAddress' }), [])

  return { state: waitingMember ? { status: 'locating' } : state, choose, locateHere, agreeLocation, declineLocation }
}
