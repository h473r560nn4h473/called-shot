import axios, { type InternalAxiosRequestConfig } from 'axios'
import { tokenStore } from '@/auth/token'
import type { ErrorResponse } from '@/types/api'
import type { TokenResponse } from '@/types/auth'

/** 백엔드 호출용 공통 axios 인스턴스. 운영·개발 모두 동일 출처의 /api 로 요청한다. */
export const client = axios.create({
  baseURL: '/api',
  timeout: 10_000,
})

/** 재발급 전용(가로채기 없음). Refresh 토큰은 쿠키로 함께 간다. */
export const authClient = axios.create({
  baseURL: '/api',
  timeout: 10_000,
})

/** 에러에서 사용자에게 보여줄 메시지를 꺼낸다. 서버 ErrorResponse 가 없으면 fallback. */
export function getErrorMessage(error: unknown, fallback = '요청 처리 중 오류가 발생했습니다.'): string {
  if (axios.isAxiosError<ErrorResponse>(error)) {
    return error.response?.data?.message ?? fallback
  }
  return fallback
}

export function getErrorCode(error: unknown): string | undefined {
  return axios.isAxiosError<ErrorResponse>(error) ? error.response?.data?.code : undefined
}

// ---- 재발급: 동시에 여러 요청이 만료돼도 한 번만 묻고 여러 탭이 동시에 해도 한 탭만 서버에 묻는다 ----

const SHARED_FOR_MS = 10_000
const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel('called-shot-auth')
let shared: { token: string; at: number } | null = null

channel?.addEventListener('message', (event: MessageEvent<{ type: 'token' | 'logout'; token?: string }>) => {
  if (event.data.type === 'token' && event.data.token) {
    shared = { token: event.data.token, at: Date.now() }
    tokenStore.set(event.data.token)
  }
  if (event.data.type === 'logout') {
    tokenStore.set(null)
  }
})

async function reissueOnce(): Promise<string> {
  // 다른 탭이 방금 재발급했다면 서버에 다시 묻지 않는다(같은 Refresh 토큰을 두 번 쓰면 서버가 거절한다).
  if (shared && Date.now() - shared.at < SHARED_FOR_MS) {
    tokenStore.set(shared.token)
    return shared.token
  }
  const { data } = await authClient.post<TokenResponse>('/auth/reissue')
  tokenStore.set(data.accessToken)
  shared = { token: data.accessToken, at: Date.now() }
  channel?.postMessage({ type: 'token', token: data.accessToken })
  return data.accessToken
}

let inFlight: Promise<string> | null = null

/** 새 Access 토큰을 받는다. 이미 진행 중이면 그 결과를 함께 기다린다. */
export function reissue(): Promise<string> {
  if (!inFlight) {
    const run = () => reissueOnce()
    const locks = typeof navigator === 'undefined' ? undefined : navigator.locks
    inFlight = (locks ? locks.request('called-shot-reissue', run) : run()).finally(() => {
      inFlight = null
    })
  }
  return inFlight
}

/** 다른 탭에도 로그아웃을 알린다. */
export function broadcastLogout() {
  shared = null
  channel?.postMessage({ type: 'logout' })
}

const NO_REISSUE = ['/auth/login', '/auth/reissue', '/auth/logout']

client.interceptors.request.use((config) => {
  const token = tokenStore.get()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

client.interceptors.response.use(undefined, async (error) => {
  const config = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined
  if (!axios.isAxiosError(error) || error.response?.status !== 401 || !config || config._retried
      || NO_REISSUE.includes(config.url ?? '')) {
    throw error
  }
  config._retried = true
  try {
    const token = await reissue()
    config.headers.Authorization = `Bearer ${token}`
  }
  catch {
    tokenStore.set(null)
    throw error
  }
  return client(config)
})
