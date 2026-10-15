import { useCallback, useEffect, useRef, useState } from 'react'
import { getErrorCode } from '@/api/client'
import { pick } from '@/api/pick'
import type { OracleBallState } from '@/components/OracleBall'
import { rareDeps, rollRare } from '@/lib/rareOracle'
import type { FoodGroup, PickRadius, PickResult, Place } from '@/types/pick'

type Request = { place: Place | null; radius: PickRadius; groups: FoodGroup[] }

/** 기준 위치 없이 굴려 문이 다 열린 뒤 위치를 물을 때까지(ms) */
export const ASK_PLACE_MS = 1400

/** 고양이가 나오면 답이 일찍 와도 굴리기가 끝나고 이만큼 지나야 계시를 보인다(문 열림 0.8초 + 고양이 두 바퀴 2.4초) */
export const CAT_HOLD_MS = 3200

/**
 * 공 굴리기부터 계시가 닫힐 때까지의 흐름.
 * 굴리기가 끝나면 문을 열면서 서버에 계시를 부탁한다. 문이 다 열리고 답도 와 있으면 계시를 보인다.
 * 답이 문보다 늦으면 빈 구멍으로 기다렸다가 답이 오는 순간 보인다.
 * 답을 기다리는 동안 아주 드물게(1%) 블랙홀 대신 고양이가 나오고 그때는 고양이를 다 볼 때까지 계시를 늦춘다.
 * 아주 드물게(1%) 서버를 부르지 않고 해독 실패 계시가 나온다. 이 결정은 굴리기가 끝난 자리에서 한다.
 * 실패하면(가게 없음 등) 문이 다 열리는 대로 닫거나 이미 열려 있으면 바로 닫고 오류 문구를 남긴다.
 * 기준 위치가 아직 없으면 서버도 드문 계시도 거치지 않고 빈 구멍을 열어 두었다가 다 열리고 조금 뒤 위치를 묻는다.
 * 닫기를 부르는 순간 결과를 비우므로 문이 닫히는 동안 구멍 글자·작은곰자리·밝은 별은 이미 사라져 있다.
 */
