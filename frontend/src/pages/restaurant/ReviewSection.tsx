import { useInfiniteQuery, useQueryClient, type InfiniteData } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { deleteReview, restaurantReviews, voteReview } from '@/api/review'
import { useAuth } from '@/auth/useAuth'
import { useRequireLogin } from '@/auth/useRequireLogin'
import CommentThread from '@/components/comments/CommentThread'
import ReportDialog from '@/components/ReportDialog'
import { Alert, Badge, Card, Spinner, Stars } from '@/components/ui'
import VoteButtons from '@/components/VoteButtons'
import { formatDay } from '@/lib/format'
import { flattenPages } from '@/lib/pages'
import type { Page, Review, ReviewSort, VoteType } from '@/types/content'

const SORTS: { value: ReviewSort; label: string }[] = [
  { value: 'latest', label: '최신순' },
  { value: 'recommended', label: '추천순' },
]

/** 가게의 공개 리뷰 목록. 정렬을 바꿀 수 있고 10개씩 더 불러온다. */
export default function ReviewSection({ restaurantId, count }: { restaurantId: number; count: number }) {
  const { isAdmin } = useAuth()
  const [sort, setSort] = useState<ReviewSort>('latest')
  const list = useInfiniteQuery({
    queryKey: ['reviews', restaurantId, sort],
    queryFn: ({ pageParam }) => restaurantReviews(restaurantId, sort, pageParam),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.page + 1 < last.totalPages ? last.page + 1 : undefined),
  })
  const reviews = flattenPages(list.data)

  return (
    <Card>
      <div className="flex items-center justify-between gap-2 px-4 pt-3.5 pb-2">
        <h2 className="text-sm font-bold">후기 {count}</h2>
        <div className="flex items-center gap-2">
          <div className="flex text-xs">
            {SORTS.map((s) => (
              <button key={s.value} type="button" aria-pressed={sort === s.value} onClick={() => setSort(s.value)}
                      className={`px-1.5 ${sort === s.value ? 'font-bold text-sky' : 'text-muted'}`}>
                {s.label}
              </button>
            ))}
          </div>
          {!isAdmin && <Link to={`/restaurants/${restaurantId}/reviews/new`}
                className="rounded-md bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] px-3 py-1.5 text-sm font-bold text-white shadow-[0_0_14px_rgba(130,100,255,.35)]">
            후기 쓰기
          </Link>}
        </div>
      </div>
      {list.isPending && <Spinner label="후기를 불러오는 중" />}
      {list.isError && <div className="px-4 pb-4"><Alert>{getErrorMessage(list.error, '후기를 불러오지 못했어요.')}</Alert></div>}
      {list.isSuccess && reviews.length === 0 && <p className="px-4 pb-4 text-sm text-muted">아직 공개된 후기가 없어요.</p>}
      <ul>
        {reviews.map((review) => <ReviewItem key={review.id} review={review} />)}
      </ul>
      {list.hasNextPage && (
        <button type="button" onClick={() => void list.fetchNextPage()} className="w-full border-t border-line py-3 text-sm text-sky">
          후기 더 보기
        </button>
      )}
    </Card>
  )
}

function ReviewItem({ review }: { review: Review }) {
  const { me, isAdmin } = useAuth()
  const requireLogin = useRequireLogin()
  const queryClient = useQueryClient()
  const [voting, setVoting] = useState(false)
  const [showComments, setShowComments] = useState(false)
  const [reporting, setReporting] = useState(false)
  const [error, setError] = useState<string>()
  const mine = me !== undefined && review.author.id === me.id

  const vote = async (type: VoteType) => {
    if (!requireLogin()) return
    setVoting(true)
    setError(undefined)
    try {
      const result = await voteReview(review.id, type)
      // 두 정렬의 목록 모두에서 이 리뷰의 표를 바꾼다(화면은 늘 받아 둔 목록에서 그린다)
      queryClient.setQueriesData<InfiniteData<Page<Review>>>({ queryKey: ['reviews', review.restaurantId] }, (old) => old && {
        ...old,
        pages: old.pages.map((p) => ({ ...p, content: p.content.map((r) => (r.id === review.id ? { ...r, ...result } : r)) })),
      })
    }
    catch (e) {
      setError(getErrorMessage(e, '추천하지 못했어요.'))
    }
    finally {
      setVoting(false)
    }
  }

  const remove = async () => {
    if (!window.confirm('후기를 지울까요?')) return
    try {
      await deleteReview(review.id)
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['reviews', review.restaurantId] }),
        queryClient.invalidateQueries({ queryKey: ['restaurant', review.restaurantId] }),
        queryClient.invalidateQueries({ queryKey: ['me'] }),
      ])
    }
    catch (e) {
      setError(getErrorMessage(e, '후기를 지우지 못했어요.'))
    }
  }

  return (
    <li className="border-t border-line px-4 py-3 text-sm leading-relaxed">
      <div className="flex items-center gap-2 text-[13px]">
        {review.author.profileImageUrl
          ? <img src={review.author.profileImageUrl} alt="" className="h-6.5 w-6.5 rounded-full object-cover" />
          : <span aria-hidden="true" className="h-6.5 w-6.5 rounded-full bg-gradient-to-br from-sky to-violet" />}
        <b>{review.author.nickname}</b>
        <Stars value={review.rating} />
        {/* 공개된 리뷰는 관리자가 영수증을 보고 승인한 것이다 */}
        {review.status === 'APPROVED' && <Badge tone="ok">영수증 인증</Badge>}
        <span className="ml-auto text-xs text-muted">{formatDay(review.createdAt)}</span>
      </div>
      {review.menus.length > 0 && (
        <p className="mt-1.5 flex flex-wrap gap-1">
          {review.menus.map((m) => <span key={m.id} className="rounded-sm border border-line bg-white/5 px-1.5 py-0.5 text-[11px] text-sky">{m.name}</span>)}
        </p>
      )}
      <p className="mt-1.5 break-words whitespace-pre-wrap">{review.content}</p>
      {review.photos.length > 0 && (
        <div className="mt-2 flex gap-1.5 overflow-x-auto">
          {review.photos.map((p) => (
            <a key={p.id} href={p.url} target="_blank" rel="noreferrer" className="shrink-0">
              <img src={p.url} alt="후기 사진" className="h-20 w-20 rounded-[4px] object-cover" />
            </a>
          ))}
        </div>
      )}
      <div className="mt-2.5 flex flex-wrap items-center gap-2">
        <VoteButtons upCount={review.upCount} downCount={review.downCount} myVote={review.myVote} busy={voting} onVote={(type) => void vote(type)} />
        <button type="button" aria-expanded={showComments} onClick={() => setShowComments(!showComments)} className="text-xs text-muted">
          답신 {review.commentCount}
        </button>
        <span className="ml-auto flex gap-3 text-xs text-muted">
          {mine ? (
            <>
              <Link to={`/reviews/${review.id}/edit`} state={{ review }}>고치기</Link>
              <button type="button" onClick={() => void remove()}>지우기</button>
            </>
          ) : !isAdmin && (
            <button type="button" aria-label="후기 신고" onClick={() => requireLogin() && setReporting(true)}>신고</button>
          )}
        </span>
      </div>
      {error && <p className="mt-1 text-xs text-bad">{error}</p>}
      {showComments && <div className="mt-3 rounded-md border border-line bg-night/60 p-3"><CommentThread target={{ kind: 'reviews', id: review.id }} /></div>}
      {reporting && <ReportDialog targetType="REVIEW" targetId={review.id} onClose={() => setReporting(false)} />}
    </li>
  )
}
