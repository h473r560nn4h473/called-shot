/** 픽셀 묶음(ImageData 와 같은 모양으로 RGBA 네 칸씩 왼쪽 위부터 한 줄씩). */
export type Pixels = { width: number; height: number; data: Uint8ClampedArray }

/**
 * 공의 크기와 자리(모두 캔버스 픽셀).
 * R 은 공 반지름이고 OX·OY 는 픽셀 묶음 안에서 공 중심이며 capCos 는 흰 칠 가장자리의 각도(코사인).
 */
export type BallGeometry = { R: number; OX: number; OY: number; capCos: number }

/** 무한 기호 그림. data 는 size×size RGBA 이고 잉크 농도는 알파 칸에 있다. box 는 잉크가 있는 범위. */
export type SymbolBits = { size: number; data: Uint8ClampedArray; box: [number, number, number, number] }

/** 흰 칠을 정면에서 본 반지름 ÷ 공 반지름. */
export const CAP_RATIO = 63 / 130
/** 흰 칠 가장자리의 각도(공 중심에서 정면 축과 이루는 각의 코사인). */
export const CAP_COS = 113.7 / 130
/** 흰 칠 가장자리를 부드럽게 흐리는 폭(코사인 값 차이이며 각도로 약 1.2%). */
const CAP_SOFT = 0.012
/** 공 윤곽을 부드럽게 흐리는 폭(반지름 비). */
const RIM_SOFT = 0.01

/** 빛이 오는 방향(왼쪽 위 앞). 길이 1로 맞춘다. */
export const LIGHT: readonly [number, number, number] = (() => {
  const v = [-0.45, -0.6, 0.66], l = Math.hypot(v[0], v[1], v[2])
  return [v[0] / l, v[1] / l, v[2] / l] as const
})()

/** 무한 기호 모양(92×92 칸 기준 SVG 경로). */
export const SYMBOL_PATH = 'M46 46c-7-9-12-13-19-13a13 13 0 0 0 0 26c7 0 12-4 19-13s12-13 19-13a13 13 0 0 1 0 26c-7 0-12-4-19-13z'
/** 기호 경로의 기준 칸 크기와 선 굵기. */
const SYMBOL_BOX = 92
const SYMBOL_LINE = 6

export function ballGeometry(R: number, OX: number, OY: number): BallGeometry {
  return { R, OX, OY, capCos: CAP_COS }
}

/** 공 반지름 R 에 맞는 기호 그림 크기(흰 칠 지름). */
export function symbolSize(R: number): number {
  return Math.round(R * CAP_RATIO * 2)
}

/**
 * size×size 캔버스에 draw 로 기호를 그려 픽셀을 읽어 온다.
 * 그릴 캔버스가 없으면(2D 컨텍스트를 못 얻으면) 잉크 없는 빈 그림을 돌려주니 그런 곳에서는 호출 쪽이 rasterizeSymbol 로 준비한다.
 */
export function makeSymbolBits(size: number, draw: (g: CanvasRenderingContext2D) => void): Uint8ClampedArray {
  const c = document.createElement('canvas')
  c.width = c.height = size
  const g = c.getContext('2d')
  if (!g) return new Uint8ClampedArray(size * size * 4)
  draw(g)
  return g.getImageData(0, 0, size, size).data
}

/** makeSymbolBits 에 넘기는 그리기: 무한 기호를 검은 선으로 긋는다. */
export function strokeSymbol(g: CanvasRenderingContext2D, size: number): void {
  g.scale(size / SYMBOL_BOX, size / SYMBOL_BOX)
  g.lineWidth = SYMBOL_LINE
  g.strokeStyle = '#000'
  g.stroke(new Path2D(SYMBOL_PATH))
}

type Pt = [number, number]

function cubic(out: Pt[], p0: Pt, p1: Pt, p2: Pt, p3: Pt) {
  for (let k = 1; k <= 24; k++) {
    const t = k / 24, u = 1 - t
    out.push([
      u * u * u * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t * t * t * p3[0],
      u * u * u * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t * t * t * p3[1],
    ])
  }
}

function halfCircle(out: Pt[], cx: number, cy: number, r: number, from: number, to: number) {
  for (let k = 1; k <= 32; k++) {
    const a = from + ((to - from) * k) / 32
    out.push([cx + r * Math.cos(a), cy + r * Math.sin(a)])
  }
}

