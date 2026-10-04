/** 로그인 뒤 돌아갈 곳. 다른 사이트로 보내지 않도록 우리 사이트 안의 경로만 받는다. */
export function safeNext(next: string | null): string {
  return next && next.startsWith('/') && !next.startsWith('//') ? next : '/'
}
