import { client } from '@/api/client'
import type { PostDetail, PostList, PostSearchField, PostType, VoteResult, VoteType } from '@/types/content'

export type PostInput = { type?: PostType; title: string; contentHtml: string; pinned: boolean }

export async function listPosts(params: { q?: string; field?: PostSearchField; page: number }): Promise<PostList> {
  return (await client.get<PostList>('/posts', { params: { ...params, size: 20 } })).data
}

export async function fetchPost(id: number): Promise<PostDetail> {
  return (await client.get<PostDetail>(`/posts/${id}`)).data
}

export async function writePost(input: PostInput): Promise<PostDetail> {
  return (await client.post<PostDetail>('/posts', input)).data
}

export async function editPost(id: number, input: PostInput): Promise<PostDetail> {
  return (await client.put<PostDetail>(`/posts/${id}`, input)).data
}

export async function deletePost(id: number): Promise<void> {
  await client.delete(`/posts/${id}`)
}

/** 본문에 넣을 사진을 먼저 올리고 주소를 받는다. */
export async function uploadPostImage(file: File): Promise<{ id: number; url: string }> {
  const form = new FormData()
  form.append('file', file)
  return (await client.post<{ id: number; url: string }>('/posts/images', form)).data
}

export async function votePost(id: number, type: VoteType): Promise<VoteResult> {
  return (await client.post<VoteResult>(`/posts/${id}/votes`, { type })).data
}