/** SYMBOL_PATH 를 꺾은선으로 펼친 것(92 칸 기준). 곡선 조각과 반원을 경로 순서대로 잇는다. */
const SYMBOL_LINE_POINTS: Pt[] = (() => {
  const p: Pt[] = [[46, 46]]
  cubic(p, [46, 46], [39, 37], [34, 33], [27, 33])
  halfCircle(p, 27, 46, 13, -Math.PI / 2, -1.5 * Math.PI)
  cubic(p, [27, 59], [34, 59], [39, 55], [46, 46])
  cubic(p, [46, 46], [53, 37], [58, 33], [65, 33])
  halfCircle(p, 65, 46, 13, -Math.PI / 2, Math.PI / 2)
  cubic(p, [65, 59], [58, 59], [53, 55], [46, 46])
  return p
})()

/**
 * 캔버스 없이 무한 기호를 size×size RGBA 로 찍는다(strokeSymbol 과 같은 모양·굵기).
 * 픽셀 가운데에서 선까지의 거리로 잉크 농도를 정해 가장자리를 부드럽게 한다.
 */
export function rasterizeSymbol(size: number): Uint8ClampedArray {
  const data = new Uint8ClampedArray(size * size * 4)
  const scale = size / SYMBOL_BOX, half = (SYMBOL_LINE * scale) / 2
  const pts = SYMBOL_LINE_POINTS.map(([x, y]): Pt => [x * scale, y * scale])
  // 선에서 먼 줄·칸은 볼 것 없이 비워 둔다
  const reach = half + 1
  const x0 = Math.max(0, Math.floor(Math.min(...pts.map((p) => p[0])) - reach)), x1 = Math.min(size, Math.ceil(Math.max(...pts.map((p) => p[0])) + reach))
  const y0 = Math.max(0, Math.floor(Math.min(...pts.map((p) => p[1])) - reach)), y1 = Math.min(size, Math.ceil(Math.max(...pts.map((p) => p[1])) + reach))
  for (let y = y0; y < y1; y++) {
    for (let x = x0; x < x1; x++) {
      const px = x + 0.5, py = y + 0.5
      let d = Infinity
      for (let k = 0; k + 1 < pts.length; k++) {
        const a = pts[k], b = pts[k + 1], dx = b[0] - a[0], dy = b[1] - a[1], l2 = dx * dx + dy * dy
        const t = l2 ? Math.max(0, Math.min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / l2)) : 0
        const e = Math.hypot(px - a[0] - t * dx, py - a[1] - t * dy)
        if (e < d) d = e
      }
      const cov = Math.max(0, Math.min(1, half + 0.5 - d))
      data[(y * size + x) * 4 + 3] = 255 * cov
    }
  }
  return data
}

/** 기호 픽셀에 잉크가 있는 범위를 미리 찾아 둔다(이웃 네 칸을 읽을 수 있게 한 칸 여유). */
export function toSymbolBits(data: Uint8ClampedArray, size: number): SymbolBits {
  const b = [size, size, -1, -1]
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      if (!data[(y * size + x) * 4 + 3]) continue
      if (x < b[0]) b[0] = x
      if (y < b[1]) b[1] = y
      if (x > b[2]) b[2] = x
      if (y > b[3]) b[3] = y
    }
  }
  return {
    size,
    data,
    box: [Math.max(0, b[0] - 1), Math.max(0, b[1] - 1), Math.min(size - 2, b[2]), Math.min(size - 2, b[3])],
  }
}

/** 기호 그림에서 x·y 자리의 잉크 농도(0~1). 이웃 네 칸을 섞어 움직일 때 픽셀 단위로 튀지 않게 한다. */
export function inkAt(bits: SymbolBits, x: number, y: number): number {
  const fx = x - 0.5, fy = y - 0.5
  const ix = Math.floor(fx), iy = Math.floor(fy), box = bits.box
  if (ix < box[0] || iy < box[1] || ix > box[2] || iy > box[3]) return 0
  const d = bits.data, ax = fx - ix, ay = fy - iy
  const i = (iy * bits.size + ix) * 4 + 3, j = i + bits.size * 4
  return ((d[i] * (1 - ax) + d[i + 4] * ax) * (1 - ay) + (d[j] * (1 - ax) + d[j + 4] * ax) * ay) / 255
}

