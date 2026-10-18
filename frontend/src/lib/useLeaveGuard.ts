import { useCallback, useEffect, useRef } from 'react'
import { useBlocker } from 'react-router'

/**
 * 쓰던 내용이 있는데 다른 화면으로 가거나 창을 닫으려 하면 한 번 묻는다(탭 줄·종·뒤로 단추·휴대폰 뒤로 가기 모두).
 * 다 올린 뒤 넘어갈 때는 allowLeave 를 먼저 불러 묻지 않게 한다.
 */
export function useLeaveGuard(when: boolean): () => void {
  const leaving = useRef(false)
  const blocker = useBlocker(({ currentLocation, nextLocation }) =>
    when && !leaving.current && currentLocation.pathname !== nextLocation.pathname)

  useEffect(() => {
    if (blocker.state !== 'blocked') return
    if (window.confirm('쓰던 내용이 사라져요. 나갈까요?')) blocker.proceed()
    else blocker.reset()
  }, [blocker])

  // 새로고침·창 닫기는 브라우저가 직접 묻는다
  useEffect(() => {
    if (!when) return
    const onBeforeUnload = (event: BeforeUnloadEvent) => event.preventDefault()
    window.addEventListener('beforeunload', onBeforeUnload)
    return () => window.removeEventListener('beforeunload', onBeforeUnload)
  }, [when])

  return useCallback(() => {
    leaving.current = true
  }, [])
}
