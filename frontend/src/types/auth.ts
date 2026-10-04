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
}
