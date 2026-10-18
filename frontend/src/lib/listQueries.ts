import { infiniteQueryOptions } from '@tanstack/react-query'
import { restaurantReviews } from '@/api/review'
import type { Page, Review, ReviewSort } from '@/types/content'

/** 가게 후기 목록(10개씩 더 받는다). 가게 화면이 가게 정보와 함께 미리 받을 수 있게 한곳에 둔다 */
export function reviewListOptions(restaurantId: number, sort: ReviewSort) {
  return infiniteQueryOptions({
    queryKey: ['reviews', restaurantId, sort],
    queryFn: ({ pageParam }): Promise<Page<Review>> => restaurantReviews(restaurantId, sort, pageParam),
    initialPageParam: 0,
    getNextPageParam: (last: Page<Review>) => (last.page + 1 < last.totalPages ? last.page + 1 : undefined),
  })
}

