import { useSyncExternalStore } from 'react'

/** CSS 미디어 쿼리가 맞는지. 창 크기가 바뀌면 다시 그린다. */
export function useMediaQuery(query: string): boolean {
  return useSyncExternalStore(
    (onChange) => {
      if (typeof window.matchMedia !== 'function') return () => {}
      const list = window.matchMedia(query)
      list.addEventListener('change', onChange)
      return () => list.removeEventListener('change', onChange)
    },
    () => typeof window.matchMedia === 'function' && window.matchMedia(query).matches,
  )
}

/** Tailwind 의 lg 와 같은 기준(1024px 이상) */
export const WIDE_SCREEN = '(min-width: 64rem)'

/** 운영체제의 "움직임 줄이기" 설정 */
export const REDUCED_MOTION = '(prefers-reduced-motion: reduce)'

/** 움직임 줄이기 설정이 켜져 있는지. matchMedia 가 없는 환경(테스트)에서는 false. */
export function useReducedMotion(): boolean {
  return useMediaQuery(REDUCED_MOTION)
}
