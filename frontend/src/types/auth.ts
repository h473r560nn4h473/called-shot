/** 백엔드 auth·user DTO 와 짝. */
export type TokenResponse = { accessToken: string; expiresIn: number }

export type Role = 'USER' | 'ADMIN'

export type Me = {
  id: number
  email: string | null
  nickname: string
  role: Role
  profileImageUrl: string | null
  hasPassword: boolean
  socialProviders: string[]
  /** false 면 약관 동의 화면부터 거쳐야 한다(외부 계정으로 처음 점등한 회원) */
  termsAgreed?: boolean
}
