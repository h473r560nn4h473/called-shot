import { drawDoor } from '@/lib/ball/door'
import {
  ballGeometry,
  drawCap,
  makeSymbolBits,
  rasterizeSymbol,
  strokeSymbol,
  symbolSize,
  toSymbolBits,
  type SymbolBits,
} from '@/lib/ball/sphere'
import { localMatrix } from '@/lib/ball/trackball'
import type { BallFrame, BallPose } from '@/components/oracleBall/ballMotion'

/** 크기 계산의 기준이 되는 공 지름(휴대폰 화면). 다른 크기는 이 비율로 늘린다. */
export const BASE_SIZE = 238

/**
 * 공 위에 겹친 캔버스 자리(화면 px 단위이고 공 왼쪽 위 기준). 열린 문이 공 밖 왼쪽으로 나가므로 공보다 넓다.
 * 지름 238px 공에서 왼쪽 76px·위 32px 밖에서 시작하는 389×303px 이고 다른 크기는 같은 비율이다.
 */
export function canvasBox(size: number) {
  const s = size / BASE_SIZE
  return { left: -76 * s, top: -32 * s, width: 389 * s, height: 303 * s }
}

const symbols = new Map<number, SymbolBits>()

/** 무한 기호 그림. 캔버스로 그려 읽되 캔버스를 쓸 수 없으면(빈 그림이 오면) 직접 찍는다. 크기마다 한 번만 만든다. */
function symbolFor(size: number): SymbolBits {
  const cached = symbols.get(size)
  if (cached) return cached
  let bits: SymbolBits | null = null
  try {
    bits = toSymbolBits(makeSymbolBits(size, (g) => strokeSymbol(g, size)), size)
  }
  catch {
    bits = null
  }
  // 잉크가 하나도 없으면 범위의 오른쪽 끝이 왼쪽 끝보다 앞에 온다
  if (!bits || bits.box[2] < bits.box[0]) bits = toSymbolBits(rasterizeSymbol(size), size)
  symbols.set(size, bits)
  return bits
}

/** 화면에 붙지 않은 같은 크기의 캔버스. 흐려지는 전환의 앞뒤 그림을 한 번씩 그려 둔다. */
function layer(width: number, height: number) {
  const c = document.createElement('canvas')
  c.width = width
  c.height = height
  return { canvas: c, ctx: c.getContext('2d', { willReadFrequently: true }) }
}

/**
 * 캔버스 해상도를 화면 배율(최대 2배)에 맞추고 한 프레임을 그리는 함수를 돌려준다.
 * 2D 컨텍스트를 얻지 못하면 null(공 몸통·구멍은 CSS 라 그대로 보인다).
 * 문 그리기는 픽셀을 읽어 겹치므로 willReadFrequently 로 만들고 변환은 걸지 않는다.
 * 흐려지는 전환(frame.fade)은 앞뒤 자세를 따로 한 번씩 그려 두고 프레임마다 두 그림을 비율대로 섞기만 한다.
 */
export function createPainter(canvas: HTMLCanvasElement, size: number): ((frame: BallFrame) => void) | null {
  const dpr = Math.min(2, window.devicePixelRatio || 1), box = canvasBox(size)
  canvas.width = Math.round(box.width * dpr)
  canvas.height = Math.round(box.height * dpr)
  const ctx = canvas.getContext('2d', { willReadFrequently: true })
  if (!ctx) return null

  const R = (size / 2) * dpr, OX = (size / 2 - box.left) * dpr, OY = (size / 2 - box.top) * dpr
  const geo = ballGeometry(R, OX, OY), bits = symbolFor(symbolSize(R))
  // 닫힌 공의 흰 칠은 공을 감싸는 정사각형만 새로 그려 그 자리에 놓는다
  const x0 = Math.floor(OX - R), y0 = Math.floor(OY - R)
  const cap = ctx.createImageData(Math.ceil(OX + R) - x0, Math.ceil(OY + R) - y0)
  const capGeo = ballGeometry(R, OX - x0, OY - y0)

  function drawPose(target: CanvasRenderingContext2D, pose: BallPose) {
    if (pose.phi !== null) {
      drawDoor(target, geo, pose.phi, bits)
      return
    }
    drawCap(cap, localMatrix(pose.q), capGeo, bits)
    target.clearRect(0, 0, target.canvas.width, target.canvas.height)
    target.putImageData(cap, x0, y0)
  }

  // 전환의 앞(from)·뒤(to) 그림. 처음 전환할 때 만들고 같은 전환 동안은 다시 그리지 않는다.
  let layers: { from: ReturnType<typeof layer>; to: ReturnType<typeof layer> } | null = null
  let fadeOf: BallPose | null = null

  return (frame) => {
    const fade = frame.fade
    if (!fade) {
      fadeOf = null
      drawPose(ctx, frame)
      return
    }
    layers ??= { from: layer(canvas.width, canvas.height), to: layer(canvas.width, canvas.height) }
    const { from, to } = layers
    if (!from.ctx || !to.ctx) {
      drawPose(ctx, frame)
      return
    }
    if (fadeOf !== fade.from) {
      fadeOf = fade.from
      drawPose(from.ctx, fade.from)
      drawPose(to.ctx, frame)
    }
    // 'lighter' 로 더하면 (1-k)·앞 + k·뒤 가 되어서 두 그림이 겹친 곳도 진해지거나 비치지 않는다
    ctx.clearRect(0, 0, canvas.width, canvas.height)
    ctx.globalAlpha = 1 - fade.k
    ctx.drawImage(from.canvas, 0, 0)
    ctx.globalCompositeOperation = 'lighter'
    ctx.globalAlpha = fade.k
    ctx.drawImage(to.canvas, 0, 0)
    ctx.globalCompositeOperation = 'source-over'
    ctx.globalAlpha = 1
  }
}
