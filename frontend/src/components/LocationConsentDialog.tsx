import { useState } from 'react'
import Modal from '@/components/Modal'
import { TermsBox } from '@/components/TermsConsent'
import { Button } from '@/components/ui'
import { LocationTermsBody } from '@/pages/legal/LocationTermsPage'

/** 비회원이 현재 위치를 처음 쓰기 전에 받는 동의. 약관은 창 안에서 읽는다. 동의하지 않으면 주소로 기준 위치를 정한다 */
export default function LocationConsentDialog({ onAgree, onDecline }: { onAgree: () => void; onDecline: () => void }) {
  const [agreed, setAgreed] = useState(false)
  return (
    <Modal title="현재 위치 쓰기" onClose={onDecline}>
      <div className="space-y-3.5 text-sm">
        <p className="text-muted">현재 위치로 근처 가게를 찾으려면 동의가 필요해요. 위치는 찾는 데만 쓰고 저장하지 않아요.</p>
        <TermsBox title="위치기반서비스 이용약관" label="위치기반서비스 이용약관에 동의합니다" checked={agreed} onChange={setAgreed}>
          <LocationTermsBody />
        </TermsBox>
        <Button type="button" className="w-full" disabled={!agreed} onClick={onAgree}>동의하고 현재 위치 쓰기</Button>
        <button type="button" onClick={onDecline} className="w-full text-center text-sm text-muted underline underline-offset-2">주소로 찾기</button>
      </div>
    </Modal>
  )
}
