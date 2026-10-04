import { AxiosError, AxiosHeaders } from 'axios'
import { expect, test } from 'vitest'
import { shouldRetry } from '@/lib/retry'

function httpError(status: number): AxiosError {
  const config = { headers: new AxiosHeaders() }
  return new AxiosError('fail', 'ERR', config, null, { data: {}, status, statusText: '', headers: {}, config })
}

test('4xx 는 다시 시도해도 같은 결과라 재시도하지 않는다', () => {
  expect(shouldRetry(0, httpError(400))).toBe(false)
  expect(shouldRetry(0, httpError(404))).toBe(false)
})

test('서버 오류·연결 실패는 한 번만 다시 시도한다', () => {
  expect(shouldRetry(0, httpError(503))).toBe(true)
  expect(shouldRetry(0, new AxiosError('Network Error'))).toBe(true)
  expect(shouldRetry(1, httpError(503))).toBe(false)
})
