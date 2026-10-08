import { useId, type ButtonHTMLAttributes, type InputHTMLAttributes, type ReactNode, type TextareaHTMLAttributes } from 'react'
import { chipClass } from '@/lib/chip'
import type { ApprovalStatus } from '@/types/content'

type FieldProps = InputHTMLAttributes<HTMLInputElement> & { label: string; error?: string; hint?: string }

/** 라벨·입력·오류 안내를 한 묶음으로. */
export function Field({ label, error, hint, className, ...input }: FieldProps) {
  const id = useId()
  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1.5 block text-xs font-bold text-muted">{label}</label>
      <input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={error || hint ? `${id}-note` : undefined}
        className={`w-full rounded-md border bg-white/5 px-3 py-2.5 text-[15px] text-text outline-none focus:border-[#8f7cf0] focus:shadow-[0_0_0_3px_rgba(122,98,230,.25)] ${error ? 'border-bad' : 'border-line'}`}
        {...input}
      />
      {/* 오류·안내는 입력칸과 이어 두어 화면 읽기 프로그램이 함께 읽는다 */}
      {error ? <p id={`${id}-note`} className="mt-1 text-xs text-bad">{error}</p> : hint && <p id={`${id}-note`} className="mt-1 text-xs text-muted">{hint}</p>}
    </div>
  )
}

type TextAreaProps = TextareaHTMLAttributes<HTMLTextAreaElement> & { label: string; error?: string; hint?: string }

/** 여러 줄 입력. Field 와 같은 모양. */
export function TextArea({ label, error, hint, className, ...input }: TextAreaProps) {
  const id = useId()
  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1.5 block text-xs font-bold text-muted">{label}</label>
      <textarea
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={error || hint ? `${id}-note` : undefined}
        className={`min-h-28 w-full resize-y rounded-md border bg-white/5 px-3 py-2.5 text-[15px] leading-relaxed text-text outline-none focus:border-[#8f7cf0] focus:shadow-[0_0_0_3px_rgba(122,98,230,.25)] ${error ? 'border-bad' : 'border-line'}`}
        {...input}
      />
      {/* 오류·안내는 입력칸과 이어 두어 화면 읽기 프로그램이 함께 읽는다 */}
      {error ? <p id={`${id}-note`} className="mt-1 text-xs text-bad">{error}</p> : hint && <p id={`${id}-note`} className="mt-1 text-xs text-muted">{hint}</p>}
    </div>
  )
}

/** 별점 표시(★ 채움 + ☆ 빈 칸) */
export function Stars({ value, className = '' }: { value: number; className?: string }) {
  const full = Math.round(value)
  return (
    <span role="img" aria-label={`별점 ${value}점`} className={`tracking-[1px] text-gold ${className}`}>
      {'★'.repeat(full)}<span className="text-muted/40">{'★'.repeat(5 - full)}</span>
    </span>
  )
}

type Variant = 'main' | 'sub'

const MAIN = 'bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] text-white shadow-[0_0_14px_rgba(130,100,255,.35)] disabled:opacity-50 disabled:shadow-none'
const SUB = 'border border-[rgba(200,190,255,.4)] text-[#e3dfff] disabled:opacity-50'

const VARIANTS: Record<Variant, string> = {
  main: MAIN,
  sub: SUB,
}

export function Button({ variant = 'main', className = '', ...rest }: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant }) {
  return (
    <button
      type="button"
      className={`rounded-md px-4 py-3 text-[15px] font-bold transition ${VARIANTS[variant]} ${className}`}
      {...rest}
    />
  )
}

export function Card({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <section className={`rounded-md border border-line bg-glass backdrop-blur-[2px] ${className}`}>{children}</section>
}

/** 선택할 수 있는 작은 칸(거리·분류 고르기). 선택되면 보라. */
export function Chip({ selected = false, className = '', ...rest }: ButtonHTMLAttributes<HTMLButtonElement> & { selected?: boolean }) {
  return <button type="button" aria-pressed={selected} className={chipClass(selected, className)} {...rest} />
}

type BadgeTone = 'ok' | 'wait' | 'bad' | 'hidden' | 'notice'

const BADGE_TONES: Record<BadgeTone, string> = {
  ok: 'border-[rgba(60,190,140,.4)] bg-[rgba(60,190,140,.14)] text-ok',
  wait: 'border-[rgba(255,215,122,.38)] bg-[rgba(255,215,122,.12)] text-gold',
  bad: 'border-[rgba(255,110,90,.4)] bg-[rgba(255,110,90,.12)] text-bad',
  hidden: 'border-[rgba(160,140,255,.4)] bg-[rgba(122,98,230,.16)] text-[#c4b0ff]',
  notice: 'border-[rgba(255,215,122,.4)] bg-[rgba(255,215,122,.16)] text-gold',
}

/** 작은 상태 배지(모서리 4px). */
export function Badge({ tone, children, className = '' }: { tone: BadgeTone; children: ReactNode; className?: string }) {
  return <span className={`inline-block rounded-[4px] border px-1.5 py-px text-[10.5px] font-bold whitespace-nowrap ${BADGE_TONES[tone]} ${className}`}>{children}</span>
}

export function Alert({ children, tone = 'error' }: { children: ReactNode; tone?: 'error' | 'info' }) {
  return (
    <p role={tone === 'error' ? 'alert' : 'status'}
       className={`rounded-md px-3 py-2.5 text-sm ${tone === 'error' ? 'border border-[rgba(255,110,90,.4)] bg-[rgba(255,110,90,.12)] text-bad' : 'border border-line bg-glass-strong text-sky'}`}>
      {children}
    </p>
  )
}

const PILLS = {
  APPROVED: ['공개', 'ok'],
  PENDING: ['승인 대기', 'wait'],
  REJECTED: ['반려', 'bad'],
  HIDDEN: ['숨김', 'hidden'],
} as const

export function StatusPill({ status, hidden }: { status: ApprovalStatus; hidden?: boolean }) {
  const [label, tone] = PILLS[hidden ? 'HIDDEN' : status]
  return <Badge tone={tone}>{label}</Badge>
}

export function Spinner({ label = '불러오는 중' }: { label?: string }) {
  return (
    <div role="status" aria-label={label} className="flex justify-center py-10">
      <span className="h-6 w-6 animate-spin rounded-full border-[3px] border-line border-t-violet" />
    </div>
  )
}
