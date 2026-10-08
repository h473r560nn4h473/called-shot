import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { contents, deleteContent, hideContent, unhideContent } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import Pager from '@/components/Pager'
import { Alert, Badge, Card, Spinner } from '@/components/ui'
import { formatDay } from '@/lib/format'
import { CONTENT_TYPES } from '@/lib/labels'
import { Tabs } from '@/pages/admin/AdminParts'
import type { ContentFilter, ModeratedContent } from '@/types/admin'
import type { ModerationTargetType } from '@/types/content'

const TYPES = (Object.entries(CONTENT_TYPES) as [ModerationTargetType, string][]).map(([value, label]) => ({ value, label }))
const FILTERS: { value: ContentFilter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'HIDDEN', label: '숨김' },
  { value: 'DELETED', label: '삭제됨' },
]

/** 콘텐츠: 리뷰·글·댓글·메뉴를 숨기거나 되돌리거나 지운다. 내용은 고칠 수 없다. */
export default function AdminContentsPage() {
  const [type, setType] = useState<ModerationTargetType>('REVIEW')
  const [filter, setFilter] = useState<ContentFilter>('ALL')
  const [page, setPage] = useState(0)
  const list = useQuery({ queryKey: ['admin', 'contents', type, filter, page], queryFn: () => contents(type, filter, page), placeholderData: keepPreviousData })

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap justify-between gap-2">
        <Tabs options={TYPES} value={type} onChange={(t) => { setType(t); setPage(0) }} />
        <Tabs options={FILTERS} value={filter} onChange={(f) => { setFilter(f); setPage(0) }} />
      </div>
      {list.isPending && <Spinner />}
      {list.isError && <Alert>{getErrorMessage(list.error)}</Alert>}
      {list.isSuccess && list.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">해당하는 {CONTENT_TYPES[type]}가 없어요.</Card>}
      {list.data && list.data.content.length > 0 && (
        <Card className="overflow-hidden">
          <ul>{list.data.content.map((c) => <ContentRow key={c.id} type={type} content={c} />)}</ul>
        </Card>
      )}
      {list.data && <Pager page={page} totalPages={list.data.totalPages} onChange={setPage} />}
    </div>
  )
}

function ContentRow({ type, content: c }: { type: ModerationTargetType; content: ModeratedContent }) {
  const queryClient = useQueryClient()
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  const act = async (run: () => Promise<void>) => {
    setBusy(true)
    setError(undefined)
    try {
      await run()
      await queryClient.invalidateQueries({ queryKey: ['admin'] })
    }
    catch (e) {
      setError(getErrorMessage(e, '처리하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <li className="border-t border-line px-4 py-3 text-sm first:border-t-0">
      <div className="flex items-start gap-2">
        <p className="min-w-0 flex-1 break-words">{c.preview}</p>
        {c.deleted && <Badge tone="bad" className="shrink-0">삭제됨</Badge>}
        {c.hidden && !c.deleted && <Badge tone="hidden" className="shrink-0">숨김</Badge>}
      </div>
      <div className="mt-1.5 flex items-center gap-3 text-xs text-muted">
        <span>#{c.id} · {formatDay(c.createdAt)}</span>
        {!c.deleted && (
          <span className="ml-auto flex gap-3">
            {c.hidden
              ? <button type="button" disabled={busy} onClick={() => void act(() => unhideContent(type, c.id))} className="text-sky">숨김 해제</button>
              : <button type="button" disabled={busy} onClick={() => void act(() => hideContent(type, c.id))} className="text-sky">숨기기</button>}
            <button type="button" disabled={busy} className="text-bad"
                    onClick={() => window.confirm('지우면 되돌릴 수 없어요. 지울까요?') && void act(() => deleteContent(type, c.id))}>
              삭제
            </button>
          </span>
        )}
      </div>
      {error && <p className="mt-1 text-xs text-bad">{error}</p>}
    </li>
  )
}
