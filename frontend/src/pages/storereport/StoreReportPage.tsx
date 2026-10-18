import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useNavigate, useParams } from 'react-router'
import { sendErrorMessage } from '@/api/client'
import { fetchRestaurant } from '@/api/restaurant'
import { submitStoreReport, type StoreReportInput } from '@/api/storeReport'
import { useAuth } from '@/auth/useAuth'
import PageHeader from '@/components/PageHeader'
import PostcodeSearch from '@/components/PostcodeSearch'
import { Alert, Button, Card, Spinner } from '@/components/ui'
import { FOOD_GROUPS } from '@/lib/foodGroups'
import { TOO_LARGE_IMAGE, withinSize } from '@/lib/upload'
import { LoginPrompt } from '@/pages/me/MePage'
import type { StoreReportType } from '@/types/content'
import type { FoodGroup } from '@/types/pick'

const MAX_EVIDENCE = 3
const inputClass = 'w-full rounded-md border border-line bg-white/5 px-3 py-2 text-[15px] text-text outline-none focus:border-[#8f7cf0]'

/**
 * 가게 제보. 가게 없이 열면 새 가게 제보이고 가게 화면에서 열면 폐업·정보 수정 중 하나를 고른다.
 * 관리자가 확인한 뒤 가게 정보에 반영한다.
 */
