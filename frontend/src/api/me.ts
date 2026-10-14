import { client } from '@/api/client'
import type { Me } from '@/types/auth'
import type { MenuSubmission, MyComment, Page, PostSummary, Review } from '@/types/content'

export async function fetchMe(): Promise<Me> {
  return (await client.get<Me>('/users/me')).data
}

export async function changeNickname(nickname: string): Promise<Me> {
  return (await client.patch<Me>('/users/me', { nickname })).data
}

export async function changeProfileImage(file: File): Promise<Me> {
  const form = new FormData()
  form.append('file', file)
  return (await client.put<Me>('/users/me/profile-image', form)).data
}

export async function removeProfileImage(): Promise<void> {
  await client.delete('/users/me/profile-image')
}

/** 성공하면 모든 기기에서 로그아웃된다(다시 로그인해야 한다). */
export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  await client.patch('/users/me/password', { currentPassword, newPassword })
}

/** 외부 계정으로 처음 점등한 회원이 지금 판의 약관에 동의한다. */
export async function agreeToTerms(): Promise<void> {
  await client.post('/users/me/terms-agreement')
}

/** 비밀번호가 있는 회원은 password 이고 소셜로만 가입한 회원은 confirmation("탈퇴합니다"). */
export async function withdraw(body: { password?: string; confirmation?: string }): Promise<void> {
  await client.delete('/users/me', { data: body })
}

/** 연동을 시작할 소셜 로그인 주소. 그 주소로 이동하면 연동 뒤 /me 로 돌아온다. */
export async function startSocialLink(provider: string): Promise<string> {
  return (await client.post<{ authorizationUrl: string }>(`/users/me/social-accounts/${provider}/link`)).data.authorizationUrl
}

export async function unlinkSocial(provider: string): Promise<void> {
  await client.delete(`/users/me/social-accounts/${provider}`)
}

export async function myReviews(page = 0, size = 5): Promise<Page<Review>> {
  return (await client.get<Page<Review>>('/users/me/reviews', { params: { page, size } })).data
}

export async function myReview(id: number): Promise<Review> {
  return (await client.get<Review>(`/users/me/reviews/${id}`)).data
}

export async function myPosts(page = 0, size = 5): Promise<Page<PostSummary>> {
  return (await client.get<Page<PostSummary>>('/users/me/posts', { params: { page, size } })).data
}

export async function myComments(page = 0, size = 5): Promise<Page<MyComment>> {
  return (await client.get<Page<MyComment>>('/users/me/comments', { params: { page, size } })).data
}

export async function myMenuSubmissions(page = 0, size = 20): Promise<Page<MenuSubmission>> {
  return (await client.get<Page<MenuSubmission>>('/users/me/menu-submissions', { params: { page, size } })).data
}
