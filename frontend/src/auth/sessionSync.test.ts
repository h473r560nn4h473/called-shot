import { QueryClient } from '@tanstack/react-query'
import { afterEach, expect, test } from 'vitest'
import { followSession } from '@/auth/sessionSync'
import { tokenStore } from '@/auth/token'

/** 서버가 주는 Access 토큰처럼 sub(회원 id)를 담은 가짜 토큰 */
const tokenFor = (userId: number, nonce = 0) =>
  `h.${btoa(JSON.stringify({ sub: String(userId), n: nonce })).replace(/=+$/, '')}.s`

function clientWithCachedQuery() {
  const client = new QueryClient()
  client.setQueryData(['posts', 'detail', 5], { myVote: null })
  return client
}

const invalidated = (client: QueryClient) => client.getQueryState(['posts', 'detail', 5])?.isInvalidated

afterEach(() => tokenStore.set(null))

test('비회원으로 받아 둔 데이터는 로그인(세션 복구)되면 다시 받는다', () => {
  const client = clientWithCachedQuery()
  const stop = followSession(client)
  tokenStore.set(tokenFor(1))

  expect(invalidated(client)).toBe(true)
  stop()
})

test('다른 탭에서 다른 회원으로 바뀌어도 다시 받는다', () => {
  tokenStore.set(tokenFor(1))
  const client = clientWithCachedQuery()
  const stop = followSession(client)
  tokenStore.set(tokenFor(2))

  expect(invalidated(client)).toBe(true)
  stop()
})

test('같은 회원의 토큰 재발급으로는 다시 받지 않는다', () => {
  tokenStore.set(tokenFor(1))
  const client = clientWithCachedQuery()
  const stop = followSession(client)
  tokenStore.set(tokenFor(1, 1))

  expect(invalidated(client)).toBe(false)
  stop()
})