export default function StoreReportPage() {
  const params = useParams()
  const restaurantId = params.id === undefined ? undefined : Number(params.id)
  const { isLoggedIn } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const restaurant = useQuery({
    queryKey: ['restaurant', restaurantId],
    queryFn: () => fetchRestaurant(restaurantId!),
    enabled: isLoggedIn && restaurantId !== undefined,
  })
  const [type, setType] = useState<StoreReportType>(restaurantId === undefined ? 'NEW' : 'CLOSURE')
  const [name, setName] = useState('')
  const [foodGroup, setFoodGroup] = useState<FoodGroup | ''>('')
  const [address, setAddress] = useState('')
  const [pickingAddress, setPickingAddress] = useState(false)
  const [addressError, setAddressError] = useState<string>()
  const [description, setDescription] = useState('')
  const [photos, setPhotos] = useState<File[]>([])
  const [photoNote, setPhotoNote] = useState<string>()
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  const path = restaurantId === undefined ? '/store-reports/new' : `/restaurants/${restaurantId}/report`
  if (!isLoggedIn) return <LoginPrompt next={path} title="가게 제보" />

  const addPhotos = (files: FileList | null) => {
    const { ok, tooLarge } = withinSize(Array.from(files ?? []))
    const room = MAX_EVIDENCE - photos.length
    setPhotoNote(tooLarge ? TOO_LARGE_IMAGE : ok.length > room ? `증거 사진은 ${MAX_EVIDENCE}장까지 올릴 수 있어요.` : undefined)
    setPhotos([...photos, ...ok.slice(0, room)])
  }

  /** 종류마다 필요한 칸을 확인하고 빈 칸은 빼고 보낸다. */
  const toInput = (): StoreReportInput | string => {
    const trimmed = { name: name.trim(), address: address.trim(), description: description.trim() }
    const optional = {
      ...(trimmed.description && { description: trimmed.description }),
    }
    if (type === 'NEW') {
      if (!trimmed.name || !foodGroup || !trimmed.address) return '이름·종류·주소를 모두 입력해 주세요.'
      return { type, name: trimmed.name, foodGroup, address: trimmed.address, ...optional }
    }
    if (type === 'CLOSURE') {
      if (photos.length === 0) return '증거 사진을 1장 이상 올려 주세요.'
      return { type, restaurantId, ...optional }
    }
    if (!trimmed.name && !foodGroup && !trimmed.address) return '바꿀 이름·종류·주소 중 하나 이상을 입력해 주세요.'
    return {
      type,
      restaurantId,
      ...(trimmed.name && { name: trimmed.name }),
      ...(foodGroup && { foodGroup }),
      ...(trimmed.address && { address: trimmed.address }),
      ...optional,
    }
  }

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    const input = toInput()
    if (typeof input === 'string') {
      setError(input)
      return
    }
    setError(undefined)
    setBusy(true)
    try {
      await submitStoreReport(input, type === 'CLOSURE' ? photos : [])
      await queryClient.invalidateQueries({ queryKey: ['me', 'store-reports'] })
      navigate('/me/store-reports', { replace: true })
    }
    catch (e) {
      setError(sendErrorMessage(e, '제보가 올라가지 않았다면 다시 작성해 주세요.', '제보하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  const switchTo = (next: StoreReportType) => {
    setType(next)
    setError(undefined)
  }

  return (
    <>
      <PageHeader title={restaurantId === undefined ? '새 가게 제보' : '가게 제보'} back>
        {restaurant.data && <p className="mt-2 text-center text-[19px] font-black lg:text-left">{restaurant.data.name}</p>}
      </PageHeader>
      {restaurantId !== undefined && restaurant.isPending ? <Spinner /> : (
        <form onSubmit={submit} noValidate className="narrow space-y-3.5 px-3.5 pb-6">
          {restaurantId !== undefined && (
            <div role="tablist" aria-label="제보 종류" className="flex gap-2">
              {(['CLOSURE', 'UPDATE'] as const).map((value) => (
                <button key={value} type="button" role="tab" aria-selected={type === value} onClick={() => switchTo(value)}
                        className={`flex-1 rounded-md border py-2 text-sm font-bold ${type === value ? 'border-[#8f7cf0] bg-violet/35 text-white' : 'border-line text-sky'}`}>
                  {value === 'CLOSURE' ? '폐업' : '정보 수정'}
                </button>
              ))}
            </div>
          )}

          {type === 'CLOSURE' ? (
            <Card className="p-3.5">
              <p className="text-xs font-bold text-muted">증거 사진 (1~3장)</p>
              <p className="mt-0.5 text-xs text-muted">
                닫힌 가게 앞, 폐업 안내문, 바뀐 간판처럼 문을 닫은 걸 알 수 있는 사진을 올려 주세요. 관리자만 보고, 처리 30일 뒤 지워요.
              </p>
              {photos.length > 0 && (
                <ul className="mt-2.5 space-y-1.5">
                  {photos.map((file, i) => (
                    <li key={`${file.name}-${i}`} className="flex items-center justify-between rounded-sm bg-white/5 px-2.5 py-1.5 text-[13px]">
                      <span className="truncate">{file.name}</span>
                      <button type="button" aria-label={`사진 ${i + 1} 빼기`} onClick={() => setPhotos(photos.filter((_, j) => j !== i))}
                              className="px-1 text-muted">✕</button>
                    </li>
                  ))}
                </ul>
              )}
              {photos.length < MAX_EVIDENCE && (
                <label className="mt-2.5 flex cursor-pointer items-center justify-center rounded-md border-[1.5px] border-dashed border-[rgba(190,170,255,.45)] py-4 text-[13px] font-bold text-sky">
                  사진 올리기
                  <input type="file" multiple accept="image/jpeg,image/png,image/webp" aria-label="증거 사진" className="sr-only"
                         onChange={(e) => {
                           addPhotos(e.target.files)
                           e.target.value = ''
                         }} />
                </label>
              )}
              {photoNote && <p className="mt-1 text-xs text-muted">{photoNote}</p>}
            </Card>
          ) : (
            <Card className="space-y-3 p-3.5">
              {type === 'UPDATE' && <p className="text-xs text-muted">바뀐 칸만 적어 주세요. 비워 둔 칸은 그대로 둬요.</p>}
              <label className="block text-xs font-bold text-muted">
                가게 이름
                <input aria-label="가게 이름" value={name} maxLength={100} onChange={(e) => setName(e.target.value)}
                       placeholder={restaurant.data?.name} className={`mt-1 font-normal text-text ${inputClass}`} />
              </label>
              <label className="block text-xs font-bold text-muted">
                종류
                <select aria-label="종류" value={foodGroup} onChange={(e) => setFoodGroup(e.target.value as FoodGroup | '')}
                        className={`mt-1 font-normal text-text ${inputClass}`}>
                  <option value="">{type === 'UPDATE' ? '그대로' : '고르기'}</option>
                  {FOOD_GROUPS.map((group) => <option key={group.value} value={group.value}>{group.label}</option>)}
                </select>
              </label>
              <div>
                <p className="text-xs font-bold text-muted">주소</p>
                <div className="mt-1 flex items-center gap-2">
                  <p className={`min-w-0 flex-1 text-[15px] ${address ? 'text-text' : 'text-muted'}`}>
                    {address || (type === 'UPDATE' ? (restaurant.data?.roadAddress ?? restaurant.data?.address ?? '그대로') : '주소를 골라 주세요.')}
                  </p>
                  <button type="button" onClick={() => {
                    setAddressError(undefined)
                    setPickingAddress(!pickingAddress)
                  }} className="shrink-0 rounded-md border border-line px-3 py-1.5 text-sm font-bold text-sky">
                    {pickingAddress ? '닫기' : address ? '주소 다시 찾기' : '주소 찾기'}
                  </button>
                </div>
                {pickingAddress && (
                  <PostcodeSearch
                    className="mt-2"
                    onPick={({ roadAddress }) => {
                      setAddress(roadAddress)
                      setPickingAddress(false)
                    }}
                    onError={(message) => {
                      setAddressError(message)
                      setPickingAddress(false)
                    }}
                  />
                )}
                {addressError && <p role="alert" className="mt-1 text-xs text-bad">{addressError}</p>}
              </div>
            </Card>
          )}

          <Card className="p-3.5">
            <label className="block text-xs font-bold text-muted">
              설명 (선택)
              <textarea aria-label="설명 (선택)" value={description} maxLength={500} rows={3} onChange={(e) => setDescription(e.target.value)}
                        className={`mt-1 resize-none font-normal text-text ${inputClass}`} />
            </label>
          </Card>

          {error && <Alert>{error}</Alert>}
          <Button type="submit" className="w-full" disabled={busy}>제보하기</Button>
        </form>
      )}
    </>
  )
}
