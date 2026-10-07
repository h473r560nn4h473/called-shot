import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { actionLogs } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import Pager from '@/components/Pager'
import { Alert, Card, Spinner } from '@/components/ui'
import { formatDay } from '@/lib/format'
import { ADMIN_ACTIONS, ADMIN_TARGETS } from '@/lib/labels'
import type { AdminAction, AdminTargetType } from '@/types/admin'

/** 조치 이력: 관리자가 한 일을 최신순으로 보고 조치·대상 종류로 거른다. */
export default function AdminLogsPage() {
  const [action, setAction] = useState<AdminAction>()
  const [targetType, setTargetType] = useState<AdminTargetType>()
  const [page, setPage] = useState(0)
  const list = useQuery({
    queryKey: ['admin', 'logs', action, targetType, page],
    queryFn: () => actionLogs({ action, targetType, page }),
    placeholderData: keepPreviousData,
  })

  return (
    <div className="space-y-3">
      <div className="flex gap-2">
        <Select id="log-action" label="조치" value={action} options={ADMIN_ACTIONS} allLabel="모든 조치"
                onChange={(v) => { setAction(v as AdminAction | undefined); setPage(0) }} />
        <Select id="log-target" label="대상" value={targetType} options={ADMIN_TARGETS} allLabel="모든 대상"
                onChange={(v) => { setTargetType(v as AdminTargetType | undefined); setPage(0) }} />
      </div>
      {list.isPending && <Spinner />}
      {list.isError && <Alert>{getErrorMessage(list.error)}</Alert>}
      {list.isSuccess && list.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">기록이 없어요.</Card>}
      {list.data && list.data.content.length > 0 && (
        <Card className="overflow-hidden">
          <ul>
            {list.data.content.map((log) => (
              <li key={log.id} className="border-t border-line px-4 py-2.5 text-sm first:border-t-0 lg:grid lg:grid-cols-[110px_140px_1fr_120px] lg:items-center lg:gap-3">
                <b>{ADMIN_ACTIONS[log.action]}</b>
                <span className="ml-2 text-xs text-muted lg:ml-0">{ADMIN_TARGETS[log.targetType]} #{log.targetId}</span>
                <p className="mt-0.5 truncate text-xs text-muted lg:mt-0">{log.memo ?? ''}</p>
                <p className="text-xs text-muted lg:text-right">{log.admin.nickname} · {formatDay(log.createdAt)}</p>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {list.data && <Pager page={page} totalPages={list.data.totalPages} onChange={setPage} />}
    </div>
  )
}

function Select({ id, label, value, options, allLabel, onChange }: {
  id: string; label: string; value?: string; options: Record<string, string>; allLabel: string; onChange: (v: string | undefined) => void
}) {
  return (
    <>
      <label htmlFor={id} className="sr-only">{label}</label>
      <select id={id} value={value ?? ''} onChange={(e) => onChange(e.target.value || undefined)}
              className="min-w-0 flex-1 rounded-md border border-line bg-night px-2 py-2 text-sm text-text lg:flex-none">
        <option value="">{allLabel}</option>
        {Object.entries(options).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
      </select>
    </>
  )
}
