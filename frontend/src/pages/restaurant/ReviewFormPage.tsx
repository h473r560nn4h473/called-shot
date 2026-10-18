import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { getErrorMessage, sendErrorMessage } from '@/api/client'
import { myReview } from '@/api/me'
import { fetchRestaurant } from '@/api/restaurant'
import { editReview, writeReview, type ReviewInput } from '@/api/review'
import { useAuth } from '@/auth/useAuth'
import PageHeader from '@/components/PageHeader'
import { Alert, Button, Card, Spinner, TextArea } from '@/components/ui'
import { todayIso } from '@/lib/format'
import { TOO_LARGE_IMAGE, withinSize } from '@/lib/upload'
import { useLeaveGuard } from '@/lib/useLeaveGuard'
import { useFilePreview } from '@/lib/useFilePreview'
import { LoginPrompt } from '@/pages/me/MePage'
import type { RestaurantDetail, Review } from '@/types/content'

const MAX_PHOTOS = 5
const MAX_MENUS = 10

/**
 * 리뷰 쓰기(/restaurants/:id/reviews/new)와 고치기(/reviews/:reviewId/edit).
 * 고칠 리뷰는 목록에서 넘겨받고 주소로 바로 들어왔으면 내 리뷰 하나를 다시 읽는다.
 */
export default function ReviewFormPage() {
  const params = useParams()
  const location = useLocation()
  const { isLoggedIn } = useAuth()
  const reviewId = params.reviewId ? Number(params.reviewId) : undefined
  const passed = (location.state as { review?: Review } | null)?.review

  const found = useQuery({
    queryKey: ['me', 'reviews', 'detail', reviewId],
    queryFn: () => myReview(reviewId!),
    enabled: isLoggedIn && reviewId !== undefined && passed?.id !== reviewId,
  })
  const review = passed?.id === reviewId ? passed : found.data
  const restaurantId = reviewId === undefined ? Number(params.id) : review?.restaurantId
  const restaurant = useQuery({
    queryKey: ['restaurant', restaurantId],
    queryFn: () => fetchRestaurant(restaurantId!),
    enabled: isLoggedIn && restaurantId !== undefined,
  })

  const title = reviewId === undefined ? '후기 쓰기' : '후기 고치기'
  if (!isLoggedIn) return <LoginPrompt next={location.pathname} title={title} />
  if (reviewId !== undefined && found.isError && !review) {
    return <><PageHeader title={title} back /><div className="narrow px-4"><Alert>{getErrorMessage(found.error, '고칠 후기를 불러오지 못했어요.')}</Alert></div></>
  }
  if (!restaurant.data || (reviewId !== undefined && !review)) {
    return <><PageHeader title={title} back />{restaurant.isError ? <div className="narrow px-4"><Alert>{getErrorMessage(restaurant.error)}</Alert></div> : <Spinner />}</>
  }
  return <ReviewForm key={review?.id ?? 'new'} title={title} restaurant={restaurant.data} review={review} />
}

type Errors = Partial<Record<'rating' | 'content' | 'visitDate' | 'receipt' | 'photos' | 'form', string>>

