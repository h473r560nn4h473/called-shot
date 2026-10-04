import axios from 'axios'

/**
 * 조회 실패 시 다시 시도할지. 4xx(잘못된 요청·권한·없음)는 다시 보내도 같으므로 바로 오류를 보여 주고
 * 서버 오류나 연결 실패만 한 번 더 시도한다.
 */
export function shouldRetry(failureCount: number, error: unknown): boolean {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status
    if (status !== undefined && status >= 400 && status < 500) {
      return false
    }
  }
  return failureCount < 1
}
