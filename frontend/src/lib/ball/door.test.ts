import { expect, test } from 'vitest'
import {
  DOOR_THICKNESS,
  OPEN_DEG,
  doorLayers,
  doorRadius,
  doorView,
  drawDoor,
  drawFront,
  drawKnuckle,
  drawWallLeaf,
  project,
} from '@/lib/ball/door'
import { ballGeometry, drawCap, rasterizeSymbol, symbolSize, toSymbolBits, type Pixels } from '@/lib/ball/sphere'
import { createPixelsContext } from '@/test/pixelsContext'

// 휴대폰 화면(배율 1)의 캔버스 크기와 공 자리
const W = 389, H = 303
const geo = ballGeometry(119, 195, 151)
const size = symbolSize(geo.R)
const bits = toSymbolBits(rasterizeSymbol(size), size)
const rad = (deg: number) => (-deg * Math.PI) / 180

function pixels(): Pixels {
  return { width: W, height: H, data: new Uint8ClampedArray(W * H * 4) }
}

function holeDistance(x: number, y: number) {
  return Math.hypot(x + 0.5 - geo.OX, y + 0.5 - geo.OY)
}

test('frontAtZeroMatchesClosedCap', () => {
  const cap = pixels(), front = pixels()
  drawCap(cap, [1, 0, 0, 0, 1, 0, 0, 0, 1], geo, bits)
  drawFront(front, geo, doorView(0), bits)
  let worst = 0, painted = 0
  for (let i = 0; i < cap.data.length; i++) worst = Math.max(worst, Math.abs(cap.data[i] - front.data[i]))
  for (let i = 3; i < front.data.length; i += 4) if (front.data[i] > 0) painted++
  expect(painted).toBeGreaterThan(9000)
  expect(worst).toBeLessThanOrEqual(8)
})

test('perspectiveGrowsInWhileTheDoorStartsMoving', () => {
  expect(doorView(0).persWeight).toBe(0)
  expect(doorView(rad(10)).persWeight).toBeGreaterThan(0)
  expect(doorView(rad(10)).persWeight).toBeLessThan(1)
  expect(doorView(rad(35)).persWeight).toBe(1)
  expect(doorView(rad(OPEN_DEG)).persWeight).toBe(1)
})

test('doorLayersAreBodyThenBackThenFront', () => {
  const layers = doorLayers(geo)
  const body = layers.filter((l) => l.kind === 'body')
  expect(layers.filter((l) => l.kind === 'back')).toHaveLength(1)
  expect(layers.filter((l) => l.kind === 'front')).toHaveLength(1)
  const K = geo.R / 130
  expect(layers.find((l) => l.kind === 'back')?.z).toBeCloseTo(-DOOR_THICKNESS * K, 9)
  // 몸통 층은 앞면과 뒷면 사이를 1px 보다 촘촘하게 채운다
  expect(body.length).toBeGreaterThanOrEqual(1)
  const depths = [0, ...body.map((l) => l.z).sort((a, b) => b - a)]
  expect(depths[depths.length - 1]).toBeCloseTo(-DOOR_THICKNESS * K, 9)
  for (let k = 1; k < depths.length; k++) expect(depths[k - 1] - depths[k]).toBeLessThan(1)
})

test('hingeAxisDoesNotMove', () => {
  // 경첩 축(문 안쪽 면의 왼쪽 끝)은 문이 얼마나 열려도 같은 자리에 있다
  const K = geo.R / 130
  const half = project(geo, -doorRadius(geo), 0, -DOOR_THICKNESS * K, doorView(rad(40)))
  const open = project(geo, -doorRadius(geo), 0, -DOOR_THICKNESS * K, doorView(rad(OPEN_DEG)))
  expect(open[0]).toBeCloseTo(half[0], 9)
  expect(open[1]).toBeCloseTo(half[1], 9)
  expect(open[2]).toBeCloseTo(half[2], 9)
})

test('openDoorClearsHole', () => {
  const { ctx, pixels: out } = createPixelsContext(W, H)
  drawDoor(ctx, geo, rad(OPEN_DEG), bits)
  // 경첩(벽 날개·축 마디)은 일부러 구멍 안에 그리는 것이라 문이 가린 자리에서 뺀다
  const hinge = pixels()
  drawWallLeaf(hinge, geo)
  drawKnuckle(hinge, geo, doorView(rad(OPEN_DEG)))
  const r = doorRadius(geo)
  let inside = 0, covered = 0, anywhere = 0
  for (let y = 0; y < H; y++) {
    for (let x = 0; x < W; x++) {
      const i = (y * W + x) * 4 + 3
      if (out.data[i] > 0) anywhere++
      if (holeDistance(x, y) >= r) continue
      inside++
      if (out.data[i] >= 128 && hinge.data[i] < 128) covered++
    }
  }
  // 문은 구멍 밖(왼쪽)에 그려져 있다
  expect(anywhere).toBeGreaterThan(5000)
  expect(covered / inside).toBeLessThanOrEqual(0.03)
})

test('hingeStaysInsideHole', () => {
  const r = doorRadius(geo)
  for (const deg of [20, 60, 95, 110]) {
    const out = pixels()
    drawWallLeaf(out, geo)
    drawKnuckle(out, geo, doorView(rad(deg)))
    let outside = 0, drawn = 0
    for (let y = 0; y < H; y++) {
      for (let x = 0; x < W; x++) {
        if (out.data[(y * W + x) * 4 + 3] === 0) continue
        drawn++
        if (holeDistance(x, y) > r + 0.5) outside++
      }
    }
    expect(drawn, `${deg}°`).toBeGreaterThan(100)
    expect(outside, `${deg}°`).toBe(0)
  }
})
