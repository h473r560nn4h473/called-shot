/** 구멍 중심을 원점으로 둔 글자 상자(px). */
export type Box = { left: number; right: number; top: number; bottom: number }

/** 글자를 실제로 놓아 보고 상자를 재는 쪽. 화면에서는 DOM 이고 테스트에서는 가짜. */
export type Measure = {
  /** 메뉴를 이 글자 크기·최대 너비로 놓았을 때 보이는 줄마다의 상자. clamp 이면 두 줄에서 자른다. */
  menuLines(fontPx: number, maxWidth: number | null, clamp: boolean): Box[]
  /** 가격 줄 상자. 바로 앞에 놓아 본 메뉴 모양을 따른다. */
  price(): Box
  /** 가게 이름 줄 상자(칸 너비 maxWidth 로 놓았을 때). */
  store(maxWidth: number): Box
}

export type HoleTextFit = {
  menuPx: number
  clamp: boolean
  menuMaxWidth: number | null
  storeMaxWidth: number
}

/** 구멍 가장자리는 테두리와 안쪽 그림자로 어두워서 글자는 가장자리에서 이만큼 안쪽까지만 둔다. */
const EDGE = 12
const MENU_MAX_PX = 18
const MENU_MIN_PX = 12
const MENU_LINES = 2
/** 아래 너비들은 238px 공(구멍 반지름 57.7)을 기준으로 적었고 큰 공에서는 구멍 크기에 맞춰 늘린다. */
const BASE_HOLE_RADIUS = 57.7
/** 글자 열 너비 */
const COLUMN_WIDTH = 104
/** 가격 줄 최대 너비 */
const PRICE_WIDTH = 70
const CLAMP_WIDTH_FROM = 100
const CLAMP_WIDTH_TO = 56
const CLAMP_WIDTH_STEP = 4
const STORE_WIDTH_MAX = 86
const STORE_WIDTH_MIN = 30

/** 238px 공 기준 너비를 구멍 크기에 맞춘 값(px 단위 정수). 238px 공에서는 그대로다. */
export function holeWidth(base: number, holeRadius: number) {
  return Math.round((base * holeRadius) / BASE_HOLE_RADIUS)
}

/** 구멍 크기에 맞춘 글자 열·가격 줄 너비 */
export function holeColumns(holeRadius: number) {
  return { column: holeWidth(COLUMN_WIDTH, holeRadius), price: holeWidth(PRICE_WIDTH, holeRadius) }
}

function insideCircle(b: Box, limit: number) {
  return [
    [b.left, b.top],
    [b.right, b.top],
    [b.left, b.bottom],
    [b.right, b.bottom],
  ].every(([x, y]) => Math.hypot(x, y) <= limit)
}

/** 같은 높이의 상자는 한 줄로 센다. */
function lineCount(boxes: Box[]) {
  return new Set(boxes.map((b) => Math.round(b.top))).size
}

/** 가게 이름 칸 너비: 그 줄 가장 먼 높이에서 원이 허락하는 너비(238px 공에서 30~86px). */
function storeWidthAt(limit: number, measure: Measure, min: number, max: number) {
  const b = measure.store(max)
  const y = Math.max(Math.abs(b.top), Math.abs(b.bottom))
  const chord = 2 * Math.sqrt(Math.max(0, limit * limit - y * y)) - 2
  return Math.max(min, Math.min(max, chord))
}

/**
 * 구멍 속 글자 맞추기. 메뉴는 18px 에서 12px 까지 줄이며 두 줄 안에 모든 상자가 허용 원 안에 들면 멈춘다.
 * 12px 로도 안 되면 두 줄에서 "…"로 자르고 줄 너비를 100px 에서 56px 까지(238px 공 기준) 좁혀 가며 맞춘다.
 */
