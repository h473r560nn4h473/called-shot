import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { updateMenu } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import { fetchRestaurant } from '@/api/restaurant'
import Modal from '@/components/Modal'
import { Alert, Button, Spinner } from '@/components/ui'
import type { AdminRestaurant } from '@/types/admin'

/** 가게에 공개된 메뉴의 이름·가격을 한 줄씩 고친다. 숨기기·지우기는 콘텐츠 화면에서 한다. */
export default function MenuEditDialog({ restaurant, onClose }: { restaurant: AdminRestaurant; onClose: () => void }) {
  const detail = useQuery({ queryKey: ['restaurant', restaurant.id], queryFn: () => fetchRestaurant(restaurant.id) })

  return (
    <Modal title={`${restaurant.name} 메뉴`} onClose={onClose}>
      {detail.isPending && <Spinner />}
      {detail.isError && <Alert>{getErrorMessage(detail.error, '메뉴를 불러오지 못했어요(숨긴 가게는 숨김을 풀어야 보여요).')}</Alert>}
      {detail.data && detail.data.menus.length === 0 && <p className="text-sm text-muted">공개된 메뉴가 없어요.</p>}
      {detail.data && detail.data.menus.length > 0 && (
        <ul className="space-y-2.5">
          {detail.data.menus.map((m) => <MenuRow key={m.id} restaurantId={restaurant.id} menu={m} />)}
        </ul>
      )}
      <p className="mt-3 text-xs text-muted">가격을 비우면 가격을 모르는 메뉴가 돼요.</p>
    </Modal>
  )
}

function MenuRow({ restaurantId, menu }: { restaurantId: number; menu: { id: number; name: string; price: number | null } }) {
  const queryClient = useQueryClient()
  const [name, setName] = useState(menu.name)
  const [price, setPrice] = useState(menu.price === null ? '' : String(menu.price))
  const [note, setNote] = useState<{ ok: boolean; text: string }>()
  const [busy, setBusy] = useState(false)

  const save = async () => {
    if (name.trim() === '') {
      setNote({ ok: false, text: '이름을 적어 주세요.' })
      return
    }
    setBusy(true)
    setNote(undefined)
    try {
      await updateMenu(menu.id, name.trim(), price === '' ? null : Number(price))
      await queryClient.invalidateQueries({ queryKey: ['restaurant', restaurantId] })
      setNote({ ok: true, text: '저장했어요.' })
    }
    catch (e) {
      setNote({ ok: false, text: getErrorMessage(e, '저장하지 못했어요.') })
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <li>
      <div className="flex gap-2">
        <input aria-label={`${menu.name} 이름`} value={name} maxLength={50} onChange={(e) => setName(e.target.value)}
               className="min-w-0 flex-1 rounded-md border border-line bg-white/5 px-3 py-2 text-sm text-text outline-none focus:border-[#8f7cf0]" />
        <input aria-label={`${menu.name} 가격`} value={price} inputMode="numeric" placeholder="가격"
               onChange={(e) => setPrice(e.target.value.replace(/\D/g, '').slice(0, 8))}
               className="w-24 rounded-md border border-line bg-white/5 px-3 py-2 text-right text-sm text-text outline-none focus:border-[#8f7cf0]" />
        <Button aria-label={`${menu.name} 저장`} disabled={busy} onClick={() => void save()} className="!px-3 !py-2 !text-sm">저장</Button>
      </div>
      {note && <p className={`mt-1 text-xs ${note.ok ? 'text-ok' : 'text-bad'}`}>{note.text}</p>}
    </li>
  )
}
