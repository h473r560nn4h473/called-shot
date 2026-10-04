import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { authClient, broadcastLogout, client } from '@/api/client'
import { tokenStore } from '@/auth/token'

function respond(config: InternalAxiosRequestConfig, status: number, data: unknown) {
  const response = { data, status, statusText: '', headers: {}, config }
  if (status >= 400) {
    return Promise.reject(new AxiosError('fail', 'ERR', config, null, response))
  }
  return Promise.resolve(response)
}

let reissueCalls = 0
let reissueWorks = true

beforeEach(() => {
  reissueCalls = 0
  reissueWorks = true
  // 앞 테스트에서 받아 둔 토큰을 쓰지 않도록 로그아웃 상태에서 시작한다
  broadcastLogout()
  tokenStore.set('old-token')
  // 보호된 API: 새 토큰일 때만 성공
  client.defaults.adapter = ((config) =>
    config.headers.Authorization === 'Bearer new-token' || config.url === '/auth/login'
      ? config.url === '/auth/login'
        ? respond(config, 401, { code: 'INVALID_CREDENTIALS' })
        : respond(config, 200, { ok: true })
      : respond(config, 401, { code: 'UNAUTHORIZED' })) as AxiosAdapter
  authClient.defaults.adapter = ((config) => {
    reissueCalls++
    return reissueWorks
      ? new Promise((resolve) => setTimeout(() => resolve(respond(config, 200, { accessToken: 'new-token', expiresIn: 1800 })), 5))
      : respond(config, 401, { code: 'INVALID_REFRESH_TOKEN' })
  }) as AxiosAdapter
})

afterEach(() => {
  tokenStore.set(null)
  vi.restoreAllMocks()
})

test('토큰이 만료돼 401 이 오면 재발급 뒤 원래 요청을 다시 보낸다', async () => {
  const { data } = await client.get('/users/me')

  expect(data).toEqual({ ok: true })
  expect(tokenStore.get()).toBe('new-token')
  expect(reissueCalls).toBe(1)
})

test('동시에 여러 요청이 401 을 받아도 재발급은 한 번만 한다', async () => {
  await Promise.all([client.get('/a'), client.get('/b'), client.get('/c')])

  expect(reissueCalls).toBe(1)
})

test('재발급도 실패하면 로그아웃 상태가 되고 원래 오류를 돌려준다', async () => {
  reissueWorks = false

  await expect(client.get('/users/me')).rejects.toMatchObject({ response: { status: 401 } })
  expect(tokenStore.get()).toBeNull()
})

test('로그인 요청의 401 은 재발급하지 않는다', async () => {
  await expect(client.post('/auth/login', {})).rejects.toMatchObject({ response: { status: 401 } })

  expect(reissueCalls).toBe(0)
})
