/**
 * Access 토큰은 메모리에만 둔다(새로고침하면 사라지고 Refresh 쿠키로 다시 받는다).
 * localStorage 에 두지 않는 이유: 스크립트가 읽을 수 있는 곳에 두면 XSS 로 토큰이 새어 나갈 수 있다.
 */
type Listener = () => void

let accessToken: string | null = null
const listeners = new Set<Listener>()

export const tokenStore = {
  get: (): string | null => accessToken,
  set(token: string | null) {
    accessToken = token
    listeners.forEach((listener) => listener())
  },
  subscribe(listener: Listener): () => void {
    listeners.add(listener)
    return () => listeners.delete(listener)
  },
}
