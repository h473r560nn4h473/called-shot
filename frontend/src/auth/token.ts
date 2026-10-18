/**
 * Access 토큰은 메모리에만 둔다(새로고침하면 사라지고 Refresh 쿠키로 다시 받는다).
 * localStorage 에 두지 않는 이유: 스크립트가 읽을 수 있는 곳에 두면 XSS 로 토큰이 새어 나갈 수 있다.
 */
type Listener = () => void

let accessToken: string | null = null
// 앱을 열 때 Refresh 쿠키로 로그인을 되살리는 중인지. 그동안은 비회원인지 아직 모른다
let restoring = false
const listeners = new Set<Listener>()

export const tokenStore = {
  get: (): string | null => accessToken,
  set(token: string | null) {
    accessToken = token
    listeners.forEach((listener) => listener())
  },
  isRestoring: (): boolean => restoring,
  setRestoring(value: boolean) {
    restoring = value
    listeners.forEach((listener) => listener())
  },
  subscribe(listener: Listener): () => void {
    listeners.add(listener)
    return () => listeners.delete(listener)
  },
}

/** 토큰 본문(sub·exp). 읽을 수 없으면 null */
export function tokenPayload(token: string): { sub?: unknown; exp?: number } | null {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(payload)) as { sub?: unknown; exp?: number }
  }
  catch {
    return null
  }
}
