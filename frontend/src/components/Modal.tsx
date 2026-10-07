import { useEffect, useRef, type ReactNode } from 'react'

type Props = { title: string; onClose: () => void; children: ReactNode }

/** 화면 가운데(휴대폰에서는 아래)에 뜨는 창. 바깥을 누르거나 Esc 로 닫는다. */
export default function Modal({ title, onClose, children }: Props) {
  const box = useRef<HTMLDivElement>(null)
  const close = useRef(onClose)
  useEffect(() => {
    close.current = onClose
  })

  useEffect(() => {
    box.current?.focus()
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && close.current()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])

  return (
    <div className="fixed inset-0 z-40 flex items-end justify-center bg-[rgba(6,5,14,.7)] backdrop-blur-[2px] lg:items-center" onClick={onClose}>
      <div
        ref={box}
        role="dialog"
        aria-modal="true"
        aria-label={title}
        tabIndex={-1}
        onClick={(e) => e.stopPropagation()}
        className="max-h-[90dvh] w-full max-w-[480px] overflow-y-auto rounded-t-md border border-line bg-[#14102f] p-5 text-text outline-none lg:rounded-md"
      >
        <h2 className="mb-3 font-sans text-lg text-text">{title}</h2>
        {children}
      </div>
    </div>
  )
}
