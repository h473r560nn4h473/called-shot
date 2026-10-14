import type { ReactNode } from 'react'
import PageHeader from '@/components/PageHeader'
import { Card } from '@/components/ui'

/** 약관·방침 문서 한 장. 글은 카드 안에 조항 단위로 둔다 */
export function LegalPage({ title, effective, children }: { title: string; effective?: string; children: ReactNode }) {
  return (
    <>
      <PageHeader title={title} back />
      <div className="narrow px-3.5 pb-4">
        <Card className="space-y-5 p-5 text-[13.5px] leading-relaxed text-text/90">
          {children}
          {effective && <p className="border-t border-line pt-4 text-muted">시행일: {effective}</p>}
        </Card>
      </div>
    </>
  )
}

export function Clause({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-1.5">
      <h2 className="font-bold text-text">{title}</h2>
      {children}
    </section>
  )
}

export function Items({ children, ordered = true }: { children: ReactNode; ordered?: boolean }) {
  const Tag = ordered ? 'ol' : 'ul'
  return <Tag className={`space-y-1 pl-5 ${ordered ? 'list-decimal' : 'list-disc'}`}>{children}</Tag>
}

/** 좁은 화면에서도 읽히도록 표 대신 줄마다 카드처럼 쌓는다 */
export function Rows({ rows }: { rows: { name: string; items: ReactNode; keep: ReactNode }[] }) {
  return (
    <ul className="space-y-2">
      {rows.map((row) => (
        <li key={row.name} className="rounded-md border border-line p-3">
          <p className="font-bold text-text">{row.name}</p>
          <p className="mt-0.5">{row.items}</p>
          <p className="mt-1 text-xs text-muted">보유: {row.keep}</p>
        </li>
      ))}
    </ul>
  )
}
