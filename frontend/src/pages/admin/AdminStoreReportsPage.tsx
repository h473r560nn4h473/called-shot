import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { approveStoreReport, fetchStoreReportEvidence, rejectStoreReport, storeReportQueue } from '@/api/admin'
import { getErrorCode, getErrorMessage } from '@/api/client'
import Pager from '@/components/Pager'
import { Alert, Badge, Button, Card, Spinner, StatusPill } from '@/components/ui'
import { foodGroupLabel } from '@/lib/foodGroups'
import { toDataUrl } from '@/lib/dataUrl'
import { formatDay } from '@/lib/format'
import { STORE_REPORT_TYPES } from '@/lib/storeReport'
import { ReasonDialog, Tabs } from '@/pages/admin/AdminParts'
import type { AdminStoreReport } from '@/types/admin'
import type { ApprovalStatus, StoreReportType } from '@/types/content'

const STATUSES: { value: ApprovalStatus; label: string }[] = [
  { value: 'PENDING', label: '대기' },
  { value: 'APPROVED', label: '승인' },
  { value: 'REJECTED', label: '반려' },
]

const TYPES: { value: StoreReportType | 'ALL'; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'NEW', label: STORE_REPORT_TYPES.NEW },
  { value: 'CLOSURE', label: STORE_REPORT_TYPES.CLOSURE },
  { value: 'UPDATE', label: STORE_REPORT_TYPES.UPDATE },
]

/** 가게 제보 심사: 새 가게는 만들고 폐업은 증거를 보고 숨기며 정보 수정은 적힌 칸만 고친다. */
export default function AdminStoreReportsPage() {
  const [status, setStatus] = useState<ApprovalStatus>('PENDING')
  const [type, setType] = useState<StoreReportType | 'ALL'>('ALL')
  const [page, setPage] = useState(0)
  const queue = useQuery({
    queryKey: ['admin', 'store-reports', status, type, page],
    queryFn: () => storeReportQueue(status, type === 'ALL' ? undefined : type, page),
    placeholderData: keepPreviousData,
  })

  return (
    <div className="space-y-3">
      <Tabs options={STATUSES} value={status} onChange={(s) => { setStatus(s); setPage(0) }} />
      <Tabs options={TYPES} value={type} onChange={(t) => { setType(t); setPage(0) }} />
      {queue.isPending && <Spinner />}
      {queue.isError && <Alert>{getErrorMessage(queue.error)}</Alert>}
      {queue.isSuccess && queue.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">처리할 제보가 없어요.</Card>}
      <ul className="space-y-3">
        {queue.data?.content.map((report) => <ReportCard key={report.id} report={report} />)}
      </ul>
      {queue.data && <Pager page={page} totalPages={queue.data.totalPages} onChange={setPage} />}
    </div>
  )
}

function ReportCard({ report }: { report: AdminStoreReport }) {
  const queryClient = useQueryClient()
  const [rejecting, setRejecting] = useState(false)
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  // 제보 목록만 다시 불러온다(열어 둔 증거 사진은 다시 받지 않는다).
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['admin', 'store-reports'] })

  const act = async (run: () => Promise<void>) => {
    setBusy(true)
    setError(undefined)
    try {
      await run()
      setRejecting(false)
      await refresh()
    }
    catch (e) {
      setError(getErrorMessage(e, '처리하지 못했어요.'))
      // 다른 관리자가 먼저 처리했거나 회원이 취소했으면 지금 상태로 다시 보여 준다
      const code = getErrorCode(e)
      if (code === 'STORE_REPORT_NOT_PENDING' || code === 'STORE_REPORT_NOT_FOUND') void refresh()
    }
    finally {
      setBusy(false)
    }
  }

  const proposed = [report.name, report.foodGroup && foodGroupLabel(report.foodGroup), report.address].filter(Boolean).join(' · ')
  const current = [report.restaurantName, report.restaurantFoodGroup && foodGroupLabel(report.restaurantFoodGroup), report.restaurantAddress]
    .filter(Boolean).join(' · ')

  return (
    <li>
      <Card className="p-4 text-sm">
        <div className="flex items-center gap-2">
          <Badge tone="notice">{STORE_REPORT_TYPES[report.type]}</Badge>
          <b className="truncate text-[15px]">{report.restaurantName ?? report.name}</b>
          <StatusPill status={report.status} />
          <span className="ml-auto shrink-0 text-xs text-muted">{formatDay(report.createdAt)}</span>
        </div>
        <p className="mt-1 text-xs text-muted">{report.nickname ?? '탈퇴한 회원'}</p>
        {report.type !== 'NEW' && current && <p className="mt-2 text-xs">지금: {current}</p>}
        {report.type !== 'CLOSURE' && proposed && (
          <p className="mt-1 text-xs">{report.type === 'UPDATE' ? '바꿀 내용: ' : ''}{proposed}</p>
        )}
        {report.lat !== null && report.lng !== null && (
          <p className="mt-0.5 text-[11px] text-muted">찾은 좌표 {report.lat.toFixed(5)}, {report.lng.toFixed(5)}</p>
        )}
        {report.description && <p className="mt-2 break-words whitespace-pre-wrap">{report.description}</p>}
        {report.type === 'CLOSURE' && (
          <div className="mt-3">
            {report.evidenceIds.length > 0
              ? <Evidence reportId={report.id} imageIds={report.evidenceIds} />
              : <p className="text-xs text-muted">증거 사진이 지워졌어요(처리 후 30일이 지났음).</p>}
          </div>
        )}
        {report.status === 'REJECTED' && report.rejectReason && <p className="mt-2 text-xs text-bad">반려 사유: {report.rejectReason}</p>}
        {error && <div className="mt-2"><Alert>{error}</Alert></div>}
        {report.status === 'PENDING' && (
          <div className="mt-3 flex gap-2">
            <Button className="flex-1" disabled={busy} onClick={() => void act(() => approveStoreReport(report.id))}>승인</Button>
            <Button variant="sub" className="flex-1" disabled={busy} onClick={() => setRejecting(true)}>반려</Button>
          </div>
        )}
      </Card>
      {rejecting && (
        <ReasonDialog title="가게 제보 반려" label="반려 사유" submitLabel="반려하기" busy={busy} error={error}
                      onClose={() => setRejecting(false)}
                      onSubmit={(reason) => void act(() => rejectStoreReport(report.id, reason))} />
      )}
    </li>
  )
}

/** 증거 사진은 눌렀을 때만 받아 온다(관리자 토큰이 필요한 비공개 파일). */
function Evidence({ reportId, imageIds }: { reportId: number; imageIds: number[] }) {
  const [open, setOpen] = useState(false)
  const photos = useQuery({
    queryKey: ['admin', 'store-report-evidence', reportId, imageIds],
    queryFn: () => Promise.all(imageIds.map(async (imageId) => toDataUrl(await fetchStoreReportEvidence(reportId, imageId)))),
    enabled: open,
    staleTime: Infinity,
  })

  if (!open) return <button type="button" onClick={() => setOpen(true)} className="text-xs font-bold text-sky">증거 보기</button>
  if (photos.isError) return <p className="text-xs text-bad">{getErrorMessage(photos.error, '증거 사진을 불러오지 못했어요.')}</p>
  if (!photos.data) return <Spinner label="증거 사진을 불러오는 중" />
  return (
    <div className="flex gap-1.5 overflow-x-auto">
      {photos.data.map((src, i) => (
        <img key={imageIds[i]} src={src} alt={`증거 사진 ${i + 1}`} className="max-h-64 rounded-[4px] border border-line" />
      ))}
    </div>
  )
}
