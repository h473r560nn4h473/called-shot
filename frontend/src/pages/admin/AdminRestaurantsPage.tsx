import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { hideRestaurant, searchAdminRestaurants, unhideRestaurant } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import Pager from '@/components/Pager'
import { Alert, Badge, Card, Spinner } from '@/components/ui'
import { formatCategory } from '@/lib/format'
import { ReasonDialog, SearchRow } from '@/pages/admin/AdminParts'
import MenuEditDialog from '@/pages/admin/MenuEditDialog'
import type { AdminRestaurant } from '@/types/admin'

/** 음식점: 폐업 등으로 뽑기·검색에서 뺄 가게를 사유와 함께 숨기거나 되돌리고 가게 메뉴의 이름·가격을 고친다. */
export default function AdminRestaurantsPage() {
  const [q, setQ] = useState<string>()
  const [hiddenOnly, setHiddenOnly] = useState(false)
  const [page, setPage] = useState(0)
  const [hiding, setHiding] = useState<AdminRestaurant>()
  const [editingMenus, setEditingMenus] = useState<AdminRestaurant>()
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  const queryClient = useQueryClient()
  const list = useQuery({
    queryKey: ['admin', 'restaurants', q, hiddenOnly, page],
    queryFn: () => searchAdminRestaurants({ q, hidden: hiddenOnly || undefined, page }),
    placeholderData: keepPreviousData,
  })

  const act = async (run: () => Promise<void>) => {
    setBusy(true)
    setError(undefined)
    try {
      await run()
      setHiding(undefined)
      await queryClient.invalidateQueries({ queryKey: ['admin', 'restaurants'] })
    }
    catch (e) {
      setError(getErrorMessage(e, '처리하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-3">
      <SearchRow placeholder="가게 이름" onSearch={(v) => { setQ(v || undefined); setPage(0) }} />
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" className="accent-violet" checked={hiddenOnly} onChange={(e) => { setHiddenOnly(e.target.checked); setPage(0) }} />
        숨긴 가게만
      </label>
      {error && !hiding && <Alert>{error}</Alert>}
      {list.isPending && <Spinner />}
      {list.isError && <Alert>{getErrorMessage(list.error)}</Alert>}
      {list.isSuccess && list.data.content.length === 0 && <Card className="p-6 text-center text-sm text-muted">찾는 가게가 없어요.</Card>}
      {list.data && list.data.content.length > 0 && (
        <Card className="overflow-hidden">
          <ul>
            {list.data.content.map((r) => (
              <li key={r.id} className="border-t border-line px-4 py-3 text-sm first:border-t-0">
                <div className="flex items-center gap-2">
                  <b>{r.name}</b>
                  {r.source === 'MEMBER' && <Badge tone="notice">회원 제보</Badge>}
                  {r.hidden && <Badge tone="hidden">숨김</Badge>}
                  <span className="ml-auto flex gap-3">
                    <button type="button" onClick={() => setEditingMenus(r)} className="text-xs font-bold text-sky">메뉴</button>
                    {r.hidden
                      ? <button type="button" disabled={busy} onClick={() => void act(() => unhideRestaurant(r.id))} className="text-xs font-bold text-sky">숨김 해제</button>
                      : <button type="button" onClick={() => setHiding(r)} className="text-xs font-bold text-bad">숨기기</button>}
                  </span>
                </div>
                <p className="mt-0.5 text-xs text-muted">{formatCategory(r.category)}{r.roadAddress && ` · ${r.roadAddress}`}</p>
                {r.hidden && r.hiddenReason && <p className="mt-0.5 text-xs text-[#c4b0ff]">사유: {r.hiddenReason}</p>}
              </li>
            ))}
          </ul>
        </Card>
      )}
      {list.data && <Pager page={page} totalPages={list.data.totalPages} onChange={setPage} />}
      {editingMenus && <MenuEditDialog restaurant={editingMenus} onClose={() => setEditingMenus(undefined)} />}
      {hiding && (
        <ReasonDialog title={`${hiding.name} 숨기기`} label="숨기는 이유" submitLabel="숨기기" busy={busy} error={error}
                      onClose={() => setHiding(undefined)} onSubmit={(reason) => void act(() => hideRestaurant(hiding.id, reason))} />
      )}
    </div>
  )
}