function ReviewForm({ title, restaurant, review }: { title: string; restaurant: RestaurantDetail; review?: Review }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [rating, setRating] = useState(review?.rating ?? 0)
  const [menuIds, setMenuIds] = useState<number[]>(review?.menus.map((m) => m.id) ?? [])
  const [visitDate, setVisitDate] = useState(review?.visitDate ?? todayIso())
  const [content, setContent] = useState(review?.content ?? '')
  const [kept, setKept] = useState(review?.photos ?? [])
  const [photos, setPhotos] = useState<File[]>([])
  const [receipt, setReceipt] = useState<File>()
  const [errors, setErrors] = useState<Errors>({})
  const [busy, setBusy] = useState(false)
  const approved = review?.status === 'APPROVED'
  const dirty = rating !== (review?.rating ?? 0) || content !== (review?.content ?? '')
    || visitDate !== (review?.visitDate ?? todayIso()) || menuIds.join() !== (review?.menus.map((m) => m.id) ?? []).join()
    || kept.length !== (review?.photos.length ?? 0) || photos.length > 0 || receipt !== undefined
  const allowLeave = useLeaveGuard(dirty)
  // 새 리뷰이거나 처리 30일 뒤 정리돼 영수증이 없으면 새로 올려야 한다
  const receiptRequired = !review || !review.hasReceipt

  const toggleMenu = (id: number) =>
    setMenuIds((ids) => (ids.includes(id) ? ids.filter((x) => x !== id) : ids.length < MAX_MENUS ? [...ids, id] : ids))

  const addPhotos = (files: FileList | null) => {
    if (!files) return
    const { ok, tooLarge } = withinSize(Array.from(files))
    const room = MAX_PHOTOS - kept.length - photos.length
    // 넘치는 사진을 말없이 빼지 않고 알려 준다
    const photosError = tooLarge ? TOO_LARGE_IMAGE : ok.length > room ? `사진은 ${MAX_PHOTOS}장까지 올릴 수 있어요.` : undefined
    setErrors((prev) => ({ ...prev, photos: photosError }))
    setPhotos((prev) => [...prev, ...ok].slice(0, MAX_PHOTOS - kept.length))
  }

  const chooseReceipt = (file?: File) => {
    const tooLarge = file !== undefined && !withinSize([file]).ok.length
    setErrors((prev) => ({ ...prev, receipt: tooLarge ? TOO_LARGE_IMAGE : undefined }))
    if (!tooLarge) setReceipt(file)
  }

  const validate = (): Errors => ({
    rating: rating === 0 ? '별점을 골라 주세요.' : undefined,
    content: content.trim() === '' ? '내용을 적어 주세요.' : undefined,
    visitDate: !visitDate ? '방문일을 골라 주세요.' : visitDate > todayIso() ? '방문일은 오늘보다 늦을 수 없어요.' : undefined,
    receipt: !approved && receiptRequired && !receipt ? '영수증 사진을 올려 주세요.' : undefined,
  })

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    const found = validate()
    setErrors(found)
    if (Object.values(found).some(Boolean)) return
    // 메뉴판 순서대로 보낸다
    const orderedMenus = restaurant.menus.map((m) => m.id).filter((id) => menuIds.includes(id))
    const input: ReviewInput = { rating, content: content.trim(), visitDate, menuIds: orderedMenus }
    setBusy(true)
    try {
      if (review) await editReview(review.id, { ...input, keepPhotoIds: kept.map((p) => p.id) }, receipt, photos)
      else await writeReview(restaurant.id, input, receipt!, photos)
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['me'] }),
        queryClient.invalidateQueries({ queryKey: ['reviews', restaurant.id] }),
        // 공개된 리뷰의 별점을 고치면 가게 평균도 바뀐다
        queryClient.invalidateQueries({ queryKey: ['restaurant', restaurant.id] }),
      ])
      const notice = !review ? '후기를 올렸어요. 영수증을 확인한 뒤 공개돼요(보통 하루 안에).'
        : approved ? '후기를 고쳤어요.' : '고친 후기를 다시 올렸어요. 확인한 뒤 공개돼요.'
      allowLeave()
      navigate(`/restaurants/${restaurant.id}`, { replace: true, state: { notice } })
    }
    catch (e) {
      setErrors({ form: sendErrorMessage(e, '후기가 올라가지 않았다면 다시 작성해 주세요.', '후기를 올리지 못했어요.') })
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title={title} back>
        <p className="mt-2 text-center text-[19px] font-black lg:text-left"><span aria-hidden="true" className="text-gold">✦ </span>{restaurant.name}</p>
      </PageHeader>
      <form onSubmit={submit} noValidate className="narrow space-y-3.5 px-3.5 pb-6">
        {review?.status === 'REJECTED' && review.rejectReason && <Alert>반려 사유: {review.rejectReason}</Alert>}

        <Card className="p-3.5">
          <p className="mb-1.5 text-xs font-bold text-muted">별점</p>
          <div className="flex gap-1">
            {[1, 2, 3, 4, 5].map((n) => (
              <button key={n} type="button" aria-label={`별점 ${n}점`} aria-pressed={n <= rating} onClick={() => setRating(n)}
                      className={`text-[30px] leading-none ${n <= rating ? 'text-gold [text-shadow:0_0_10px_rgba(255,215,122,.5)]' : 'text-gold/20'}`}>
                ★
              </button>
            ))}
          </div>
          {errors.rating && <p className="mt-1 text-xs text-bad">{errors.rating}</p>}
        </Card>

        {restaurant.menus.length > 0 && (
          <Card className="p-3.5">
            <p className="mb-1.5 text-xs font-bold text-muted">먹은 품목 (최대 {MAX_MENUS}개)</p>
            <div className="flex flex-wrap gap-1.5">
              {restaurant.menus.map((m) => (
                <button key={m.id} type="button" aria-pressed={menuIds.includes(m.id)} onClick={() => toggleMenu(m.id)}
                        className={`rounded-md border px-2.5 py-1.5 text-[13px] ${menuIds.includes(m.id) ? 'border-[#8f7cf0] bg-violet/35 text-white' : 'border-line text-text'}`}>
                  {m.name}
                </button>
              ))}
            </div>
          </Card>
        )}

        <Card className="p-3.5">
          <label htmlFor="visit-date" className="mb-1.5 block text-xs font-bold text-muted">방문일</label>
          <input id="visit-date" type="date" value={visitDate} max={todayIso()} onChange={(e) => setVisitDate(e.target.value)}
                 className="rounded-md border border-line bg-white/5 px-3 py-2 text-[15px] text-text outline-none focus:border-[#8f7cf0]" />
          {errors.visitDate && <p className="mt-1 text-xs text-bad">{errors.visitDate}</p>}
        </Card>

        <Card className="p-3.5">
          <TextArea label="내용" maxLength={2000} value={content} onChange={(e) => setContent(e.target.value)} error={errors.content} />
        </Card>

        <Card className="p-3.5">
          <p className="mb-1.5 text-xs font-bold text-muted">사진 (최대 {MAX_PHOTOS}장)</p>
          <div className="flex flex-wrap gap-2">
            {kept.map((p) => (
              <Thumb key={p.id} src={p.thumbUrl ?? p.url} onRemove={() => setKept(kept.filter((k) => k.id !== p.id))} />
            ))}
            {photos.map((file, i) => (
              <FileThumb key={`${file.name}-${i}`} file={file} onRemove={() => setPhotos(photos.filter((_, j) => j !== i))} />
            ))}
            {kept.length + photos.length < MAX_PHOTOS && (
              <label className="grid h-16 w-16 cursor-pointer place-items-center rounded-md border-[1.5px] border-dashed border-[rgba(190,170,255,.45)] text-2xl text-sky">
                <span aria-hidden="true">＋</span>
                <span className="sr-only">사진 더하기</span>
                <input type="file" accept="image/jpeg,image/png,image/webp" multiple className="sr-only"
                       onChange={(e) => {
                         addPhotos(e.target.files)
                         e.target.value = ''
                       }} />
              </label>
            )}
          </div>
          {errors.photos && <p className="mt-1 text-xs text-bad">{errors.photos}</p>}
        </Card>

        {!approved && <ReceiptSlot file={receipt} onChange={chooseReceipt} required={receiptRequired} purged={review !== undefined && !review.hasReceipt} error={errors.receipt} />}

        {errors.form && <Alert>{errors.form}</Alert>}
        <Button type="submit" variant="main" className="w-full font-sans !text-[17px]" disabled={busy}>
          {review ? '고쳐서 올리기' : '후기 올리기'}
        </Button>
        <p className="text-center text-xs text-muted">
          {approved ? '공개된 후기는 고치면 바로 반영돼요.' : '영수증을 확인한 뒤 공개돼요(보통 하루 안에).'}
        </p>
      </form>
    </>
  )
}

