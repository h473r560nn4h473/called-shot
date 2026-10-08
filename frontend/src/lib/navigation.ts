/**
 * 로그인 뒤 돌아갈 곳. 다른 사이트로 보내지 않도록 우리 사이트 안의 경로만 받는다.
 * 브라우저는 역슬래시를 슬래시처럼 읽어 "/\x.com" 을 다른 사이트로 여기므로 역슬래시도 막는다.
 */
export function safeNext(next: string | null): string {
  return next && next.startsWith('/') && !next.startsWith('//') && !next.includes('\\') ? next : '/'
}

/** 소셜 로그인은 다른 사이트를 거쳐 돌아오므로 돌아갈 곳을 이 탭에 잠시 적어 둔다. */
const AFTER_LOGIN_KEY = 'called-shot:after-login'

export function rememberAfterLogin(next: string | null) {
  try {
    sessionStorage.setItem(AFTER_LOGIN_KEY, safeNext(next))
  }
  catch {
    // 적어 두지 못하면 로그인 뒤 첫 화면으로 간다
  }
}

/** 적어 둔 곳을 꺼내고 지운다(없으면 첫 화면). */
export function takeAfterLogin(): string {
  try {
    const next = sessionStorage.getItem(AFTER_LOGIN_KEY)
    sessionStorage.removeItem(AFTER_LOGIN_KEY)
    return safeNext(next)
  }
  catch {
    return '/'
  }
}
