import type { QueryClient } from '@tanstack/react-query'
import { tokenStore } from '@/auth/token'

/** 토큰에 담긴 회원 id(sub). 읽을 수 없으면 토큰 자체를 쓴다(다른 사람으로 본다). */
function subjectOf(token: string | null): string | null {
  if (!token) return null
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return String(JSON.parse(atob(payload)).sub)
  }
  catch {
    return token
  }
}

/**
 * 로그인한 사람이 바뀌면(새로고침 뒤 세션 복구·로그인·로그아웃·다른 탭) 그 전 사람 기준으로 받아 둔 데이터를 다시 받는다.
 * 공개 화면은 토큰 없이도 응답하므로 세션이 돌아오기 전에 받은 "내 표" 같은 값이 그대로 남지 않게 하려는 것이다.
 * 같은 사람의 토큰 재발급으로는 다시 받지 않는다. 그만두는 함수를 돌려준다.
 */
export function followSession(queryClient: QueryClient): () => void {
  let subject = subjectOf(tokenStore.get())
  return tokenStore.subscribe(() => {
    const next = subjectOf(tokenStore.get())
    if (next === subject) return
    subject = next
    void queryClient.invalidateQueries()
  })
}
