import { useCallback, useEffect, useState } from 'react'
import { loadJson, saveJson } from '@/lib/storage'
import type { Place } from '@/types/pick'

const SAVED_KEY = 'called-shot:place'

export type PlaceState =
  | { status: 'locating' }
  | { status: 'ready'; place: Place; manual: boolean }
  /** 위치를 받지 못해 주소를 물어야 하는 상태 */
  | { status: 'needAddress' }

export type PlaceHandle = { state: PlaceState; choose: (place: Place) => void; locateHere: () => void }

/**
 * 계시·가게 검색의 기준 위치. 직접 찾은 곳이 저장돼 있으면 그곳을 쓰고 아니면 브라우저 위치를 쓴다.
 * 위치 권한이 없거나 받을 수 없으면 주소로 찾게 한다.
 */
export function usePlace(): PlaceHandle {
  const [state, setState] = useState<PlaceState>(() => {
    const saved = loadJson<Place>(SAVED_KEY)
    if (saved) return { status: 'ready', place: saved, manual: true }
    return 'geolocation' in navigator ? { status: 'locating' } : { status: 'needAddress' }
  })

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
    setState({ status: 'locating' })
    requestPosition()
  }, [requestPosition])

  return { state, choose, locateHere }
}
