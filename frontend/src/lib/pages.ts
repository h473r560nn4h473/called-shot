import type { InfiniteData } from '@tanstack/react-query'
import type { Page } from '@/types/content'

/**
 * "더 보기"로 받은 여러 쪽을 한 목록으로. 쪽은 번호(offset)로 나뉘어서 그 사이에 새 항목이 생기거나
 * 추천순 순서가 바뀌면 앞 쪽의 항목이 다음 쪽에 다시 나올 수 있다. 그런 항목은 처음 것만 남긴다.
 */
export function flattenPages<T extends { id: number }>(data: InfiniteData<Page<T>> | { pages: Page<T>[] } | undefined): T[] {
  const seen = new Set<number>()
  return (data?.pages ?? []).flatMap((p) => p.content).filter((item) => !seen.has(item.id) && seen.add(item.id) !== undefined)
}
