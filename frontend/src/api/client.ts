import axios, { type InternalAxiosRequestConfig } from 'axios'
import { tokenPayload, tokenStore } from '@/auth/token'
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

/**
 * 보내는 요청(후기·글·신청·제보·사진)이 실패했을 때의 문구. 응답을 받지 못했으면(연결 끊김·시간 초과) 서버에 저장됐는지
 * 알 수 없으므로 문제가 생겼다고 알리고 올라가지 않았을 때 할 일을 retry 로 덧붙인다.
 */
export function sendErrorMessage(error: unknown, retry: string, fallback: string): string {
  if (axios.isAxiosError(error) && !error.response && error.code !== 'ERR_CANCELED') {
    return `보내는 중에 문제가 생겼어요. ${retry}`
  }
  return getErrorMessage(error, fallback)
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
    // 받아 둔 토큰도 버린다. 남겨 두면 곧이어 재발급할 때 로그아웃한 사람의 토큰을 되살린다.
    shared = null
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

/** 서버가 Refresh 토큰을 받지 않았을 때(만료·폐기)만 로그아웃으로 본다. 연결이 끊기거나 늦은 것은 로그아웃이 아니다 */
export function isSessionRejected(error: unknown): boolean {
  const status = axios.isAxiosError(error) ? error.response?.status : undefined
  return status === 401 || status === 403
}

/** 만료까지 이만큼 남지 않았으면 요청 전에 미리 새로 받는다 */
const RENEW_BEFORE_MS = 60_000

function expiresSoon(token: string): boolean {
  const exp = tokenPayload(token)?.exp
  return typeof exp === 'number' && exp * 1000 - Date.now() < RENEW_BEFORE_MS
}

/** 사진을 올리는 요청은 휴대폰 데이터로 몇 MB 를 보내므로 기다리는 시간을 넉넉히 준다 */
export const UPLOAD_TIMEOUT_MS = 60_000

client.interceptors.request.use(async (config) => {
  let token = tokenStore.get()
  // 공개 화면은 만료된 토큰을 비회원으로 받아 401 이 오지 않는다. 그러면 내 표·계시 기록이 비회원 것으로 남으므로
  // 만료가 가까우면 보내기 전에 새로 받는다
  if (token && !NO_REISSUE.includes(config.url ?? '') && expiresSoon(token)) {
    try {
      token = await reissue()
    }
    catch (e) {
      if (isSessionRejected(e)) {
        tokenStore.set(null)
        token = null
      }
    }
  }
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  if (config.data instanceof FormData) config.timeout = UPLOAD_TIMEOUT_MS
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
  catch (e) {
    // 연결 문제로 재발급만 못 한 것이면 로그아웃하지 않는다(쓰던 글이 로그인 안내로 바뀌며 사라지지 않게)
    if (isSessionRejected(e)) tokenStore.set(null)
    throw error
  }
  return client(config)
})
