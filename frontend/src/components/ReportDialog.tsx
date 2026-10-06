import { useEffect, useRef, useState } from 'react'
import { getErrorMessage } from '@/api/client'
import { report } from '@/api/report'
import { Alert, Button, TextArea } from '@/components/ui'
import type { ModerationTargetType, ReportReason } from '@/types/content'

const REASONS: { value: ReportReason; label: string }[] = [
  { value: 'SPAM', label: '스팸·광고' },
  { value: 'ABUSE', label: '욕설·비하' },
  { value: 'OBSCENE', label: '음란물' },
  { value: 'FALSE_INFO', label: '거짓 정보' },
  { value: 'OTHER', label: '기타' },
]

type Props = { targetType: ModerationTargetType; targetId: number; onClose: () => void }

/** 리뷰·글·댓글·메뉴 신고 창. */
export default function ReportDialog({ targetType, targetId, onClose }: Props) {
  const [reason, setReason] = useState<ReportReason>()
  const [detail, setDetail] = useState('')
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  const [done, setDone] = useState(false)
  const box = useRef<HTMLDivElement>(null)

  useEffect(() => {
    box.current?.focus()
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  const submit = async () => {
    if (!reason) {
      setError('신고 사유를 골라 주세요.')
      return
    }
    setBusy(true)
    setError(undefined)
    try {
      await report({ targetType, targetId, reason, detail: detail.trim() || undefined })
      setDone(true)
    }
    catch (e) {
      setError(getErrorMessage(e, '신고를 보내지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <div className="fixed inset-0 z-40 flex items-end justify-center bg-[rgba(6,5,14,.7)] backdrop-blur-[2px] lg:items-center" onClick={onClose}>
      <div
        ref={box}
        role="dialog"
        aria-modal="true"
        aria-label="신고하기"
        tabIndex={-1}
        onClick={(e) => e.stopPropagation()}
        className="max-h-[90dvh] w-full max-w-[480px] overflow-y-auto rounded-t-md border border-line bg-[#14102f] p-5 text-text outline-none lg:rounded-md"
      >
        <h2 className="font-sans text-lg text-text">신고하기</h2>
        {done ? (
          <>
            <p className="mt-3 text-sm">신고를 받았어요. 확인한 뒤 처리할게요.</p>
            <Button className="mt-4 w-full" onClick={onClose}>닫기</Button>
          </>
        ) : (
          <>
            <fieldset className="mt-3 space-y-1">
              <legend className="mb-1.5 text-xs font-bold text-muted">사유</legend>
              {REASONS.map((r) => (
                <label key={r.value} className="flex items-center gap-2.5 rounded-md px-1 py-1.5 text-sm">
                  <input type="radio" name="report-reason" value={r.value} checked={reason === r.value} onChange={() => setReason(r.value)} className="accent-violet" />
                  {r.label}
                </label>
              ))}
            </fieldset>
            <TextArea label="자세한 내용(선택)" className="mt-3" maxLength={500} value={detail} onChange={(e) => setDetail(e.target.value)} />
            {error && <div className="mt-3"><Alert>{error}</Alert></div>}
            <div className="mt-4 flex gap-2">
              <Button variant="sub" className="flex-1" onClick={onClose}>취소</Button>
              <Button className="flex-1" disabled={busy} onClick={() => void submit()}>신고 보내기</Button>
            </div>
          </>
        )}
      </div>
    </div>
  )
}
