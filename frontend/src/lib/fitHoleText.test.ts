import { describe, expect, it } from 'vitest'
import { applyMenuStyle, fitHoleText, holeColumns, type Box, type Measure } from '@/lib/fitHoleText'

const HOLE_RADIUS = 57.7
const LIMIT = HOLE_RADIUS - 12
const COLUMN = 104
const LINE = 1.2
const CHAR = 0.92

/** 브라우저처럼 줄을 나눈다: 띄어쓰기에서 꺾고 띄어쓰기 없는 긴 덩어리는 글자 어디서든 꺾는다. */
function wrap(text: string, fontPx: number, maxWidth: number): number[] {
  const cw = CHAR * fontPx
  const perLine = Math.max(1, Math.floor(maxWidth / cw))
  const lines: number[] = []
  let cur = 0
  for (const word of text.split(' ')) {
    let len = [...word].length
    const need = cur === 0 ? len : cur + 1 + len
    if (need <= perLine) {
      cur = need
      continue
    }
    if (cur > 0) lines.push(cur)
    cur = 0
    while (len > perLine) {
      lines.push(perLine)
      len -= perLine
    }
    cur = len
  }
  lines.push(cur)
  return lines.map((n) => n * cw)
}

/** 가짜 측정기: 한 글자 너비 = 0.92 × 글자 크기이고 줄 높이는 1.2배이며 가운데 정렬 블록을 구멍 중심에 맞춘다. */
function fakeMeasure(menu: string, price: string, store: string, column = COLUMN, priceMax = 70): Measure {
  let menuWidths: number[] = []
  let menuPx = 18
  const priceH = 11 * LINE
  const storeH = 10 * LINE
  function layout() {
    const menuH = menuWidths.length * menuPx * LINE
    const total = menuH + 2 + priceH + 2 + storeH
    return { top: -total / 2, menuH }
  }
  const box = (w: number, top: number, h: number): Box => ({ left: -w / 2, right: w / 2, top, bottom: top + h })
  return {
    menuLines(fontPx, maxWidth, clamp) {
      menuPx = fontPx
      const all = wrap(menu, fontPx, maxWidth ?? column)
      menuWidths = clamp ? all.slice(0, 2) : all
      const { top } = layout()
      return menuWidths.map((w, i) => box(w, top + i * fontPx * LINE, fontPx * LINE))
    },
    price() {
      const { top, menuH } = layout()
      return box(Math.min([...price].length * CHAR * 11, priceMax), top + menuH + 2, priceH)
    },
    store(maxWidth) {
      const { top, menuH } = layout()
      return box(Math.min([...store].length * CHAR * 10, maxWidth), top + menuH + 2 + priceH + 2, storeH)
    },
  }
}

function inside(b: Box, limit = LIMIT) {
  return [[b.left, b.top], [b.right, b.top], [b.left, b.bottom], [b.right, b.bottom]].every(([x, y]) => Math.hypot(x, y) <= limit)
}

describe('fitHoleText', () => {
  it('shortNameKeeps18px', () => {
    const r = fitHoleText(HOLE_RADIUS, fakeMeasure('순대국밥', '9,000원', '달무리 국밥'))
    expect(r.menuPx).toBe(18)
    expect(r.clamp).toBe(false)
  })

  it('longNameShrinks', () => {
    const r = fitHoleText(HOLE_RADIUS, fakeMeasure('고기 듬뿍 김치찌개 정식', '11,000원', '할머니 손맛 김치찌개'))
    expect(r.menuPx).toBeGreaterThan(12)
    expect(r.menuPx).toBeLessThan(18)
    expect(r.clamp).toBe(false)
  })

  it('veryLongNameClamps', () => {
    const r = fitHoleText(HOLE_RADIUS, fakeMeasure('트러플 크림 리조또와 구운 버섯 샐러드 세트', '24,500원', '루나 테이블 이탈리안 비스트로'))
    expect(r.clamp).toBe(true)
    expect(r.menuMaxWidth).not.toBeNull()
    expect(r.menuMaxWidth!).toBeLessThanOrEqual(100)
  })

  it('unspacedLongNameStaysInside', () => {
    const menu = '가'.repeat(30)
    const price = '1234567890123456원'
    const store = '나'.repeat(30)
    const m = fakeMeasure(menu, price, store)
    const r = fitHoleText(HOLE_RADIUS, m)
    const boxes = [...m.menuLines(r.menuPx, r.menuMaxWidth, r.clamp), m.price(), m.store(r.storeMaxWidth)]
    expect(boxes.length).toBeGreaterThan(2)
    boxes.forEach((b) => expect(inside(b)).toBe(true))
  })

  it('storeWidthFollowsChord', () => {
    const high = fitHoleText(HOLE_RADIUS, fakeMeasure('순대국밥', '9,000원', '달무리 국밥 본점'))
    const low = fitHoleText(HOLE_RADIUS, fakeMeasure('고기 듬뿍 김치찌개 정식 오늘의 특선', '9,000원', '달무리 국밥 본점'))
    expect(high.storeMaxWidth).toBeGreaterThanOrEqual(30)
    expect(high.storeMaxWidth).toBeLessThanOrEqual(86)
    expect(low.storeMaxWidth).toBeLessThan(high.storeMaxWidth)
  })
})

describe('fitHoleText on the 340 ball', () => {
  // 340px 공의 구멍 반지름: 63/130 × 170
  const BIG = (170 * 63) / 130
  const { column, price } = holeColumns(BIG)

  it('columnsScaleWithHole', () => {
    expect(holeColumns((119 * 63) / 130)).toEqual({ column: 104, price: 70 })
    expect(column).toBe(148)
    expect(price).toBe(100)
  })

  it('limitsScaleWithHole', () => {
    const m = fakeMeasure('트러플 크림 리조또와 구운 버섯 샐러드 세트 오늘의 특선 메뉴', '24,500원', '루나 테이블 이탈리안 비스트로 본점', column, price)
    const r = fitHoleText(BIG, m)
    expect(r.clamp).toBe(true)
    // 줄 너비는 143px 에서 80px 사이이고 가게 이름 칸은 43~123px
    expect(r.menuMaxWidth!).toBeLessThanOrEqual(143)
    expect(r.menuMaxWidth!).toBeGreaterThanOrEqual(80)
    expect(r.storeMaxWidth).toBeGreaterThanOrEqual(43)
    expect(r.storeMaxWidth).toBeLessThanOrEqual(123)
    const boxes = [...m.menuLines(r.menuPx, r.menuMaxWidth, r.clamp), m.price(), m.store(r.storeMaxWidth)]
    boxes.forEach((b) => expect(inside(b, BIG - 12)).toBe(true))
  })

  it('bigHoleKeepsLargerText', () => {
    const menu = '고기 듬뿍 김치찌개 정식'
    const small = fitHoleText(HOLE_RADIUS, fakeMeasure(menu, '11,000원', '할머니 손맛 김치찌개'))
    const big = fitHoleText(BIG, fakeMeasure(menu, '11,000원', '할머니 손맛 김치찌개', column, price))
    expect(big.menuPx).toBeGreaterThan(small.menuPx)
    expect(big.storeMaxWidth).toBeGreaterThan(86)
  })
})

describe('applyMenuStyle', () => {
  it('centersClampedMenu', () => {
    const el = document.createElement('b')
    applyMenuStyle(el, 12, 72, true)
    expect(el.style.marginLeft).toBe('auto')
    expect(el.style.marginRight).toBe('auto')
    expect(el.style.maxWidth).toBe('72px')
    expect(el.style.getPropertyValue('-webkit-line-clamp')).toBe('2')
  })
})
