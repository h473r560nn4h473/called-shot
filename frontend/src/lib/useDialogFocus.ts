import { useEffect, useRef, type RefObject } from 'react'

const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'

/**
 * 떠 있는 창의 키보드 처리: 열리면 창으로 포커스를 옮기고 Tab 은 창 안에서만 돌게 하고
 * Esc 로 닫으며 닫히면 창을 연 단추로 포커스를 돌려준다.
 */
export function useDialogFocus(box: RefObject<HTMLElement | null>, onClose: () => void) {
  const close = useRef(onClose)
  useEffect(() => {
    close.current = onClose
  })

  useEffect(() => {
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    box.current?.focus()

    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        close.current()
        return
      }
      if (e.key !== 'Tab' || !box.current) return
      const items = Array.from(box.current.querySelectorAll<HTMLElement>(FOCUSABLE))
      if (items.length === 0) {
        e.preventDefault()
        return
      }
      const first = items[0]
      const last = items[items.length - 1]
      const active = document.activeElement
      const inside = box.current.contains(active)
      if (e.shiftKey && (active === first || !inside || active === box.current)) {
        e.preventDefault()
        last.focus()
      }
      else if (!e.shiftKey && (active === last || !inside)) {
        e.preventDefault()
        first.focus()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => {
      window.removeEventListener('keydown', onKey)
      // 창을 연 단추가 아직 화면에 있으면 그리로 돌려준다
      if (opener?.isConnected) opener.focus()
    }
  }, [box])
}