export function useRevelation({ onNeedPlace, hasPlace, reducedMotion = false }: { onNeedPlace: () => void; hasPlace: boolean; reducedMotion?: boolean }) {
  const [ball, setBallState] = useState<OracleBallState>('idle')
  const [result, setResult] = useState<PickResult>()
  const [error, setError] = useState<string>()
  const [rare, setRare] = useState(false)
  // 이번에 계시를 기다리는 동안 블랙홀 대신 고양이를 보여 줄지(굴릴 때마다 정한다)
  const [cat, setCat] = useState(false)
  // 기준 위치 없이 굴려 빈 구멍을 여는 중인지
  const [empty, setEmpty] = useState(false)
  const emptyNow = useRef(false)
  const askTimer = useRef<ReturnType<typeof setTimeout>>(undefined)
  // 빈 구멍이 열린 뒤 늦게 위치를 받았는지 볼 수 있게 들고 있는다
  const hasPlaceNow = useRef(hasPlace)
  useEffect(() => {
    hasPlaceNow.current = hasPlace
  })
  // 닫는 중 문이 다 닫혀 공이 쉬는 자세로 돌아가고 있는지
  const [doorShut, setDoorShut] = useState(false)
  // 응답 콜백에서 지금 문 상태와 실패 여부를 보려고 그림과 따로 들고 있는다
  const ballNow = useRef<OracleBallState>('idle')
  const failed = useRef(false)
  // 닫히거나 다시 굴린 뒤에 늦게 온 답은 버린다
  const latestRequest = useRef(0)

  const setBall = useCallback((next: OracleBallState) => {
    ballNow.current = next
    setBallState(next)
  }, [])

  const markEmpty = useCallback((next: boolean) => {
    emptyNow.current = next
    setEmpty(next)
    clearTimeout(askTimer.current)
  }, [])

  /** 열린 공을 닫는다. 열린 동안에만 받고 여러 번 불려도 한 번만 닫는다. */
  const close = useCallback(() => {
    if (ballNow.current !== 'open') return
    latestRequest.current += 1
    setResult(undefined)
    setRare(false)
    markEmpty(false)
    setBall('closing')
  }, [setBall, markEmpty])

  /** 두 바퀴를 다 굴렸을 때. 공이 다시 굴러가지 않게 곧바로 문을 연다. */
  const rolled = useCallback(({ place, radius, groups }: Request) => {
    setBall('opening')
    setDoorShut(false)
    setResult(undefined)
    setRare(false)
    setCat(false)
    setError(undefined)
    failed.current = false
    const id = ++latestRequest.current
    markEmpty(!place)
    if (!place) return
    // 가게가 있든 없든 서버를 거치지 않는다
    if (rollRare(rareDeps.random, rareDeps.chance)) {
      setRare(true)
      return
    }
    // 서버에 물을 때만 고양이를 정한다(위치가 없거나 드문 계시면 기다리는 화면이 없다). 움직임을 줄인 화면에는 내지 않는다
    const withCat = !reducedMotion && rollRare(rareDeps.random, rareDeps.catChance)
    setCat(withCat)
    const asked = pick({ lat: place.lat, lng: place.lng, radius, groups })
    // 답이 빨라도 고양이를 볼 수 있게 계시를 늦춘다. 실패는 기다리지 않는다
    const answer = withCat ? Promise.all([asked, new Promise((done) => setTimeout(done, CAT_HOLD_MS))]).then(([picked]) => picked) : asked
    answer.then(
      (picked) => {
        if (id === latestRequest.current) setResult(picked)
      },
      (e: unknown) => {
        if (id !== latestRequest.current) return
        failed.current = true
        setError(errorMessage(e, radius))
        close()
      },
    )
  }, [setBall, close, markEmpty, reducedMotion])

  const opened = useCallback(() => {
    setBall(failed.current ? 'closing' : 'open')
    // 빈 구멍이 다 열리면 조금 보여 준 뒤 위치를 묻는다. 그 전에 닫으면 묻지 않는다.
    // 그사이 위치를 받았으면 묻지 않고 공을 닫아서 다음 굴리기가 평소 계시가 되게 한다.
    if (!emptyNow.current || failed.current) return
    clearTimeout(askTimer.current)
    askTimer.current = setTimeout(() => (hasPlaceNow.current ? close() : onNeedPlace()), ASK_PLACE_MS)
  }, [setBall, close, onNeedPlace])

  /** 문이 다 닫혔을 때. 공은 아직 쉬는 자세로 돌아가는 중이라 굴릴 수 없지만 요약 줄은 이때 돌려놓는다. */
  const doorClosed = useCallback(() => {
    if (ballNow.current === 'closing') setDoorShut(true)
  }, [])
  const closed = useCallback(() => {
    setDoorShut(false)
    setBall('idle')
  }, [setBall])
  const clearError = useCallback(() => setError(undefined), [])

  // 화면을 떠난 뒤에 온 답은 버리고 위치를 묻기로 한 것도 거둔다
  useEffect(() => () => {
    latestRequest.current += 1
    clearTimeout(askTimer.current)
  }, [])

  const showing = ball === 'open' && result !== undefined
  const showingRare = ball === 'open' && rare
  const showingEmpty = ball === 'open' && empty
  // 문이 다 열렸는데 계시가 아직 오지 않았다(네트워크가 느릴 때)
  const waiting = ball === 'open' && result === undefined && !rare && !empty

  return { ball, doorShut, result: showing ? result : undefined, rare: showingRare, empty: showingEmpty, waiting, cat, error, rolled, opened, doorClosed, closed, close, clearError }
}

function errorMessage(error: unknown, radius: PickRadius) {
  if (getErrorCode(error) === 'NO_RESTAURANT_IN_RADIUS') {
    // 가장 넓은 범위에서도 없으면 넓혀 볼 수 없으니 기준 위치를 바꾸게 한다
    return radius < 2000 ? '이 범위에는 가게가 없어요. 범위를 넓혀 보세요.' : '2km 안에 가게가 없어요. 다른 곳을 기준으로 굴려 보세요.'
  }
  return '계시가 닿지 않았어요. 잠시 뒤 다시 굴려 주세요.'
}
