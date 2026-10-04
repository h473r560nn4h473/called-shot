import {
  CAP_RATIO,
  blendOver,
  blendPixel,
  inkAt,
  paintCap,
  shade,
  type BallGeometry,
  type Pixels,
  type SymbolBits,
} from '@/lib/ball/sphere'

/**
 * 흰 칠 자리만 얇게 도려낸 뚜껑이 왼쪽 경첩을 축으로 밖으로 젖혀지는 문.
 * 길이는 모두 공 반지름 130 을 기준으로 한 값에 K(= R / 130)를 곱해 쓴다.
 * phi 는 문이 돈 각도(라디안)로 0 이 닫힘이고 열수록 음수다(다 열림 = OPEN_PHI).
 */

/** 다 열린 각도(도). */
export const OPEN_DEG = 110
/** 다 열린 각도(라디안이며 문을 그릴 때 넘기는 값). */
export const OPEN_PHI = (-OPEN_DEG * Math.PI) / 180
/** 문이 열리는 시간(ms)과 곡선(끝에서 살짝 지나쳤다 돌아온다). */
export const OPEN_MS = 800
export const OPEN_CURVE = [0.45, 0, 0.2, 1.12] as const
/** 문이 닫히는 시간(ms)과 곡선. */
export const CLOSE_MS = 650
export const CLOSE_CURVE = [0.4, 0, 0.2, 1] as const
/** 문 뒤 구멍의 바탕: 가운데는 어두운 보라이고 빛은 테두리 쪽에 은은하게. */
export const HOLE_BACKGROUND = 'radial-gradient(circle, #2a1868 0%, #24145c 38%, #3a2394 58%, #170c40 72%, #04020c 86%, #000 100%)'
/** 구멍 테두리 고리 두께(238px 공 기준 px). */
export const HOLE_RIM = 3.5

/** 문 반지름(= 흰 칠을 정면에서 본 반지름 = 구멍 반지름). */
const DOOR = 63
/** 원근의 세기: 화면에서 이만큼 떨어진 눈으로 본다. 작을수록 원근이 세다. */
const PERS = 460
/** 원근의 중심을 공 중심에서 오른쪽으로 옮긴 거리. */
const PO = 15
/**
 * 뚜껑 두께(흰 칠 가장자리에서 안쪽 면까지). 238px 공에서 1 이 약 0.92px 이다.
 * 경첩 축은 안쪽 면에 둔다. 바깥 면을 축으로 하면 열린 문이 구멍을 가린다.
 */
export const DOOR_THICKNESS = 4.4
/** 몸통 층 사이 간격의 최댓값. 층 사이가 벌어져 보이지 않도록 1px 보다 촘촘하게 쌓는다. */
const LAYER_STEP = 0.8
/** 경첩 축의 깊이(뚜껑 안쪽 면). */
const AXIS_Z = -DOOR_THICKNESS
/** 문 몸통 층 수(두께를 LAYER_STEP 보다 촘촘하게 나눈 수). */
const BODY_LAYERS = Math.max(1, Math.ceil(DOOR_THICKNESS / LAYER_STEP))
/** 흰 앞면 층을 정렬할 때 쓰는 깊이(앞면은 몸통보다 앞에 있다). */
const FRONT_Z = 8
/** 원근이 다 들어오는 진행 비율(다 열린 각도에 대한 비로 약 35°). */
const PERS_RAMP = 0.3
/** 경첩 반 높이. */
const HINGE_H = 10
/** 벽 날개 너비와 그 오른쪽에 지는 그림자 너비. */
const LEAF_W = 11
const LEAF_SHADOW = 3
/** 축 마디 반 너비. */
const KNUCKLE_W = 3.2
/** 경첩 테두리 굵기. */
const HINGE_LINE = 0.8
/** 몸통 층과 뒷면을 그리는 다각형의 꼭짓점 수. */
const OUTLINE_N = 56

type Rgb = [number, number, number]

export type DoorView = { phi: number; persWeight: number }

export type Layer =
  | { kind: 'body'; z: number; r: number; color: Rgb }
  | { kind: 'back'; z: number; r: number; color: Rgb }
  | { kind: 'front'; z: number }

