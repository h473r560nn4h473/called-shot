import { useState, type FormEvent, type ReactNode } from 'react'
import Modal from '@/components/Modal'
import { Alert, Button, Chip, TextArea } from '@/components/ui'

/** 목록 위에서 상태·종류를 고르는 단추 묶음 */
export function Tabs<T extends string>({ options, value, onChange }: { options: { value: T; label: string }[]; value: T; onChange: (v: T) => void }) {
  return (
    <div className="flex flex-wrap gap-1.5" role="group">
      {options.map((o) => (
        <Chip key={o.value} selected={value === o.value} onClick={() => onChange(o.value)} className="px-3 text-sm">{o.label}</Chip>
      ))}
    </div>
  )
}

/** 사유를 받아 처리하는 창(반려·숨김 등) */
export function ReasonDialog({ title, label, submitLabel, busy, error, onClose, onSubmit }: {
  title: string; label: string; submitLabel: string; busy: boolean; error?: string; onClose: () => void; onSubmit: (reason: string) => void
}) {
  const [reason, setReason] = useState('')
  const [empty, setEmpty] = useState(false)
  return (
    <Modal title={title} onClose={onClose}>
      <TextArea label={label} maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} error={empty ? `${label}를 적어 주세요.` : undefined} />
      {error && <div className="mt-2"><Alert>{error}</Alert></div>}
      <div className="mt-4 flex gap-2">
        <Button variant="sub" className="flex-1" onClick={onClose}>취소</Button>
        <Button className="flex-1" disabled={busy} onClick={() => {
          setEmpty(reason.trim() === '')
          if (reason.trim()) onSubmit(reason.trim())
        }}>{submitLabel}</Button>
      </div>
    </Modal>
  )
}

/** 검색칸 한 줄(앞에 고르기 칸을 더 둘 수 있다) */
export function SearchRow({ placeholder, onSearch, children }: { placeholder: string; onSearch: (q: string) => void; children?: ReactNode }) {
  const [value, setValue] = useState('')
  const submit = (event: FormEvent) => {
    event.preventDefault()
    onSearch(value.trim())
  }
  return (
    <form role="search" onSubmit={submit} className="flex gap-2">
      {children}
      <label htmlFor="admin-search" className="sr-only">검색어</label>
      <input id="admin-search" value={value} maxLength={50} placeholder={placeholder} onChange={(e) => setValue(e.target.value)}
             className="min-w-0 flex-1 rounded-md border border-line bg-white/5 px-3 py-2 text-sm text-text outline-none placeholder:text-muted focus:border-[#8f7cf0]" />
      <Button type="submit" className="!px-3.5 !py-2 !text-sm">검색</Button>
    </form>
  )
}