export function fitHoleText(holeRadius: number, measure: Measure): HoleTextFit {
  const limit = holeRadius - EDGE
  const storeMin = holeWidth(STORE_WIDTH_MIN, holeRadius)
  const storeMax = holeWidth(STORE_WIDTH_MAX, holeRadius)
  const clampFrom = holeWidth(CLAMP_WIDTH_FROM, holeRadius)
  const clampTo = holeWidth(CLAMP_WIDTH_TO, holeRadius)
  const clampStep = holeWidth(CLAMP_WIDTH_STEP, holeRadius)

  function fits(menuLines: Box[], storeMaxWidth: number) {
    return [...menuLines, measure.price(), measure.store(storeMaxWidth)].every((b) => insideCircle(b, limit))
  }

  for (let px = MENU_MAX_PX; px >= MENU_MIN_PX; px--) {
    const lines = measure.menuLines(px, null, false)
    if (lineCount(lines) > MENU_LINES) continue
    const storeMaxWidth = storeWidthAt(limit, measure, storeMin, storeMax)
    if (fits(lines, storeMaxWidth)) return { menuPx: px, clamp: false, menuMaxWidth: null, storeMaxWidth }
  }

  // 좁히다 보면 마지막에는 꼭 가장 좁은 너비를 거친다
  for (let next = clampFrom; ; next -= clampStep) {
    const width = Math.max(next, clampTo)
    const lines = measure.menuLines(MENU_MIN_PX, width, true)
    const storeMaxWidth = storeWidthAt(limit, measure, storeMin, storeMax)
    if (fits(lines, storeMaxWidth) || width === clampTo) {
      return { menuPx: MENU_MIN_PX, clamp: true, menuMaxWidth: width, storeMaxWidth }
    }
  }
}

export type HoleElements = {
  /** 구멍 중심이 되는 요소(글자 묶음을 가운데에 품은 부모). */
  hole: HTMLElement
  menu: HTMLElement
  price: HTMLElement
  store: HTMLElement
}

/** 메뉴 요소에 글자 크기·최대 너비·두 줄 자르기를 입힌다. */
export function applyMenuStyle(menu: HTMLElement, fontPx: number, maxWidth: number | null, clamp: boolean) {
  menu.style.fontSize = `${fontPx}px`
  // 좁힌 메뉴 칸이 열 왼쪽에 붙지 않고 가운데에 놓이게 한다
  menu.style.marginLeft = 'auto'
  menu.style.marginRight = 'auto'
  menu.style.maxWidth = maxWidth === null ? '' : `${maxWidth}px`
  menu.style.display = clamp ? '-webkit-box' : 'block'
  menu.style.setProperty('-webkit-box-orient', clamp ? 'vertical' : '')
  menu.style.setProperty('-webkit-line-clamp', clamp ? String(MENU_LINES) : '')
  menu.style.overflow = clamp ? 'hidden' : ''
}

/** 글자가 실제로 차지하는 상자 하나(칸보다 글자가 좁으면 글자 너비로 가운데에 모은다). */
function textBox(el: HTMLElement, origin: { x: number; y: number }): Box {
  const range = document.createRange()
  range.selectNodeContents(el)
  // 범위 크기를 못 재는 환경(jsdom)에서는 칸 너비를 그대로 쓴다
  const text = typeof range.getBoundingClientRect === 'function' ? range.getBoundingClientRect() : el.getBoundingClientRect()
  const slot = el.getBoundingClientRect()
  const width = Math.min(text.width, slot.width)
  const mid = slot.left + slot.width / 2
  return {
    left: mid - width / 2 - origin.x,
    right: mid + width / 2 - origin.x,
    top: slot.top - origin.y,
    bottom: slot.bottom - origin.y,
  }
}

/** DOM 으로 재는 Measure. 재는 동안 요소 스타일을 직접 바꾸므로 마지막 호출 상태가 화면에 남는다. */
export function createDomMeasure(els: HoleElements): Measure {
  function origin() {
    const r = els.hole.getBoundingClientRect()
    return { x: r.left + r.width / 2, y: r.top + r.height / 2 }
  }
  return {
    menuLines(fontPx, maxWidth, clamp) {
      applyMenuStyle(els.menu, fontPx, maxWidth, clamp)
      const o = origin()
      const slot = els.menu.getBoundingClientRect()
      const range = document.createRange()
      range.selectNodeContents(els.menu)
      // 두 줄에서 잘렸다면 칸 밖으로 가려진 줄은 뺀다
      const rects = typeof range.getClientRects === 'function' ? Array.from(range.getClientRects()) : []
      return rects
        .filter((r) => r.width > 0 && r.bottom <= slot.bottom + 1)
        .map((r) => ({
          left: Math.max(r.left, slot.left) - o.x,
          right: Math.min(r.right, slot.right) - o.x,
          top: r.top - o.y,
          bottom: r.bottom - o.y,
        }))
    },
    price: () => textBox(els.price, origin()),
    store(maxWidth) {
      els.store.style.maxWidth = `${maxWidth}px`
      return textBox(els.store, origin())
    },
  }
}