function unit(geo: BallGeometry): number {
  return geo.R / 130
}

/** 캔버스 픽셀 단위의 문(= 구멍) 반지름. */
export function doorRadius(geo: BallGeometry): number {
  return DOOR * unit(geo)
}

/** 문이 돈 비율(0 닫힘 ~ 1 다 열림). */
function turnOf(phi: number): number {
  return Math.abs(phi) / ((OPEN_DEG * Math.PI) / 180)
}

/**
 * 문 각도에 맞는 보기. 닫힌 공은 원근 없이 그려지므로 원근은 문이 움직이기 시작하면서 서서히 들어온다
 * (0°에서 0이고 약 35°에서 다 들어옴). 그래서 문이 움직이는 순간 흰 부분이 닫힌 공과 달라 보이지 않는다.
 */
export function doorView(phi: number): DoorView {
  const pk = Math.min(1, turnOf(phi) / PERS_RAMP)
  return { phi, persWeight: pk * pk * (3 - 2 * pk) }
}

/**
 * 문 좌표 x·y·z 를 캔버스 위치로 옮긴다. 문 좌표는 공 중심 기준이고 z 는 흰 칠 면이 0 이며 안쪽이 음수.
 * 문은 왼쪽 끝·안쪽 면(x 가 -문 반지름이고 z 가 축 깊이인 곳)을 지나는 세로축으로 돈다.
 * 돌려주는 값은 캔버스 x·캔버스 y·돈 뒤의 깊이(클수록 앞)를 차례로 담은 배열.
 */
export function project(geo: BallGeometry, x: number, y: number, z: number, view: DoorView): [number, number, number] {
  const K = unit(geo), dr = DOOR * K, az = AXIS_Z * K, pers = PERS * K, po = PO * K
  const c = Math.cos(view.phi), s = Math.sin(view.phi)
  const X = x + dr, Z = z - az
  const x2 = -dr + X * c + Z * s, z2 = az - X * s + Z * c
  const k = pers / (pers - z2 * view.persWeight)
  return [geo.OX + po + (x2 - po) * k, geo.OY + y * k, z2]
}

/** 문 층: 얇은 검은 몸통(뚜껑 테두리)·뒷면 금속판·그 위의 흰 앞면(앞면은 공 표면 그대로 drawFront 가 그린다). */
export function doorLayers(geo: BallGeometry): Layer[] {
  const K = unit(geo), r = DOOR * K, layers: Layer[] = []
  for (let n = BODY_LAYERS; n >= 1; n--) {
    const t = n / BODY_LAYERS
    layers.push({ kind: 'body', z: AXIS_Z * K * t, r, color: [12 + 16 * t, 12 + 16 * t, 18 + 20 * t] })
  }
  layers.push({ kind: 'back', z: AXIS_Z * K, r, color: [40, 40, 54] })
  layers.push({ kind: 'front', z: FRONT_Z * K })
  return layers
}

/** 그릴 순서(먼 층부터). */
export function layerOrder(geo: BallGeometry, view: DoorView): Layer[] {
  return doorLayers(geo)
    .map((layer) => ({ layer, depth: project(geo, 0, 0, layer.z, view)[2] }))
    .sort((a, b) => a.depth - b.depth)
    .map((o) => o.layer)
}

type Box = [number, number, number, number]

function clampBox(x0: number, y0: number, x1: number, y1: number, width: number, height: number): Box {
  return [Math.max(0, Math.floor(x0)), Math.max(0, Math.floor(y0)), Math.min(width, Math.ceil(x1)), Math.min(height, Math.ceil(y1))]
}

