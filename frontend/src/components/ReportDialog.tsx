import { useState } from 'react'
import { getErrorMessage } from '@/api/client'
import { report } from '@/api/report'
import Modal from '@/components/Modal'
import { Alert, Button, TextArea } from '@/components/ui'
import { REPORT_REASONS } from '@/lib/labels'
import type { ModerationTargetType, ReportReason } from '@/types/content'

type Props = { targetType: ModerationTargetType; targetId: number; onClose: () => void }

/** 리뷰·글·댓글·메뉴 신고 창. */
export default function ReportDialog({ targetType, targetId, onClose }: Props) {
  const [reason, setReason] = useState<ReportReason>()
  const [detail, setDetail] = useState('')
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  const [done, setDone] = useState(false)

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
    <Modal title="신고하기" onClose={onClose}>
      {done ? (
        <>
          <p className="text-sm">신고를 받았어요. 확인한 뒤 처리할게요.</p>
          <Button className="mt-4 w-full" onClick={onClose}>닫기</Button>
        </>
      ) : (
        <>
          <fieldset className="space-y-1">
            <legend className="mb-1.5 text-xs font-bold text-muted">사유</legend>
            {(Object.entries(REPORT_REASONS) as [ReportReason, string][]).map(([value, label]) => (
              <label key={value} className="flex items-center gap-2.5 rounded-md px-1 py-1.5 text-sm">
                <input type="radio" name="report-reason" value={value} checked={reason === value} onChange={() => setReason(value)} className="accent-violet" />
                {label}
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
    </Modal>
  )
}
