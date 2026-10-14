import { authClient, client } from '@/api/client'
import type { TokenResponse } from '@/types/auth'

export type VerificationPurpose = 'SIGNUP' | 'PASSWORD_RESET'

export async function login(email: string, password: string): Promise<TokenResponse> {
  return (await authClient.post<TokenResponse>('/auth/login', { email, password })).data
}

/** 가입된 주소인지와 상관없이 항상 성공한다(가입 여부를 드러내지 않도록 서버가 그렇게 응답한다). */
export async function requestVerification(email: string, purpose: VerificationPurpose): Promise<void> {
  await client.post('/auth/email-verifications', { email, purpose })
}

/** 맞는 코드면 다음 단계에 쓸 인증 토큰을 준다. */
export async function confirmVerification(email: string, purpose: VerificationPurpose, code: string): Promise<string> {
  return (await client.post<{ verificationToken: string }>('/auth/email-verifications/confirm', { email, purpose, code }))
    .data.verificationToken
}

export async function signup(body: { verificationToken: string; password: string; nickname: string; agreedToTerms: boolean }): Promise<void> {
  await client.post('/users', body)
}

export async function resetPassword(body: { verificationToken: string; newPassword: string }): Promise<void> {
  await client.post('/auth/password-reset', body)
}

export async function nicknameExists(nickname: string): Promise<boolean> {
  return (await client.get<{ exists: boolean }>('/users/exists', { params: { nickname } })).data.exists
}