/** 문 앞면이 화면에서 차지할 수 있는 범위 x0·y0·x1·y1 배열(width×height 안으로 자름). */
export function frontBounds(geo: BallGeometry, view: DoorView, width: number, height: number): Box {
  const dr = doorRadius(geo), capH = geo.R - geo.R * geo.capCos
  let x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9
  for (let k = 0; k < 32; k++) {
    const a = (k / 32) * Math.PI * 2
    for (const z of [0, capH]) {
      const p = project(geo, dr * Math.cos(a), dr * Math.sin(a), z, view)
      if (p[0] < x0) x0 = p[0]
      if (p[0] > x1) x1 = p[0]
      if (p[1] < y0) y0 = p[1]
      if (p[1] > y1) y1 = p[1]
    }
  }
  return clampBox(x0 - 2, y0 - 2, x1 + 2, y1 + 2, width, height)
}

/**
 * 문 앞면(공의 흰 칠 부분인 구면)을 픽셀마다 그린다. 화면 픽셀에서 시선을 쏴 문과 함께 돈 구면과 만나는 점을 찾고
 * 닫힌 공과 같은 빛·기호 식으로 칠한다. frontBounds 범위 안의 픽셀은 모두 새로 쓴다(앞면이 아닌 곳은 투명).
 */
export function drawFront(out: Pixels, geo: BallGeometry, view: DoorView, bits: SymbolBits): void {
  const [x0, y0, x1, y1] = frontBounds(geo, view, out.width, out.height)
  if (x1 <= x0 || y1 <= y0) return
  const { R, OX, OY, capCos } = geo, K = unit(geo), d = out.data
  const dr = DOOR * K, az = AXIS_Z * K, po = PO * K, capR = R * CAP_RATIO, capH = R * capCos
  const c = Math.cos(view.phi), s = Math.sin(view.phi), f = view.persWeight / (PERS * K)
  for (let y = y0; y < y1; y++) {
    const v = y + 0.5 - OY
    for (let x = x0; x < x1; x++) {
      const u = x + 0.5 - OX, i = (y * out.width + x) * 4
      d[i] = d[i + 1] = d[i + 2] = d[i + 3] = 0
      // 시선(화면 평면의 점 + 방향)을 문 좌표로 옮긴다(구 중심 기준)
      const dxw = (u - po) * f, dyw = v * f, dzw = -1
      const ox = (u + dr) * c + az * s - dr, oz = (u + dr) * s - az * c + az + capH
      const dx = dxw * c - dzw * s, dz = dxw * s + dzw * c, dy = dyw
      const A = dx * dx + dy * dy + dz * dz, B = ox * dx + v * dy + oz * dz, C = ox * ox + v * v + oz * oz - R * R
      const disc = B * B - A * C
      if (disc <= 0) continue
      const t = (-B - Math.sqrt(disc)) / A
      const nx = (ox + t * dx) / R, ny = (v + t * dy) / R, nz = (oz + t * dz) / R
      let cov = (nz - capCos) / 0.012
      if (cov <= 0) continue
      if (cov > 1) cov = 1
      // 비스듬히 보여 구의 윤곽이 되는 곳은 부드럽게
      const edge = -(nx * dx + ny * dy + nz * dz) / Math.sqrt(A) / 0.03
      if (edge < 1) cov *= edge
      const ink = inkAt(bits, capR + nx * R, capR + ny * R)
      // 빛은 화면에 고정이므로 문과 함께 돈 법선을 화면 쪽으로 되돌려 밝기를 잰다
      paintCap(d, i, ink, shade(nx * c + nz * s, ny, -nx * s + nz * c), cov)
    }
  }
}

// ---- 경첩: 구멍 안쪽 왼쪽 벽의 날개와 문 안쪽 면 가장자리의 축 마디. 모두 구멍 원 안으로 자른다. ----

type Stop = [number, Rgb]

const LEAF_STOPS: Stop[] = [[0, [0x2a, 0x2a, 0x36]], [0.5, [0x77, 0x77, 0x8c]], [1, [0x1a, 0x1a, 0x22]]]
const KNUCKLE_STOPS: Stop[] = [[0, [0x2a, 0x2a, 0x36]], [0.45, [0xc8, 0xc8, 0xda]], [1, [0x3a, 0x3a, 0x4a]]]

