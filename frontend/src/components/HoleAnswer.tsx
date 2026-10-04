import { useLayoutEffect, useRef } from 'react'
import { applyMenuStyle, createDomMeasure, fitHoleText, holeColumns } from '@/lib/fitHoleText'

export type HoleAnswerProps = {
  menu: string
  price: string
  store: string
  /** 화면 읽기용 전체 문장. 이 글자는 부모 결과 묶음이 갖고 여기서는 그리지 않는다. */
  srText: string
  /** 구멍 반지름(px). 지름 238 공이면 약 57.7. */
  holeRadius?: number
}

/** 238px 공의 구멍 반지름: 63/130 × 119. */
const DEFAULT_HOLE_RADIUS = 57.7

/** 구멍 속에 떠오르는 메뉴·가격·가게 이름. 구멍 크기에 맞춰 글자를 줄이거나 자른다. */
export default function HoleAnswer({ menu, price, store, holeRadius = DEFAULT_HOLE_RADIUS }: HoleAnswerProps) {
  const rootRef = useRef<HTMLDivElement>(null)
  const menuRef = useRef<HTMLElement>(null)
  const priceRef = useRef<HTMLSpanElement>(null)
  const storeRef = useRef<HTMLSpanElement>(null)
  // 글자 열과 가격 줄 너비도 구멍 크기를 따른다(238px 공에서 104·70px)
  const widths = holeColumns(holeRadius)

  useLayoutEffect(() => {
    const root = rootRef.current, menuEl = menuRef.current, priceEl = priceRef.current, storeEl = storeRef.current
    if (!root?.parentElement || !menuEl || !priceEl || !storeEl) return
    const hole = root.parentElement
    const run = () => {
      const measure = createDomMeasure({ hole, menu: menuEl, price: priceEl, store: storeEl })
      const fit = fitHoleText(holeRadius, measure)
      applyMenuStyle(menuEl, fit.menuPx, fit.menuMaxWidth, fit.clamp)
      storeEl.style.maxWidth = `${fit.storeMaxWidth}px`
    }
    run()
    // 글꼴이 늦게 들어와 글자 너비가 달라지면 다시 맞춘다
    let alive = true
    void document.fonts?.ready.then(() => {
      if (alive) run()
    })
    return () => {
      alive = false
    }
  }, [menu, price, store, holeRadius])

  return (
    <div ref={rootRef} aria-hidden="true" className="hole-answer absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 text-center" style={{ width: widths.column }}>
      <b
        ref={menuRef}
        className="block text-[18px] leading-[1.2] font-bold break-keep text-[#f4efff] [overflow-wrap:anywhere] [text-shadow:0_1px_2px_rgba(0,0,0,.7),0_0_10px_rgba(190,160,255,.8)]"
      >
        {menu}
      </b>
      <span ref={priceRef} style={{ maxWidth: widths.price }} className="mx-auto mt-0.5 block overflow-hidden text-ellipsis whitespace-nowrap text-[11px] leading-[1.2] font-bold text-gold [text-shadow:0_0_8px_rgba(255,200,90,.6)]">
        {price}
      </span>
      <span ref={storeRef} className="mx-auto mt-0.5 block max-w-[86px] overflow-hidden text-[10px] leading-[1.2] text-ellipsis whitespace-nowrap text-[#c9bcff]">
        {store}
      </span>
    </div>
  )
}
