import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { rejectReport, reportDetail, reportQueue, resolveReport } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import Modal from '@/components/Modal'
import Pager from '@/components/Pager'
import { Alert, Badge, Button, Card, Spinner } from '@/components/ui'
import { formatDay } from '@/lib/format'
import { CONTENT_TYPES, REPORT_REASONS } from '@/lib/labels'
import type { ReportGroup } from '@/types/admin'

/** 신고: 처리 전 신고를 대상별로 묶어 보고 숨김 처리하거나 기각한다. */
export default function AdminReportsPage() {
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<ReportGroup>()
  const queue = useQuery({ queryKey: ['admin', 'reports', page], queryFn: () => reportQueue(page), placeholderData: keepPreviousData })

  return (
    <div className="space-y-3">
      {queue.isPending && <Spinner />}
      {queue.isError && <Alert>{getErrorMessage(queue.error)}</Alert>}
      {queue.isSuccess && queue.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">처리할 신고가 없어요.</Card>}
      {queue.data && queue.data.content.length > 0 && (
        <Card className="overflow-hidden">
          <ul>
            {queue.data.content.map((g) => (
              <li key={`${g.targetType}-${g.targetId}`} className="border-t border-line first:border-t-0">
                <button type="button" onClick={() => setOpen(g)} className="flex w-full items-center gap-2.5 px-4 py-3 text-left text-sm">
                  <Badge tone="notice" className="shrink-0">{CONTENT_TYPES[g.targetType]}</Badge>
                  <span className="min-w-0 flex-1 truncate">{g.preview ?? '(지워진 대상)'}</span>
                  {(g.targetHidden || g.targetDeleted) && <Badge tone={g.targetDeleted ? 'bad' : 'hidden'} className="shrink-0">{g.targetDeleted ? '삭제됨' : '숨김'}</Badge>}
                  <span className="shrink-0 text-xs font-bold text-pink">{g.reportCount}건</span>
                  <span className="shrink-0 text-xs text-muted">{formatDay(g.lastReportedAt)}</span>
                </button>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {queue.data && <Pager page={page} totalPages={queue.data.totalPages} onChange={setPage} />}
      {open && <ReportDetailDialog group={open} onClose={() => setOpen(undefined)} />}
    </div>
  )
}

function ReportDetailDialog({ group, onClose }: { group: ReportGroup; onClose: () => void }) {
  const queryClient = useQueryClient()
  const detail = useQuery({ queryKey: ['admin', 'report', group.targetType, group.targetId], queryFn: () => reportDetail(group.targetType, group.targetId) })
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  const act = async (run: () => Promise<void>) => {
    setBusy(true)
    setError(undefined)
    try {
      await run()
      await queryClient.invalidateQueries({ queryKey: ['admin'] })
      onClose()
    }
    catch (e) {
      setError(getErrorMessage(e, '처리하지 못했어요.'))
      setBusy(false)
    }
  }

  return (
    <Modal title={`${CONTENT_TYPES[group.targetType]} 신고 ${group.reportCount}건`} onClose={onClose}>
      {detail.isPending && <Spinner />}
      {detail.isError && <Alert>{getErrorMessage(detail.error)}</Alert>}
      {detail.data && (
        <>
          <p className="rounded-md bg-glass-strong p-3 text-sm break-words whitespace-pre-wrap">{detail.data.preview ?? '(지워진 대상)'}</p>
          <p className="mt-1 text-xs text-muted">{detail.data.deleted ? '작성자가 지웠어요.' : detail.data.hidden ? '지금 숨겨져 있어요.' : '지금 공개돼 있어요.'}</p>
          <ul className="mt-3 space-y-2">
            {detail.data.reports.map((r) => (
              <li key={r.id} className="rounded-md border border-line p-2.5 text-sm">
                <div className="flex gap-2 text-xs">
                  <b>{REPORT_REASONS[r.reason]}</b>
                  <span className="text-muted">{r.reporter.nickname} · {formatDay(r.createdAt)}</span>
                </div>
                {r.detail && <p className="mt-1">{r.detail}</p>}
              </li>
            ))}
          </ul>
          {error && <div className="mt-3"><Alert>{error}</Alert></div>}
          <div className="mt-4 flex gap-2">
            <Button variant="sub" className="flex-1" disabled={busy}
                    onClick={() => void act(() => rejectReport(group.targetType, group.targetId))}>기각</Button>
            <Button className="flex-1" disabled={busy}
                    onClick={() => void act(() => resolveReport(group.targetType, group.targetId))}>숨김 처리</Button>
          </div>
          <p className="mt-2 text-xs text-muted">기각하면 신고로 자동 숨겨졌던 대상이 다시 보여요. 어느 쪽이든 신고한 사람에게 결과가 알림으로 가요.</p>
        </>
      )}
    </Modal>
  )
}