/** 표면 법선 nx·ny·nz 의 밝기. 빛 쪽일수록 밝고 너무 어둡거나 밝지 않게 자른다. */
export function shade(nx: number, ny: number, nz: number): number {
  const sh = 0.55 + 0.6 * (nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2])
  return sh < 0.1 ? 0.1 : sh > 1.04 ? 1.04 : sh
}

/** 흰 칠 한 픽셀을 칠한다. ink 는 기호 잉크 농도이고 sh 는 밝기이며 cov 는 덮는 정도(0~1). */
export function paintCap(d: Uint8ClampedArray, i: number, ink: number, sh: number, cov: number): void {
  d[i] = (246 - 229 * ink) * sh
  d[i + 1] = (243 - 226 * ink) * sh
  d[i + 2] = (233 - 216 * ink) * sh
  d[i + 3] = 255 * cov
}

/**
 * 흰 칠이 있는 공 표면을 픽셀마다 그린다.
 * m 은 localMatrix 가 돌려준 행렬(화면 방향 → 공 위 좌표이며 행 우선 3×3).
 * 공이 차지하는 정사각형 안의 픽셀은 모두 새로 쓴다(흰 칠이 아닌 곳은 투명). 그 밖은 건드리지 않는다.
 */
export function drawCap(out: Pixels, m: number[], geo: BallGeometry, bits: SymbolBits): void {
  const { R, OX, OY, capCos } = geo, d = out.data, capR = R * CAP_RATIO
  const x0 = Math.max(0, Math.floor(OX - R)), x1 = Math.min(out.width, Math.ceil(OX + R))
  const y0 = Math.max(0, Math.floor(OY - R)), y1 = Math.min(out.height, Math.ceil(OY + R))
  for (let y = y0; y < y1; y++) {
    const ny = (y + 0.5 - OY) / R
    for (let x = x0; x < x1; x++) {
      const i = (y * out.width + x) * 4, nx = (x + 0.5 - OX) / R, r2 = nx * nx + ny * ny
      d[i] = d[i + 1] = d[i + 2] = d[i + 3] = 0
      if (r2 >= 1) continue
      const nz = Math.sqrt(1 - r2), pz = m[6] * nx + m[7] * ny + m[8] * nz
      let cov = (pz - capCos) / CAP_SOFT
      if (cov <= 0) continue
      if (cov > 1) cov = 1
      const rim = (1 - Math.sqrt(r2)) / RIM_SOFT
      if (rim < 1) cov *= rim
      const px = m[0] * nx + m[1] * ny + m[2] * nz, py = m[3] * nx + m[4] * ny + m[5] * nz
      paintCap(d, i, inkAt(bits, capR + px * R, capR + py * R), shade(nx, ny, nz), cov)
    }
  }
}

/** src 를 dst 의 x0·y0 자리에 겹쳐 그린다(캔버스 기본 겹치기와 같은 식). */
export function blendOver(dst: Pixels, src: Pixels, x0 = 0, y0 = 0): void {
  const s = src.data, d = dst.data
  for (let y = 0; y < src.height; y++) {
    const ty = y + y0
    if (ty < 0 || ty >= dst.height) continue
    for (let x = 0; x < src.width; x++) {
      const tx = x + x0
      if (tx < 0 || tx >= dst.width) continue
      const i = (y * src.width + x) * 4, sa = s[i + 3]
      if (sa === 0) continue
      const j = (ty * dst.width + tx) * 4
      if (sa === 255) {
        d[j] = s[i]; d[j + 1] = s[i + 1]; d[j + 2] = s[i + 2]; d[j + 3] = 255
        continue
      }
      blendPixel(d, j, s[i], s[i + 1], s[i + 2], sa / 255)
    }
  }
}

/** 한 픽셀 위에 색 r·g·b 를 불투명도 a(0~1)로 겹친다. */
export function blendPixel(d: Uint8ClampedArray, j: number, r: number, g: number, b: number, a: number): void {
  if (a <= 0) return
  const da = d[j + 3] / 255, keep = da * (1 - a), oa = a + keep
  d[j] = (r * a + d[j] * keep) / oa
  d[j + 1] = (g * a + d[j + 1] * keep) / oa
  d[j + 2] = (b * a + d[j + 2] * keep) / oa
  d[j + 3] = oa * 255
}