function gradient(stops: Stop[], t: number): Rgb {
  if (t <= stops[0][0]) return stops[0][1]
  for (let k = 1; k < stops.length; k++) {
    const [t1, c1] = stops[k]
    if (t <= t1) {
      const [t0, c0] = stops[k - 1], a = (t - t0) / (t1 - t0)
      return [c0[0] + (c1[0] - c0[0]) * a, c0[1] + (c1[1] - c0[1]) * a, c0[2] + (c1[2] - c0[2]) * a]
    }
  }
  return stops[stops.length - 1][1]
}

/** 가운데 cx·cy와 반 너비 hx·반 높이 hy에 모서리 반지름 r 인 둥근 모서리 상자까지의 부호 있는 거리(안쪽이 음수). */
function boxDistance(px: number, py: number, cx: number, cy: number, hx: number, hy: number, r: number): number {
  const qx = Math.abs(px - cx) - (hx - r), qy = Math.abs(py - cy) - (hy - r)
  return Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r
}

/** 거리 dist 인 픽셀(폭 1)이 거리 범위 lo~hi 와 겹치는 비율. 가장자리를 부드럽게 칠할 때 쓴다. */
function band(dist: number, lo: number, hi: number): number {
  return Math.max(0, Math.min(dist + 0.5, hi) - Math.max(dist - 0.5, lo))
}

/** 구멍 원 안에 드는 비율(원 가장자리 픽셀은 부드럽게). */
function holeCover(geo: BallGeometry, px: number, py: number): number {
  return Math.max(0, Math.min(1, doorRadius(geo) - Math.hypot(px - geo.OX, py - geo.OY) + 0.5))
}

/** 벽 날개 상자 [왼쪽·위·너비·높이]. 구멍 왼쪽 테두리에 붙어 있고 문 각도와 상관없다. */
export function wallLeafRect(geo: BallGeometry): [number, number, number, number] {
  const K = unit(geo), hh = HINGE_H * K
  return [geo.OX - DOOR * K, geo.OY - hh, LEAF_W * K, 2 * hh]
}

/** 축 마디 상자 [왼쪽·위·너비·높이](모서리는 반 너비만큼 둥글다). 문 안쪽 면 왼쪽 끝의 경첩 축 위에 있다. */
export function knuckleRect(geo: BallGeometry, view: DoorView): [number, number, number, number] {
  const K = unit(geo), hh = HINGE_H * K, w = KNUCKLE_W * K
  const a = project(geo, -DOOR * K, -hh - 2 * K, AXIS_Z * K, view)
  const b = project(geo, -DOOR * K, hh + 2 * K, AXIS_Z * K, view)
  return [a[0] - w, a[1], 2 * w, b[1] - a[1]]
}

/** 상자에 테두리 굵기 pad 를 더해 둘러싸고 width×height 안으로 자른 픽셀 범위. */
function rectPixels(rect: [number, number, number, number], pad: number, width: number, height: number): Box {
  return clampBox(rect[0] - pad - 1, rect[1] - pad - 1, rect[0] + rect[2] + pad + 1, rect[1] + rect[3] + pad + 1, width, height)
}

/** 벽 날개(그림자 포함)가 칠하는 픽셀 범위. */
function wallLeafBounds(geo: BallGeometry, width: number, height: number): Box {
  const K = unit(geo), [lx, ly, lw, lh] = wallLeafRect(geo)
  return rectPixels([lx, ly, lw + LEAF_SHADOW * K, lh], HINGE_LINE * K, width, height)
}

/** 축 마디가 칠하는 픽셀 범위. */
function knuckleBounds(geo: BallGeometry, view: DoorView, width: number, height: number): Box {
  return rectPixels(knuckleRect(geo, view), HINGE_LINE * unit(geo), width, height)
}

