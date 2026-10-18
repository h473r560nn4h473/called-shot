import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useNavigate, useParams } from 'react-router'
import { sendErrorMessage } from '@/api/client'
import { submitMenus } from '@/api/menuSubmission'
import { fetchRestaurant } from '@/api/restaurant'
import { useAuth } from '@/auth/useAuth'
import PageHeader from '@/components/PageHeader'
import { Alert, Button, Card, Spinner } from '@/components/ui'
import { TOO_LARGE_IMAGE, withinSize } from '@/lib/upload'
import { useFilePreview } from '@/lib/useFilePreview'
import { LoginPrompt } from '@/pages/me/MePage'

const MAX_ITEMS = 30

type Row = { key: number; name: string; price: string }

/** 메뉴판 사진과 메뉴 목록을 올려 메뉴 등록을 신청한다. 관리자가 확인한 뒤 메뉴판에 오른다. */
export default function MenuSubmissionPage() {
  const id = Number(useParams().id)
  const { isLoggedIn } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const restaurant = useQuery({ queryKey: ['restaurant', id], queryFn: () => fetchRestaurant(id), enabled: isLoggedIn })
  const [photo, setPhoto] = useState<File>()
  const [rows, setRows] = useState<Row[]>([{ key: 0, name: '', price: '' }])
  const [errors, setErrors] = useState<{ photo?: string; items?: string; form?: string }>({})
  const [busy, setBusy] = useState(false)
  const preview = useFilePreview(photo)

  if (!isLoggedIn) return <LoginPrompt next={`/restaurants/${id}/menu-submission`} title="차림표 올리기" />

  const update = (key: number, patch: Partial<Row>) => setRows(rows.map((r) => (r.key === key ? { ...r, ...patch } : r)))

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    const found = {
      photo: photo ? undefined : '차림표 사진을 올려 주세요.',
      items: rows.some((r) => r.name.trim() === '') ? '품목 이름을 적어 주세요.' : undefined,
    }
    setErrors(found)
    if (found.photo || found.items) return
    setBusy(true)
    try {
      await submitMenus(id, photo!, rows.map((r) => ({ name: r.name.trim(), price: r.price === '' ? null : Number(r.price) })))
      await queryClient.invalidateQueries({ queryKey: ['me', 'menu-submissions'] })
      navigate('/me/menu-submissions', { replace: true })
    }
    catch (e) {
      setErrors({ form: sendErrorMessage(e, '신청이 올라가지 않았다면 다시 작성해 주세요.', '신청하지 못했어요.') })
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="차림표 올리기" back>
        {restaurant.data && <p className="mt-2 text-center text-[19px] font-black lg:text-left">{restaurant.data.name}</p>}
      </PageHeader>
      {restaurant.isPending ? <Spinner /> : (
        <form onSubmit={submit} noValidate className="narrow space-y-3.5 px-3.5 pb-6">
          <Card className="p-3.5">
            <p className="text-xs font-bold text-muted">차림표 사진</p>
            <p className="mt-0.5 text-xs text-muted">관리자가 사진과 품목을 맞춰 본 뒤 차림표에 올려요.</p>
            <label className="mt-2.5 flex cursor-pointer items-center justify-center gap-3 rounded-md border-[1.5px] border-dashed border-[rgba(190,170,255,.45)] py-4 text-[13px] font-bold text-sky">
              {preview && <img src={preview} alt="" className="h-14 w-14 rounded-sm object-cover" />}
              {photo ? '다른 사진으로 바꾸기' : '사진 올리기'}
              <input type="file" accept="image/jpeg,image/png,image/webp" aria-label="차림표 사진" className="sr-only"
                     onChange={(e) => {
                       const file = e.target.files?.[0]
                       const tooLarge = file !== undefined && !withinSize([file]).ok.length
                       setErrors((prev) => ({ ...prev, photo: tooLarge ? TOO_LARGE_IMAGE : undefined }))
                       if (!tooLarge) setPhoto(file)
                     }} />
            </label>
            {errors.photo && <p className="mt-1 text-xs text-bad">{errors.photo}</p>}
          </Card>

          <Card className="p-3.5">
            <p className="mb-2 text-xs font-bold text-muted">품목 (가격을 모르면 비워 두세요)</p>
            <ul className="space-y-2">
              {rows.map((row, i) => (
                <li key={row.key} className="flex gap-2">
                  <input aria-label={`품목 이름 ${i + 1}`} value={row.name} maxLength={50} placeholder="품목 이름"
                         onChange={(e) => update(row.key, { name: e.target.value })}
                         className="min-w-0 flex-1 rounded-md border border-line bg-white/5 px-3 py-2 text-[15px] text-text outline-none focus:border-[#8f7cf0]" />
                  <input aria-label={`가격 ${i + 1}`} value={row.price} inputMode="numeric" placeholder="가격"
                         onChange={(e) => update(row.key, { price: e.target.value.replace(/\D/g, '').slice(0, 8) })}
                         className="w-24 rounded-md border border-line bg-white/5 px-3 py-2 text-right text-[15px] text-text outline-none focus:border-[#8f7cf0]" />
                  {rows.length > 1 && (
                    <button type="button" aria-label={`품목 ${i + 1} 빼기`} onClick={() => setRows(rows.filter((r) => r.key !== row.key))}
                            className="px-1 text-muted">✕</button>
                  )}
                </li>
              ))}
            </ul>
            {errors.items && <p className="mt-1 text-xs text-bad">{errors.items}</p>}
            {rows.length < MAX_ITEMS && (
              <button type="button" onClick={() => setRows([...rows, { key: Math.max(...rows.map((r) => r.key)) + 1, name: '', price: '' }])}
                      className="mt-2.5 w-full rounded-md border border-dashed border-line py-2 text-sm text-sky">
                품목 추가
              </button>
            )}
          </Card>

          {errors.form && <Alert>{errors.form}</Alert>}
          <Button type="submit" className="w-full" disabled={busy}>신청하기</Button>
        </form>
      )}
    </>
  )
}
