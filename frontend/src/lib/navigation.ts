/**
 * 로그인 뒤 돌아갈 곳. 다른 사이트로 보내지 않도록 우리 사이트 안의 경로만 받는다.
 * 브라우저는 역슬래시를 슬래시처럼 읽어 "/\x.com" 을 다른 사이트로 여기므로 역슬래시도 막는다.
 */
export function safeNext(next: string | null): string {
  return next && next.startsWith('/') && !next.startsWith('//') && !next.includes('\\') ? next : '/'
}