/** 금색 점선으로 눈에 띄게 한 영수증 칸 */
function ReceiptSlot({ file, onChange, required, purged, error }: {
  file?: File; onChange: (file?: File) => void; required: boolean; purged: boolean; error?: string
}) {
  const preview = useFilePreview(file)
  return (
    <div>
      <div className="flex items-center gap-1.5 pb-1.5 text-xs font-bold text-muted">
        <span>영수증</span>
        {required && <span className="rounded-[4px] border border-[rgba(255,215,122,.4)] bg-[rgba(255,215,122,.16)] px-1.5 py-px text-[10.5px] text-gold">필수</span>}
      </div>
      <div className="rounded-md border-[1.5px] border-dashed border-gold/55 bg-gold/[.06] p-3">
        <p className="text-xs leading-relaxed text-muted">
          이 가게에서 먹었다는 확인용이에요. 관리자만 보고, 처리하고 30일 뒤에 지워져요.
          {purged ? ' 전에 올린 영수증이 지워져서 다시 올려야 해요.' : !required && ' 바꿀 때만 다시 올려 주세요.'}
        </p>
        <label className="mt-2.5 flex cursor-pointer items-center justify-center gap-3 rounded-md border border-gold/55 border-dashed py-3 text-[13px] font-bold text-gold">
          {preview && <img src={preview} alt="" className="h-12 w-12 rounded-sm object-cover" />}
          {file ? '다른 사진으로 바꾸기' : '영수증 사진 올리기'}
          <input type="file" accept="image/jpeg,image/png,image/webp" aria-label="영수증 사진" className="sr-only"
                 onChange={(e) => onChange(e.target.files?.[0])} />
        </label>
      </div>
      {error && <p className="mt-1 text-xs text-bad">{error}</p>}
    </div>
  )
}

function Thumb({ src, onRemove }: { src?: string; onRemove: () => void }) {
  return (
    <div className="relative h-16 w-16 overflow-hidden rounded-md bg-line">
      {src && <img src={src} alt="" className="h-full w-full object-cover" />}
      <button type="button" aria-label="사진 빼기" onClick={onRemove}
              className="absolute top-0.5 right-0.5 grid h-5 w-5 place-items-center rounded-full bg-black/60 text-xs text-white">✕</button>
    </div>
  )
}

function FileThumb({ file, onRemove }: { file: File; onRemove: () => void }) {
  return <Thumb src={useFilePreview(file)} onRemove={onRemove} />
}
