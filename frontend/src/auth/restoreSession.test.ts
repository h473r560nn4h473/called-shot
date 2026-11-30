import { AxiosError, type AxiosAdapter } from 'axios'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { authClient, broadcastLogout } from '@/api/client'
import { tokenStore } from '@/auth/token'
import { restoreSession } from '@/auth/useAuth'

let answer: 'offline' | 'rejected' | 'ok' = 'offline'
let reissueCalls = 0

beforeEach(() => {
  answer = 'offline'
  reissueCalls = 0
  broadcastLogout()
  tokenStore.set(null)
  authClient.defaults.adapter = ((config) => {
    reissueCalls++
    const response = { data: { accessToken: 'new-token', expiresIn: 1800 }, status: 200, statusText: '', headers: {}, config }
    if (answer === 'ok') return Promise.resolve(response)
    return Promise.reject(answer === 'offline'
      ? new AxiosError('Network Error', 'ERR_NETWORK', config)
      : new AxiosError('fail', 'ERR', config, null, { ...response, status: 401, data: { code: 'INVALID_REFRESH_TOKEN' } }))
  }) as AxiosAdapter
})

afterEach(() => {
  tokenStore.set(null)
})

test('연결이 끊겨 로그인을 되살리지 못했으면 연결이 돌아올 때 다시 묻는다', async () => {
  await restoreSession()
  expect(tokenStore.get()).toBeNull()

  answer = 'ok'
  window.dispatchEvent(new Event('online'))

  await vi.waitFor(() => expect(tokenStore.get()).toBe('new-token'))
})

test('화면으로 돌아올 때도 다시 묻고 또 끊겨 있으면 다음 기회를 기다린다', async () => {
  await restoreSession()

  window.dispatchEvent(new Event('focus'))
  await vi.waitFor(() => expect(reissueCalls).toBe(2))
  // 실패한 응답이 처리돼 다음 기회를 다시 기다리게 될 때까지 한 박자 쉰다
  await new Promise((resolve) => setTimeout(resolve, 0))
  answer = 'ok'
  window.dispatchEvent(new Event('focus'))

  await vi.waitFor(() => expect(tokenStore.get()).toBe('new-token'))
})

test('서버가 거절했으면 다시 묻지 않는다', async () => {
  answer = 'rejected'
  await restoreSession()

  window.dispatchEvent(new Event('online'))
  window.dispatchEvent(new Event('focus'))
  await new Promise((resolve) => setTimeout(resolve, 20))

  expect(reissueCalls).toBe(1)
})
