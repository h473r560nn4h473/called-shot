import type { ReactNode } from 'react'
import { allAgreed, type Consent } from '@/lib/consent'
import { LocationTermsBody } from '@/pages/legal/LocationTermsPage'
import { PrivacyBody } from '@/pages/legal/PrivacyPage'
import { TermsBody } from '@/pages/legal/TermsPage'

const BOX = 'h-4 w-4 shrink-0 accent-violet'

/** 약관 본문을 스크롤 상자에 담고 바로 밑에 동의 칸을 둔다 */
export function TermsBox({ title, label, checked, onChange, children }: {
  title: string
  label: string
  checked: boolean
  onChange: (checked: boolean) => void
  children: ReactNode
}) {
  return (
    <section>
      <h3 className="text-sm font-bold">{title}</h3>
      <div tabIndex={0} role="region" aria-label={`${title} 본문`}
           className="mt-1.5 max-h-36 space-y-3 overflow-y-auto rounded-md border border-line bg-night/40 p-3 text-xs leading-relaxed text-text/85">
        {children}
      </div>
      <label className="mt-2 flex items-center gap-2.5 text-sm">
        <input type="checkbox" className={BOX} checked={checked} onChange={(e) => onChange(e.target.checked)} />
        {label}
      </label>
    </section>
  )
}

/** 가입과 동의 화면에서 받는 동의. 약관마다 본문을 읽고 그 밑에서 바로 체크한다 */
export default function TermsConsent({ value, onChange }: { value: Consent; onChange: (value: Consent) => void }) {
  const set = (key: keyof Consent) => (checked: boolean) => onChange({ ...value, [key]: checked })
  return (
    <div className="space-y-5">
      <label className="flex items-center gap-2.5 rounded-md border border-line p-3 text-sm font-bold">
        <input type="checkbox" className={BOX} checked={allAgreed(value)}
               onChange={(e) => onChange({ age: e.target.checked, terms: e.target.checked, privacy: e.target.checked, location: e.target.checked })} />
        모두 동의
      </label>
      <label className="flex items-center gap-2.5 text-sm">
        <input type="checkbox" className={BOX} checked={value.age} onChange={(e) => set('age')(e.target.checked)} />
        만 14세 이상입니다 (필수)
      </label>
      <TermsBox title="이용약관 (필수)" label="이용약관에 동의합니다" checked={value.terms} onChange={set('terms')}>
        <TermsBody />
      </TermsBox>
      <TermsBox title="개인정보 수집·이용 (필수)" label="개인정보 수집·이용에 동의합니다" checked={value.privacy} onChange={set('privacy')}>
        <PrivacyBody />
      </TermsBox>
      <TermsBox title="위치기반서비스 이용약관 (필수)" label="위치기반서비스 이용약관에 동의합니다" checked={value.location} onChange={set('location')}>
        <LocationTermsBody />
      </TermsBox>
    </div>
  )
}
