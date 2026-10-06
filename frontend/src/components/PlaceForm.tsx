import { useState } from 'react'
import { getErrorMessage } from '@/api/client'
import { geocode } from '@/api/pick'
import PostcodeSearch from '@/components/PostcodeSearch'
import type { PostcodeResult } from '@/lib/postcode'
import type { Place } from '@/types/pick'

type PlaceFormProps = {
  denied: boolean
  canCancel: boolean
  onFound: (place: Place) => void
  /** 주면 현재 위치 쓰기 단추를 둔다(범위 창은 이 단추를 창 위쪽에 따로 둔다) */
  onHere?: () => void
  onCancel: () => void
  className?: string
}

/** 우편번호 창에서 고른 주소로 기준 위치(계시·가게 검색)를 정한다. */
export default function PlaceForm({ denied, canCancel, onFound, onHere, onCancel, className = '' }: PlaceFormProps) {
  const [error, setError] = useState<string>()
  const [windowFailed, setWindowFailed] = useState(false)
  const [busy, setBusy] = useState(false)

  const picked = async ({ roadAddress, buildingName }: PostcodeResult) => {
    setBusy(true)
    setError(undefined)
    try {
      const found = await geocode(roadAddress)
      onFound({ ...found, label: buildingName || roadAddress })
    }
    catch (e) {
      setError(getErrorMessage(e, '그곳을 찾지 못했어요.'))
      setBusy(false)
    }
  }

  return (
    <div className={`relative rounded-md border border-line bg-glass p-3.5 font-sans text-text ${className}`}>
      {denied && <p className="mb-2 text-sm text-muted">위치를 받을 수 없어요. 어디서 드실지 알려 주세요.</p>}
      <p className="mb-1.5 text-xs font-bold text-muted">주소 찾기</p>
      {!windowFailed && (
        <PostcodeSearch
          onPick={picked}
          onError={(message) => {
            setWindowFailed(true)
            setError(message)
          }}
        />
      )}
      {busy && <p className="mt-1 text-xs text-muted">위치를 찾는 중…</p>}
      {error && <p role="alert" className="mt-1 text-xs text-bad">{error}</p>}
      <div className="mt-2.5 flex justify-between text-sm">
        {onHere && 'geolocation' in navigator ? <button type="button" onClick={onHere} className="text-sky">현재 위치 쓰기</button> : <span />}
        {canCancel && <button type="button" onClick={onCancel} aria-label="주소 찾기 닫기" className="text-muted">닫기</button>}
      </div>
    </div>
  )
}
