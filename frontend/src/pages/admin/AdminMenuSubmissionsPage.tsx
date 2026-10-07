import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { menuSubmissionQueue, removeMenuPhoto, reviewMenuSubmission } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import Pager from '@/components/Pager'
import { Alert, Button, Card, Field, Spinner, StatusPill } from '@/components/ui'
import { formatDay } from '@/lib/format'
import { Tabs } from '@/pages/admin/AdminParts'
import type { AdminMenuSubmission } from '@/types/admin'
import type { ApprovalStatus } from '@/types/content'

const STATUSES: { value: ApprovalStatus; label: string }[] = [
  { value: 'PENDING', label: '대기' },
  { value: 'APPROVED', label: '승인' },
  { value: 'REJECTED', label: '반려' },
]

/** 메뉴 등록 신청: 메뉴판 사진과 맞는 메뉴만 골라 승인하고 뺀 메뉴는 반려한다. */
export default function AdminMenuSubmissionsPage() {
  const [status, setStatus] = useState<ApprovalStatus>('PENDING')
  const [page, setPage] = useState(0)
  const queue = useQuery({
    queryKey: ['admin', 'menu-submissions', status, page],
    queryFn: () => menuSubmissionQueue(status, page),
    placeholderData: keepPreviousData,
  })

  return (
    <div className="space-y-3">
      <Tabs options={STATUSES} value={status} onChange={(s) => { setStatus(s); setPage(0) }} />
      {queue.isPending && <Spinner />}
      {queue.isError && <Alert>{getErrorMessage(queue.error)}</Alert>}
      {queue.isSuccess && queue.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">처리할 신청이 없어요.</Card>}
      <ul className="space-y-3">
        {queue.data?.content.map((s) => <SubmissionCard key={s.id} submission={s} />)}
      </ul>
      {queue.data && <Pager page={page} totalPages={queue.data.totalPages} onChange={setPage} />}
    </div>
  )
}

function SubmissionCard({ submission: s }: { submission: AdminMenuSubmission }) {
  const queryClient = useQueryClient()
  const [approved, setApproved] = useState<number[]>(s.items.map((i) => i.id))
  const [reason, setReason] = useState('')
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  const pending = s.status === 'PENDING'
  const leftOut = s.items.length - approved.length

  const run = async (action: () => Promise<void>) => {
    setBusy(true)
    setError(undefined)
    try {
      await action()
      await queryClient.invalidateQueries({ queryKey: ['admin'] })
    }
    catch (e) {
      setError(getErrorMessage(e, '처리하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  const submit = () => {
    if (leftOut > 0 && reason.trim() === '') {
      setError('뺀 메뉴의 반려 사유를 적어 주세요.')
      return
    }
    void run(() => reviewMenuSubmission(s.id, approved, leftOut > 0 ? reason.trim() : undefined))
  }

  return (
    <li>
      <Card className="p-4 text-sm lg:grid lg:grid-cols-[220px_1fr] lg:gap-4">
        <div>
          {s.photoUrl
            ? <a href={s.photoUrl} target="_blank" rel="noreferrer"><img src={s.photoUrl} alt="메뉴판 사진" className="max-h-64 w-full rounded-[4px] border border-line object-contain" /></a>
            : <p className="text-xs text-muted">사진이 내려졌어요.</p>}
        </div>
        <div className="mt-3 lg:mt-0">
          <div className="flex items-center gap-2">
            <b className="text-[15px]">{s.restaurantName}</b>
            <StatusPill status={s.status} />
            <span className="ml-auto text-xs text-muted">{s.submitterNickname} · {formatDay(s.createdAt)}</span>
          </div>
          <ul className="mt-2 space-y-1">
            {s.items.map((item) => (
              <li key={item.id}>
                <label className="flex items-center gap-2">
                  {pending && (
                    <input type="checkbox" className="accent-violet" checked={approved.includes(item.id)}
                           onChange={(e) => setApproved(e.target.checked ? [...approved, item.id] : approved.filter((x) => x !== item.id))} />
                  )}
                  <span>{item.name}</span>
                  <span className="text-muted">{item.price === null ? '가격 없음' : `${item.price.toLocaleString('ko-KR')}원`}</span>
                  {!pending && <StatusPill status={item.status} />}
                </label>
              </li>
            ))}
          </ul>
          {s.rejectReason && <p className="mt-2 text-xs text-bad">반려 사유: {s.rejectReason}</p>}
          {pending && (
            <>
              {leftOut > 0 && <Field className="mt-3" label="뺀 메뉴의 반려 사유" value={reason} maxLength={200} onChange={(e) => setReason(e.target.value)} />}
              <p className="mt-2 text-xs text-muted">체크한 {approved.length}개 승인, 나머지 {leftOut}개 반려</p>
            </>
          )}
          {error && <div className="mt-2"><Alert>{error}</Alert></div>}
          {pending && <Button className="mt-3 w-full" disabled={busy} onClick={submit}>처리하기</Button>}
          {s.status === 'APPROVED' && s.photoUrl && (
            <Button variant="sub" className="mt-3 w-full" disabled={busy}
                    onClick={() => window.confirm('메뉴판 사진을 내릴까요? 직전 사진이 다시 보여요.') && void run(() => removeMenuPhoto(s.id))}>
              메뉴판 사진 내리기
            </Button>
          )}
        </div>
      </Card>
    </li>
  )
}
