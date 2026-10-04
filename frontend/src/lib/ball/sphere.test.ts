import { afterEach, expect, test, vi } from 'vitest'
import {
  ballGeometry,
  drawCap,
  inkAt,
  makeSymbolBits,
  rasterizeSymbol,
  symbolSize,
  toSymbolBits,
  type Pixels,
} from '@/lib/ball/sphere'

const R = 119
const IDENTITY = [1, 0, 0, 0, 1, 0, 0, 0, 1]

function pixels(width: number, height: number): Pixels {
  return { width, height, data: new Uint8ClampedArray(width * height * 4) }
}

function closedCap() {
  const geo = ballGeometry(R, R, R)
  const size = symbolSize(R)
  const bits = toSymbolBits(rasterizeSymbol(size), size)
  const out = pixels(2 * R, 2 * R)
  drawCap(out, IDENTITY, geo, bits)
  return { out, geo, bits }
}

afterEach(() => vi.restoreAllMocks())

test('capRadiusMatchesRatio', () => {
  const { out, geo } = closedCap()
  let far = 0
  for (let y = 0; y < out.height; y++) {
    for (let x = 0; x < out.width; x++) {
      if (out.data[(y * out.width + x) * 4 + 3] > 0) far = Math.max(far, Math.hypot(x + 0.5 - geo.OX, y + 0.5 - geo.OY))
    }
  }
  expect(Math.abs(far - (R * 63) / 130)).toBeLessThanOrEqual(1.5)
})

test('symbolIsDarkAtCenterRow', () => {
  const { out, geo } = closedCap()
  const y = Math.floor(geo.OY)
  let dark = 0
  for (let x = 0; x < out.width; x++) {
    const i = (y * out.width + x) * 4
    if (out.data[i + 3] > 0 && out.data[i] < 90) dark++
  }
  expect(dark).toBeGreaterThan(0)
  // 기호의 가로 끝(고리 바깥)보다 먼 흰 칠은 밝다
  const edge = (y * out.width + Math.round(geo.OX - 54)) * 4
  expect(out.data[edge]).toBeGreaterThan(150)
})

test('inkAtBlendsNeighbours', () => {
  const size = 4
  const data = new Uint8ClampedArray(size * size * 4)
  data[(1 * size + 1) * 4 + 3] = 255
  const bits = toSymbolBits(data, size)
  // 칸 가운데는 그 칸 값 그대로이고 칸 경계는 이웃과 반씩 섞인다
  expect(inkAt(bits, 1.5, 1.5)).toBeCloseTo(1, 9)
  expect(inkAt(bits, 2, 1.5)).toBeCloseTo(0.5, 9)
  expect(inkAt(bits, 0, 0)).toBe(0)
})

test('makeSymbolBitsReadsTheDrawnCanvas', () => {
  const drawn = new Uint8ClampedArray(3 * 3 * 4).fill(7)
  const g = { getImageData: () => ({ data: drawn }) }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(g as unknown as CanvasRenderingContext2D)
  const draw = vi.fn()
  expect(makeSymbolBits(3, draw)).toBe(drawn)
  expect(draw).toHaveBeenCalledWith(g)
})
