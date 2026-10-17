import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { approveReview, fetchReceipt, rejectReview, reviewQueue } from '@/api/admin'
import { getErrorCode, getErrorMessage } from '@/api/client'
import Pager from '@/components/Pager'
import { Alert, Button, Card, Spinner, Stars, StatusPill } from '@/components/ui'
import { toDataUrl } from '@/lib/dataUrl'
import { formatDay } from '@/lib/format'
import { ReasonDialog, Tabs } from '@/pages/admin/AdminParts'
import type { AdminReview } from '@/types/admin'
import type { ApprovalStatus } from '@/types/content'

const STATUSES: { value: ApprovalStatus; label: string }[] = [
  { value: 'PENDING', label: '대기' },
  { value: 'APPROVED', label: '승인' },
  { value: 'REJECTED', label: '반려' },
]

/** 리뷰 승인: 영수증의 가게 이름·날짜를 보고 승인하거나 사유와 함께 반려한다. */
export default function AdminReviewsPage() {
  const [status, setStatus] = useState<ApprovalStatus>('PENDING')
  const [page, setPage] = useState(0)
  const queue = useQuery({ queryKey: ['admin', 'reviews', status, page], queryFn: () => reviewQueue(status, page), placeholderData: keepPreviousData })

  return (
    <div className="space-y-3">
      <Tabs options={STATUSES} value={status} onChange={(s) => { setStatus(s); setPage(0) }} />
      {queue.isPending && <Spinner />}
      {queue.isError && <Alert>{getErrorMessage(queue.error)}</Alert>}
      {queue.isSuccess && queue.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">처리할 리뷰가 없어요.</Card>}
      <ul className="space-y-3">
        {queue.data?.content.map((item) => <ReviewCard key={item.review.id} item={item} />)}
      </ul>
      {queue.data && <Pager page={page} totalPages={queue.data.totalPages} onChange={setPage} />}
    </div>
  )
}

function ReviewCard({ item }: { item: AdminReview }) {
  const { review, receiptUrl } = item
  const queryClient = useQueryClient()
  const [rejecting, setRejecting] = useState(false)
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  const act = async (run: () => Promise<void>) => {
    setBusy(true)
    setError(undefined)
    try {
      await run()
      setRejecting(false)
      await queryClient.invalidateQueries({ queryKey: ['admin'] })
    }
    catch (e) {
      // 확인하는 사이 작성자가 고쳤으면 새로 불러와 다시 보게 한다
      if (getErrorCode(e) === 'REVIEW_CHANGED') void queryClient.invalidateQueries({ queryKey: ['admin', 'reviews'] })
      setError(getErrorMessage(e, '처리하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <li>
      <Card className="p-4 text-sm">
        <div className="flex items-center gap-2">
          <b className="text-[15px]">{review.restaurantName}</b>
          <StatusPill status={review.status} hidden={review.hidden} />
          <span className="ml-auto text-xs text-muted">{formatDay(review.createdAt)}</span>
        </div>
        <p className="mt-1 text-xs text-muted">
          {review.author.nickname} · <Stars value={review.rating} /> · 방문 {review.visitDate}
          {review.menus.length > 0 && ` · ${review.menus.map((m) => m.name).join(', ')}`}
        </p>
        <p className="mt-2 break-words whitespace-pre-wrap">{review.content}</p>
        {review.photos.length > 0 && (
          <div className="mt-2 flex gap-1.5 overflow-x-auto">
            {review.photos.map((p) => <a key={p.id} href={p.url} target="_blank" rel="noreferrer" className="shrink-0"><img loading="lazy" src={p.thumbUrl ?? p.url} alt="리뷰 사진" className="h-16 w-16 rounded-[4px] object-cover" /></a>)}
          </div>
        )}
        <div className="mt-3">
          {receiptUrl ? <Receipt url={receiptUrl} /> : <p className="text-xs text-muted">영수증이 지워졌어요(처리 후 30일이 지났거나 없음).</p>}
        </div>
        {review.status === 'REJECTED' && review.rejectReason && <p className="mt-2 text-xs text-bad">반려 사유: {review.rejectReason}</p>}
        {error && <div className="mt-2"><Alert>{error}</Alert></div>}
        {review.status === 'PENDING' && (
          <div className="mt-3 flex gap-2">
            <Button className="flex-1" disabled={busy} onClick={() => void act(() => approveReview(review.id, review.updatedAt))}>승인</Button>
            <Button variant="sub" className="flex-1" disabled={busy} onClick={() => setRejecting(true)}>반려</Button>
          </div>
        )}
      </Card>
      {rejecting && (
        <ReasonDialog title="리뷰 반려" label="반려 사유" submitLabel="반려하기" busy={busy} error={error}
                      onClose={() => setRejecting(false)}
                      onSubmit={(reason) => void act(() => rejectReview(review.id, reason, review.updatedAt))} />
      )}
    </li>
  )
}

/** 영수증은 눌렀을 때만 받아 온다(관리자 토큰이 필요한 비공개 파일). */
function Receipt({ url }: { url: string }) {
  const [open, setOpen] = useState(false)
  const receipt = useQuery({
    queryKey: ['admin', 'receipt', url],
    queryFn: async () => toDataUrl(await fetchReceipt(url)),
    enabled: open,
    staleTime: Infinity,
  })

  if (!open) return <button type="button" onClick={() => setOpen(true)} className="text-xs font-bold text-sky">영수증 보기</button>
  if (receipt.isError) return <p className="text-xs text-bad">{getErrorMessage(receipt.error, '영수증을 불러오지 못했어요.')}</p>
  return receipt.data ? <img src={receipt.data} alt="영수증" className="max-h-80 rounded-[4px] border border-line" /> : <Spinner label="영수증을 불러오는 중" />
}
