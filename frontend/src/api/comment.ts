import { client } from '@/api/client'
import type { Comment, Page } from '@/types/content'

/** 댓글이 달리는 곳: 리뷰 또는 게시글 */
export type CommentTarget = { kind: 'reviews' | 'posts'; id: number }

export async function fetchComments(target: CommentTarget, page = 0): Promise<Page<Comment>> {
  return (await client.get<Page<Comment>>(`/${target.kind}/${target.id}/comments`, { params: { page, size: 20 } })).data
}

export async function writeComment(target: CommentTarget, content: string, parentId?: number): Promise<Comment> {
  return (await client.post<Comment>(`/${target.kind}/${target.id}/comments`, { content, parentId })).data
}

export async function editComment(id: number, content: string): Promise<Comment> {
  return (await client.put<Comment>(`/comments/${id}`, { content })).data
}

export async function deleteComment(id: number): Promise<void> {
  await client.delete(`/comments/${id}`)
}