/** 구멍 안쪽 왼쪽 벽의 경첩 날개를 그린다(닫힌 동안은 문에 가려지도록 문보다 먼저). */
export function drawWallLeaf(out: Pixels, geo: BallGeometry): void {
  const K = unit(geo), rect = wallLeafRect(geo), line = HINGE_LINE * K, shadowW = LEAF_SHADOW * K
  const [lx, ly, lw, lh] = rect, cx = lx + lw / 2, cy = ly + lh / 2
  const [x0, y0, x1, y1] = wallLeafBounds(geo, out.width, out.height)
  const d = out.data
  for (let y = y0; y < y1; y++) {
    for (let x = x0; x < x1; x++) {
      const px = x + 0.5, py = y + 0.5, clip = holeCover(geo, px, py)
      if (clip <= 0) continue
      const j = (y * out.width + x) * 4
      const dist = boxDistance(px, py, cx, cy, lw / 2, lh / 2, 0)
      const col = gradient(LEAF_STOPS, (px - lx) / lw)
      blendPixel(d, j, col[0], col[1], col[2], band(dist, -Infinity, 0) * clip)
      blendPixel(d, j, 0, 0, 0, band(dist, -line / 2, line / 2) * clip)
      // 벽에 진 그림자
      const sd = boxDistance(px, py, lx + lw + shadowW / 2, cy, shadowW / 2, lh / 2, 0)
      blendPixel(d, j, 0, 0, 0, band(sd, -Infinity, 0) * 0.55 * clip)
    }
  }
}

/** 경첩 축 마디를 그린다(문 뒷면과 함께). */
export function drawKnuckle(out: Pixels, geo: BallGeometry, view: DoorView): void {
  const K = unit(geo), rect = knuckleRect(geo, view), line = HINGE_LINE * K
  const [lx, ly, lw, lh] = rect, cx = lx + lw / 2, cy = ly + lh / 2, r = lw / 2
  const [x0, y0, x1, y1] = knuckleBounds(geo, view, out.width, out.height)
  const d = out.data
  for (let y = y0; y < y1; y++) {
    for (let x = x0; x < x1; x++) {
      const px = x + 0.5, py = y + 0.5, clip = holeCover(geo, px, py)
      if (clip <= 0) continue
      const j = (y * out.width + x) * 4
      const dist = boxDistance(px, py, cx, cy, lw / 2, lh / 2, r)
      const col = gradient(KNUCKLE_STOPS, (px - lx) / lw)
      blendPixel(d, j, col[0], col[1], col[2], band(dist, -Infinity, 0) * clip)
      blendPixel(d, j, 0, 0, 0, band(dist, -line / 2, line / 2) * clip)
    }
  }
}

// ---- 문 전체 그리기 ----

let scratch = new Uint8ClampedArray(0)

/** 캔버스의 box 범위를 읽어 paint 로 픽셀을 더 칠한 뒤 되돌려 놓는다. paint 에는 그 범위 기준으로 옮긴 공 자리를 넘긴다. */
function paintRegion(ctx: CanvasRenderingContext2D, geo: BallGeometry, box: Box, paint: (px: Pixels, g: BallGeometry) => void) {
  const [x0, y0, x1, y1] = box, w = x1 - x0, h = y1 - y0
  if (w <= 0 || h <= 0) return
  const img = ctx.getImageData(x0, y0, w, h)
  paint({ width: w, height: h, data: img.data }, { ...geo, OX: geo.OX - x0, OY: geo.OY - y0 })
  ctx.putImageData(img, x0, y0)
}

function drawFrontOnto(ctx: CanvasRenderingContext2D, geo: BallGeometry, view: DoorView, bits: SymbolBits) {
  const box = frontBounds(geo, view, ctx.canvas.width, ctx.canvas.height)
  paintRegion(ctx, geo, box, (region, g) => {
    const n = region.width * region.height * 4
    if (scratch.length < n) scratch = new Uint8ClampedArray(n)
    const front: Pixels = { width: region.width, height: region.height, data: scratch.subarray(0, n) }
    front.data.fill(0)
    drawFront(front, g, view, bits)
    blendOver(region, front)
  })
}

/**
 * 문 평면 위 반지름 r1 ~ r0 고리(r1 이 0 이면 원판)의 경로. 원근을 그대로 따라 꼭짓점을 옮긴다.
 * 안쪽 원은 반대 방향으로 돌려 그냥 fill 해도 가운데가 비게 한다.
 */
