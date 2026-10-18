import { AxiosError, AxiosHeaders, type AxiosResponse, type InternalAxiosRequestConfig } from 'axios'
import { expect, test } from 'vitest'
import { client, getErrorMessage, UPLOAD_TIMEOUT_MS } from '@/api/client'
import type { ErrorResponse } from '@/types/api'

function axiosErrorWith(data: ErrorResponse): AxiosError<ErrorResponse> {
  const config = { headers: new AxiosHeaders() }
  const response: AxiosResponse<ErrorResponse> = {
    data,
    status: 404,
    statusText: 'Not Found',
    headers: {},
    config,
  }
  return new AxiosError('Request failed', 'ERR_BAD_REQUEST', config, null, response)
}

test('ErrorResponse가 있으면 서버 메시지를 쓴다', () => {
  const error = axiosErrorWith({ code: 'NOT_FOUND', message: '가게를 찾을 수 없습니다.', fieldErrors: [] })

  expect(getErrorMessage(error)).toBe('가게를 찾을 수 없습니다.')
})

test('응답이 없는 에러는 fallback을 쓴다', () => {
  expect(getErrorMessage(new AxiosError('Network Error'))).toBe('요청 처리 중 오류가 발생했습니다.')
})

test('일반 Error는 fallback을 쓴다', () => {
  expect(getErrorMessage(new Error('x'), '실패')).toBe('실패')
})

test('사진을 올리는 요청만 기다리는 시간을 늘린다', async () => {
  const sent: InternalAxiosRequestConfig[] = []
  const adapter = async (config: InternalAxiosRequestConfig): Promise<AxiosResponse> => {
    sent.push(config)
    return { data: {}, status: 200, statusText: 'OK', headers: {}, config }
  }

  await client.post('/posts/images', new FormData(), { adapter })
  await client.post('/posts', { title: 'x' }, { adapter })

  expect(sent.map((c) => c.timeout)).toEqual([UPLOAD_TIMEOUT_MS, 10_000])
})
