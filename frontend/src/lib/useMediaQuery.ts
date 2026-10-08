import { useCallback, useSyncExternalStore } from 'react'

/** CSS 미디어 쿼리가 맞는지. 창 크기가 바뀌면 다시 그린다. */
export function useMediaQuery(query: string): boolean {
  // 그릴 때마다 새 함수를 넘기면 매번 구독을 풀었다 다시 건다
  const subscribe = useCallback((onChange: () => void) => {
    if (typeof window.matchMedia !== 'function') return () => {}
    const list = window.matchMedia(query)
    list.addEventListener('change', onChange)
    return () => list.removeEventListener('change', onChange)
  }, [query])
  return useSyncExternalStore(subscribe, () => typeof window.matchMedia === 'function' && window.matchMedia(query).matches)
}

/** Tailwind 의 lg 와 같은 기준(1024px 이상) */
export const WIDE_SCREEN = '(min-width: 64rem)'

/** 운영체제의 "움직임 줄이기" 설정 */
export const REDUCED_MOTION = '(prefers-reduced-motion: reduce)'

/** 움직임 줄이기 설정이 켜져 있는지. matchMedia 가 없는 환경(테스트)에서는 false. */
export function useReducedMotion(): boolean {
  return useMediaQuery(REDUCED_MOTION)
}