function ring(ctx: CanvasRenderingContext2D, geo: BallGeometry, r0: number, r1: number, z: number, view: DoorView) {
  ctx.beginPath()
  for (const [r, dir] of r1 > 0 ? [[r0, 1], [r1, -1]] : [[r0, 1]]) {
    for (let k = 0; k <= OUTLINE_N; k++) {
      const a = (dir * k / OUTLINE_N) * Math.PI * 2, p = project(geo, r * Math.cos(a), r * Math.sin(a), z, view)
      if (k) ctx.lineTo(p[0], p[1])
      else ctx.moveTo(p[0], p[1])
    }
    ctx.closePath()
  }
}

/**
 * 뒷면 금속판: 가운데가 밝은 원판에 두 겹 안쪽 테두리. 판 윤곽과 테두리는 원근을 따라 옮긴 꼭짓점으로 그리고
 * 판 안의 그라데이션만 문 평면에 붙인 변환으로 칠한다(경로를 먼저 만들고 변환은 칠할 때만 건다).
 * 그래야 판이 몸통 윤곽과 딱 맞아 뚜껑 가장자리가 두꺼워 보이지 않는다.
 */
function drawBackPlate(ctx: CanvasRenderingContext2D, geo: BallGeometry, r: number, z: number, view: DoorView) {
  const K = unit(geo)
  const b0 = project(geo, 0, 0, z, view), bx = project(geo, 1, 0, z, view), by = project(geo, 0, 1, z, view)
  ring(ctx, geo, r, 0, z, view)
  ctx.save()
  ctx.setTransform(bx[0] - b0[0], bx[1] - b0[1], by[0] - b0[0], by[1] - b0[1], b0[0], b0[1])
  const bg = ctx.createRadialGradient(r * 0.2, -r * 0.1, 0, 0, 0, r)
  bg.addColorStop(0, '#3a3a4c')
  bg.addColorStop(0.55, '#1a1a26')
  bg.addColorStop(1, '#08080e')
  ctx.fillStyle = bg
  ctx.fill()
  ctx.restore()
  ring(ctx, geo, r - 0.1 * K, r - 3.1 * K, z, view)
  ctx.fillStyle = '#111'
  ctx.fill()
  ring(ctx, geo, r - 3.2 * K, r - 5.2 * K, z, view)
  ctx.fillStyle = '#55556a'
  ctx.fill()
}

/**
 * 문을 phi 각도로 그린다(캔버스 전체를 지우고 다시 그림). ctx 는 변환 없는(단위 변환) 캔버스여야 하고
 * geo 는 그 캔버스 픽셀 기준이다. 층은 먼 것부터 그리고 경첩은 구멍 원 안으로 자른다.
 * 앞면·경첩은 픽셀을 읽어 겹쳐 그리므로 컨텍스트는 willReadFrequently 로 만들면 좋다.
 */
export function drawDoor(ctx: CanvasRenderingContext2D, geo: BallGeometry, phi: number, bits: SymbolBits): void {
  const { width, height } = ctx.canvas
  ctx.clearRect(0, 0, width, height)
  const view = doorView(phi), turn = turnOf(phi)
  if (phi !== 0) paintRegion(ctx, geo, wallLeafBounds(geo, width, height), drawWallLeaf)
  for (const layer of layerOrder(geo, view)) {
    if (layer.kind === 'front') {
      drawFrontOnto(ctx, geo, view, bits)
      continue
    }
    ring(ctx, geo, layer.r, 0, layer.z, view)
    // 빛을 등지며 돌아갈수록 몸통 옆면이 조금 어두워진다
    const dim = layer.kind === 'back' ? 1 : 1 - 0.25 * turn
    const [r, g, b] = layer.color
    ctx.fillStyle = `rgb(${(r * dim) | 0},${(g * dim) | 0},${(b * dim) | 0})`
    ctx.fill()
    if (layer.kind === 'back') {
      drawBackPlate(ctx, geo, layer.r, layer.z, view)
      if (phi !== 0) {
        paintRegion(ctx, geo, knuckleBounds(geo, view, width, height), (px, g2) => drawKnuckle(px, g2, view))
      }
    }
  }
}
