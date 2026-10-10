import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { searchUsers, suspendUser, unsuspendUser } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import Modal from '@/components/Modal'
import Pager from '@/components/Pager'
import { Alert, Badge, Button, Card, Spinner, TextArea } from '@/components/ui'
import { formatDay } from '@/lib/format'
import { USER_STATUSES } from '@/lib/labels'
import { SearchRow } from '@/pages/admin/AdminParts'
import type { AdminUser, UserStatus } from '@/types/admin'

const PERIODS = [1, 3, 7, 30, 90, 365]

/** 회원: 닉네임·이메일로 찾고 기간을 정하거나 무기한으로 정지·해제한다. 권한은 화면에서 바꾸지 않는다. */
export default function AdminUsersPage() {
  const [q, setQ] = useState<string>()
  const [status, setStatus] = useState<UserStatus>()
  const [page, setPage] = useState(0)
  const [suspending, setSuspending] = useState<AdminUser>()
  const list = useQuery({ queryKey: ['admin', 'users', q, status, page], queryFn: () => searchUsers({ q, status, page }), placeholderData: keepPreviousData })

  return (
    <div className="space-y-3">
      <SearchRow placeholder="닉네임이나 이메일" onSearch={(v) => { setQ(v || undefined); setPage(0) }}>
        <label htmlFor="user-status" className="sr-only">상태</label>
        <select id="user-status" value={status ?? ''} onChange={(e) => { setStatus((e.target.value || undefined) as UserStatus | undefined); setPage(0) }}
                className="rounded-md border border-line bg-night px-2 text-sm text-text">
          <option value="">모든 상태</option>
          {(Object.entries(USER_STATUSES) as [UserStatus, string][]).map(([v, label]) => <option key={v} value={v}>{label}</option>)}
        </select>
      </SearchRow>
      {list.isPending && <Spinner />}
      {list.isError && <Alert>{getErrorMessage(list.error)}</Alert>}
      {list.isSuccess && list.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">찾는 회원이 없어요.</Card>}
      {list.data && list.data.content.length > 0 && (
        <Card className="overflow-hidden">
          <ul>{list.data.content.map((u) => <UserRow key={u.id} user={u} onSuspend={() => setSuspending(u)} />)}</ul>
        </Card>
      )}
      {list.data && <Pager page={page} totalPages={list.data.totalPages} onChange={setPage} />}
      {suspending && <SuspendDialog user={suspending} onClose={() => setSuspending(undefined)} />}
    </div>
  )
}

function UserRow({ user: u, onSuspend }: { user: AdminUser; onSuspend: () => void }) {
  const queryClient = useQueryClient()
  const [error, setError] = useState<string>()
  const unsuspend = async () => {
    try {
      await unsuspendUser(u.id)
      await queryClient.invalidateQueries({ queryKey: ['admin'] })
    }
    catch (e) {
      setError(getErrorMessage(e, '정지를 풀지 못했어요.'))
    }
  }
  return (
    <li className="border-t border-line px-4 py-3 text-sm first:border-t-0">
      <div className="flex items-center gap-2">
        <b>{u.nickname}</b>
        {u.role === 'ADMIN' && <Badge tone="notice">관리자</Badge>}
        <Badge tone={u.status === 'ACTIVE' ? 'ok' : u.status === 'SUSPENDED' ? 'bad' : 'hidden'}>{USER_STATUSES[u.status]}</Badge>
        <span className="ml-auto">
          {u.status === 'ACTIVE' && u.role !== 'ADMIN' && <button type="button" onClick={onSuspend} className="text-xs font-bold text-bad">정지</button>}
          {u.status === 'SUSPENDED' && <button type="button" onClick={() => void unsuspend()} className="text-xs font-bold text-sky">정지 해제</button>}
        </span>
      </div>
      <p className="mt-0.5 text-xs text-muted">
        {u.email ?? '이메일 없음(소셜 가입)'} · 가입 {formatDay(u.createdAt)}
        {u.status === 'SUSPENDED' && ` · ${u.suspendedUntil ? `${formatDay(u.suspendedUntil)}까지` : '무기한'} 정지`}
      </p>
      {error && <p className="mt-1 text-xs text-bad">{error}</p>}
    </li>
  )
}

function SuspendDialog({ user, onClose }: { user: AdminUser; onClose: () => void }) {
  const queryClient = useQueryClient()
  const [days, setDays] = useState('7')
  const [reason, setReason] = useState('')
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  const submit = async () => {
    if (reason.trim() === '') {
      setError('정지 사유를 적어 주세요.')
      return
    }
    setBusy(true)
    setError(undefined)
    try {
      await suspendUser(user.id, days === 'forever' ? null : Number(days), reason.trim())
      await queryClient.invalidateQueries({ queryKey: ['admin'] })
      onClose()
    }
    catch (e) {
      setError(getErrorMessage(e, '정지하지 못했어요.'))
      setBusy(false)
    }
  }

  return (
    <Modal title={`${user.nickname} 정지`} onClose={onClose}>
      <label htmlFor="suspend-days" className="mb-1.5 block text-xs font-bold text-muted">기간</label>
      <select id="suspend-days" value={days} onChange={(e) => setDays(e.target.value)} className="w-full rounded-md border border-line bg-night px-3 py-2 text-sm text-text">
        {PERIODS.map((d) => <option key={d} value={d}>{d}일</option>)}
        <option value="forever">무기한</option>
      </select>
      <TextArea className="mt-3" label="정지 사유" maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} />
      <p className="mt-1 text-xs text-muted">정지되면 바로 로그아웃되고, 회원에게 알림이 가요.</p>
      {error && <div className="mt-2"><Alert>{error}</Alert></div>}
      <div className="mt-4 flex gap-2">
        <Button variant="sub" className="flex-1" onClick={onClose}>취소</Button>
        <Button variant="main" className="flex-1" disabled={busy} onClick={() => void submit()}>정지하기</Button>
      </div>
    </Modal>
  )
}
