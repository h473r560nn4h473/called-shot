import type { Pixels } from '@/lib/ball/sphere'

type Pt = [number, number]
type Matrix = [number, number, number, number, number, number]
type Rgba = [number, number, number, number]

const IDENTITY: Matrix = [1, 0, 0, 1, 0, 0]

function parseColor(style: unknown): Rgba {
  if (typeof style !== 'string') return [128, 128, 128, 1]
  const hex = /^#([0-9a-f]{6})$/i.exec(style)
  if (hex) {
    const n = parseInt(hex[1], 16)
    return [(n >> 16) & 255, (n >> 8) & 255, n & 255, 1]
  }
  const fn = /^rgba?\(([^)]+)\)$/.exec(style)
  if (fn) {
    const v = fn[1].split(',').map(Number)
    return [v[0], v[1], v[2], v.length > 3 ? v[3] : 1]
  }
  return [128, 128, 128, 1]
}

/**
 * 시험용 가짜 2D 컨텍스트. 그리기 함수가 쓰는 만큼만 흉내 내어 Pixels 에 직접 칠한다.
 * 모서리를 부드럽게 하지 않고 픽셀 가운데가 도형 안이면 칠한다. 그라데이션은 회색 한 가지로 본다.
 */
export function createPixelsContext(width: number, height: number): { ctx: CanvasRenderingContext2D; pixels: Pixels } {
  const pixels: Pixels = { width, height, data: new Uint8ClampedArray(width * height * 4) }
  let subpaths: Pt[][] = []
  let current: Pt[] | null = null
  let tf: Matrix = IDENTITY
  const stack: { tf: Matrix; fillStyle: unknown; strokeStyle: unknown; lineWidth: number }[] = []

  const apply = (x: number, y: number): Pt => [tf[0] * x + tf[2] * y + tf[4], tf[1] * x + tf[3] * y + tf[5]]

  function paint(x: number, y: number, c: Rgba) {
    if (x < 0 || y < 0 || x >= width || y >= height) return
    const i = (y * width + x) * 4, d = pixels.data
    const sa = c[3], da = d[i + 3] / 255, oa = sa + da * (1 - sa)
    if (oa <= 0) return
    for (let k = 0; k < 3; k++) d[i + k] = (c[k] * sa + d[i + k] * da * (1 - sa)) / oa
    d[i + 3] = oa * 255
  }

  function bounds(points: Pt[], pad: number) {
    let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity
    for (const [x, y] of points) {
      x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y)
    }
    return [Math.max(0, Math.floor(x0 - pad)), Math.max(0, Math.floor(y0 - pad)),
      Math.min(width, Math.ceil(x1 + pad)), Math.min(height, Math.ceil(y1 + pad))]
  }

  function winding(px: number, py: number, polys: Pt[][]) {
    let w = 0
    for (const poly of polys) {
      for (let k = 0; k < poly.length; k++) {
        const [ax, ay] = poly[k], [bx, by] = poly[(k + 1) % poly.length]
        const cross = (bx - ax) * (py - ay) - (px - ax) * (by - ay)
        if (ay <= py && by > py && cross > 0) w++
        else if (ay > py && by <= py && cross < 0) w--
      }
    }
    return w
  }

  function segDist(px: number, py: number, a: Pt, b: Pt) {
    const dx = b[0] - a[0], dy = b[1] - a[1], l2 = dx * dx + dy * dy
    const t = l2 ? Math.max(0, Math.min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / l2)) : 0
    return Math.hypot(px - a[0] - t * dx, py - a[1] - t * dy)
  }

  const ctx = {
    canvas: { width, height },
    fillStyle: '#000' as unknown,
    strokeStyle: '#000' as unknown,
    lineWidth: 1,
    save() { stack.push({ tf, fillStyle: ctx.fillStyle, strokeStyle: ctx.strokeStyle, lineWidth: ctx.lineWidth }) },
    restore() {
      const s = stack.pop()
      if (s) { tf = s.tf; ctx.fillStyle = s.fillStyle; ctx.strokeStyle = s.strokeStyle; ctx.lineWidth = s.lineWidth }
    },
    setTransform(a: number, b: number, c: number, d: number, e: number, f: number) { tf = [a, b, c, d, e, f] },
    resetTransform() { tf = IDENTITY },
    beginPath() { subpaths = []; current = null },
    moveTo(x: number, y: number) { current = [apply(x, y)]; subpaths.push(current) },
    lineTo(x: number, y: number) {
      if (!current) ctx.moveTo(x, y)
      else current.push(apply(x, y))
    },
    closePath() { if (current && current.length) current = [current[0]]; if (current) subpaths.push(current) },
    arc(cx: number, cy: number, r: number, a0: number, a1: number) {
      const n = 72
      for (let k = 0; k <= n; k++) {
        const a = a0 + ((a1 - a0) * k) / n
        ctx.lineTo(cx + r * Math.cos(a), cy + r * Math.sin(a))
      }
    },
    fill() {
      const polys = subpaths.filter((p) => p.length > 2)
      if (!polys.length) return
      const color = parseColor(ctx.fillStyle)
      const [x0, y0, x1, y1] = bounds(polys.flat(), 1)
      for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) if (winding(x + 0.5, y + 0.5, polys) !== 0) paint(x, y, color)
    },
    stroke() {
      const lines = subpaths.filter((p) => p.length > 1)
      if (!lines.length) return
      const color = parseColor(ctx.strokeStyle)
      const scale = Math.sqrt(Math.abs(tf[0] * tf[3] - tf[1] * tf[2]))
      const half = (ctx.lineWidth * scale) / 2
      const [x0, y0, x1, y1] = bounds(lines.flat(), half + 1)
      for (let y = y0; y < y1; y++) {
        for (let x = x0; x < x1; x++) {
          let hit = false
          for (const line of lines) {
            for (let k = 0; k + 1 < line.length && !hit; k++) hit = segDist(x + 0.5, y + 0.5, line[k], line[k + 1]) <= half
            if (hit) break
          }
          if (hit) paint(x, y, color)
        }
      }
    },
    clearRect(x: number, y: number, w: number, h: number) {
      for (let yy = Math.max(0, y); yy < Math.min(height, y + h); yy++) {
        pixels.data.fill(0, (yy * width + Math.max(0, x)) * 4, (yy * width + Math.min(width, x + w)) * 4)
      }
    },
    createLinearGradient() { return { addColorStop() {} } },
    createRadialGradient() { return { addColorStop() {} } },
    getImageData(x: number, y: number, w: number, h: number) {
      const data = new Uint8ClampedArray(w * h * 4)
      for (let yy = 0; yy < h; yy++) {
        for (let xx = 0; xx < w; xx++) {
          const sx = x + xx, sy = y + yy
          if (sx < 0 || sy < 0 || sx >= width || sy >= height) continue
          data.set(pixels.data.subarray((sy * width + sx) * 4, (sy * width + sx) * 4 + 4), (yy * w + xx) * 4)
        }
      }
      return { width: w, height: h, data }
    },
    putImageData(img: Pixels, x: number, y: number) {
      for (let yy = 0; yy < img.height; yy++) {
        for (let xx = 0; xx < img.width; xx++) {
          const sx = x + xx, sy = y + yy
          if (sx < 0 || sy < 0 || sx >= width || sy >= height) continue
          pixels.data.set(img.data.subarray((yy * img.width + xx) * 4, (yy * img.width + xx) * 4 + 4), (sy * width + sx) * 4)
        }
      }
    },
  }
  return { ctx: ctx as unknown as CanvasRenderingContext2D, pixels }
}
