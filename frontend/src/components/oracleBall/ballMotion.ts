import { CLOSE_CURVE, CLOSE_MS, OPEN_CURVE, OPEN_MS, OPEN_PHI } from '@/lib/ball/door'
import {
  COAST_STOP,
  INERTIA,
  REST_Q,
  SETTLE_MS,
  TURNS_TO_OPEN,
  rollBy,
  settleEase,
  slerp,
  slerpToIdentity,
  type Quat,
} from '@/lib/ball/trackball'
import { bezier } from '@/lib/ease'

/** 이 거리(px) 이하로만 움직이고 떼면 그냥 누른 것으로 본다(굴리지 않고 꿈틀). */
export const TAP_PX = 8
/** 키보드로 굴릴 때 프레임마다 끄는 양(px). */
const AUTO_STEP: [number, number] = [16, 4]
/** 끄는 속도를 잴 때의 한 프레임 길이(ms)와 너무 짧은 간격으로 속도가 튀지 않게 둔 최소 간격. */
const FRAME_MS = 16
const MIN_GAP_MS = 8
/** 움직임 줄이기에서 문을 여닫을 때 흐려졌다 나타나는 전환 길이(ms). */
export const FADE_MS = 300

/** 공의 한 자세. phi 가 null 이면 문 없이 공 표면(흰 칠)을 그리고 숫자면 그 각도의 문을 그린다. */
export type BallPose = { q: Quat; phi: number | null }

/**
 * 한 프레임에 그릴 것. fade 가 있으면 from 자세의 그림에서 이 자세(q·phi)의 그림으로 k(0~1)만큼 섞어 그린다.
 * 같은 전환 동안 from 은 같은 객체로 온다.
 */
export type BallFrame = BallPose & { progress: number; fade: { from: BallPose; k: number } | null }

/** 흐려졌다 나타나는 전환의 섞는 비율: 처음과 끝을 부드럽게. */
function fadeEase(k: number): number {
  return k * k * (3 - 2 * k)
}

/** 문 뒤 구멍을 얼마나 보일지(0~1). 문이 그려질 때만 보이고 전환 중에는 함께 흐려졌다 나타난다. */
export function holeOpacity(frame: BallFrame): number {
  const to = frame.phi === null ? 0 : 1
  if (!frame.fade) return to
  const from = frame.fade.from.phi === null ? 0 : 1
  return from + (to - from) * frame.fade.k
}

export type BallMotionHooks = {
  /** 공 반지름(화면 px). 끈 거리를 회전각으로 바꿀 때 쓴다. */
  radius(): number
  paint(frame: BallFrame): void
  /** 진행 고리를 보이거나 감춘다. */
  ring(show: boolean): void
  /** 끄는 중인지(커서·글자 선택 막기). */
  dragging(on: boolean): void
  nudge(): void
  /**
   * 움직임 줄이기인지. 그러면 두 바퀴를 채워도 정면으로 돌아가지 않고 문은 젖히지 않고
   * 짧게(FADE_MS) 흐려졌다 나타나는 전환으로 열고 닫는다. 닫힌 뒤 쉬는 자세로 돌아가는 것도 같은 전환에 담는다.
   */
  calm(): boolean
  /**
   * 기준 위치가 없을 때처럼 두 바퀴를 기다리지 않고 여는지. 그러면 누르기가 끌기로 치는 순간(TAP_PX 넘게 움직임)이나
   * 키보드로 굴리는 순간 굴리기를 멈추고 정면으로 돌아오며 진행 고리는 보이지 않는다.
   */
  quick(): boolean
  rolled(): void
  opened(): void
  /** 문이 다 닫혔을 때(쉬는 자세로 돌아가기 전). 이때부터 문 뒤 구멍은 보이지 않는다. */
  doorClosed(): void
  /** 문이 다 닫히고 공이 쉬는 자세로 돌아왔을 때. */
  closed(): void
}

type Motion = 'none' | 'coast' | 'auto' | 'settle' | 'opening' | 'closing' | 'rest' | 'fade'
type Drag = { id: number; x: number; y: number; t: number; moved: number }

const FRONT: Quat = [1, 0, 0, 0]

/**
 * 공 굴리기·관성·정면 복귀·문 여닫기의 움직임. 화면 그리기는 hooks 에 맡기고
 * 입력이 아무리 자주 와도 그리기는 requestAnimationFrame 한 번으로 모은다.
 * 공은 흰 칠이 왼쪽 위로 비껴 보이는 쉬는 자세(REST_Q)에서 시작하고 문이 닫히면 그 자세로 천천히 돌아간다.
 */
export function createBallMotion(hooks: BallMotionHooks) {
  let q: Quat = REST_Q
  let total = 0
  let speed: [number, number] = [0, 0]
  let motion: Motion = 'none'
  let t0: number | null = null
  let settleFrom: Quat = FRONT
  let phi: number | null = null
  let doorFrom = 0
  // 흐려졌다 나타나는 전환의 처음 자세와 끝나면 알릴 것
  let fadeFrom: BallPose | null = null
  let fadeEnd: 'opened' | 'closed' = 'opened'
  let drag: Drag | null = null
  let frame: ReturnType<typeof requestAnimationFrame> = 0

  function schedule() {
    if (!frame) frame = requestAnimationFrame(tick)
  }

  /** 정면 복귀나 문 움직임·쉬는 자세로 돌아가는 중·흐려지는 전환 중 또는 문이 보이는 동안은 굴릴 수 없다. */
  function locked() {
    return phi !== null || motion === 'settle' || motion === 'opening' || motion === 'closing' || motion === 'rest' || motion === 'fade'
  }

  function endDrag() {
    if (!drag) return
    drag = null
    hooks.dragging(false)
  }

  function roll(dx: number, dy: number) {
    const r = rollBy(q, dx, dy, hooks.radius())
    if (!r.angle) return
    q = r.q
    total += r.angle
    schedule()
    // 바로 여는 때는 끌기로 칠 만큼 움직였거나 키보드로 굴릴 때 연다(손가락이 조금 흔들린 누르기는 꿈틀만 한다)
    if (total >= TURNS_TO_OPEN || (hooks.quick() && (!drag || drag.moved > TAP_PX))) finish()
  }

  // 두 바퀴를 채우면(바로 여는 때는 끌기를 시작하면) 손을 놓게 하고 흰 칠을 정면으로 되돌린다(움직임 줄이기면 돌리지 않고 다음 프레임에 알린다)
  function finish() {
    endDrag()
    motion = 'settle'
    t0 = null
    settleFrom = q
    schedule()
  }

  /** 굴린 양을 비우고 진행 고리를 조용히 감춘다. */
  function forget() {
    total = 0
    hooks.ring(false)
  }

  function progress(now: number, ms: number) {
    if (t0 === null) t0 = now
    return ms > 0 ? Math.min(1, (now - t0) / ms) : 1
  }

  /** 지금 그려진 자세에서 to 자세로 흐려지며 바꾼다. 자세는 바로 to 가 되고 그림만 섞는다. */
  function fadeTo(to: BallPose, end: 'opened' | 'closed') {
    fadeFrom = { q, phi }
    fadeEnd = end
    q = to.q
    phi = to.phi
    motion = 'fade'
    t0 = null
    schedule()
  }

  function tick(now: number) {
    frame = 0
    const after: (() => void)[] = []
    switch (motion) {
      case 'coast':
        speed = [speed[0] * INERTIA, speed[1] * INERTIA]
        if (Math.hypot(speed[0], speed[1]) < COAST_STOP) {
          motion = 'none'
          forget()
        }
        else roll(speed[0], speed[1])
        break
      case 'auto':
        roll(AUTO_STEP[0], AUTO_STEP[1])
        break
      case 'settle': {
        if (hooks.calm()) {
          motion = 'none'
          forget()
          after.push(hooks.rolled)
          break
        }
        const k = progress(now, SETTLE_MS)
        q = slerpToIdentity(settleFrom, settleEase(k))
        if (k >= 1) {
          q = FRONT
          motion = 'none'
          forget()
          after.push(hooks.rolled)
        }
        break
      }
      case 'opening': {
        const k = progress(now, OPEN_MS)
        // 끝에서 살짝 지나쳤다 돌아온다
        phi = doorFrom + (OPEN_PHI - doorFrom) * bezier(...OPEN_CURVE, k)
        if (k >= 1) {
          phi = OPEN_PHI
          motion = 'none'
          after.push(hooks.opened)
        }
        break
      }
      case 'closing': {
        const k = progress(now, CLOSE_MS)
        phi = doorFrom * (1 - bezier(...CLOSE_CURVE, k))
        if (k >= 1) {
          // 다 닫히면 문 대신 공 표면을 그리고 정면에서 쉬는 자세로 돌아간다
          phi = null
          forget()
          after.push(hooks.doorClosed)
          q = FRONT
          motion = 'rest'
          t0 = null
        }
        break
      }
      case 'rest': {
        const k = progress(now, SETTLE_MS)
        q = slerp(FRONT, REST_Q, settleEase(k))
        if (k >= 1) {
          q = REST_Q
          motion = 'none'
          after.push(hooks.closed)
        }
        break
      }
      case 'fade': {
        const k = progress(now, FADE_MS)
        if (k >= 1) {
          motion = 'none'
          fadeFrom = null
          if (fadeEnd === 'opened') after.push(hooks.opened)
          else {
            forget()
            after.push(hooks.doorClosed, hooks.closed)
          }
        }
        break
      }
      case 'none':
        break
    }
    const fade = motion === 'fade' && fadeFrom ? { from: fadeFrom, k: fadeEase(progress(now, FADE_MS)) } : null
    hooks.paint({ q, phi, progress: Math.min(1, total / TURNS_TO_OPEN), fade })
    if (motion !== 'none') schedule()
    for (const call of after) call()
  }

  return {
    /** 누르기. 굴리기를 시작했으면 true. */
    press(x: number, y: number, id: number): boolean {
      if (locked()) return false
      if (drag) {
        // 다른 손가락은 끌기를 빼앗지 못한다. 같은 포인터가 다시 눌렀다면 놓친 손 떼기로 보고 새로 시작한다.
        if (drag.id !== id) return false
        endDrag()
      }
      // 관성이나 키보드로 구르던 것은 잡아서 멈춘다(굴린 양은 이어진다)
      motion = 'none'
      speed = [0, 0]
      drag = { id, x, y, t: performance.now(), moved: 0 }
      hooks.dragging(true)
      return true
    },
    move(x: number, y: number, id: number) {
      if (!drag || drag.id !== id) return
      const dx = x - drag.x, dy = y - drag.y, now = performance.now()
      const k = FRAME_MS / Math.max(MIN_GAP_MS, now - drag.t)
      speed = [dx * k, dy * k]
      drag.x = x
      drag.y = y
      drag.t = now
      drag.moved += Math.hypot(dx, dy)
      if (drag.moved > TAP_PX && !hooks.quick()) hooks.ring(true)
      roll(dx, dy)
    },
    /** 손을 뗐을 때(cancelled: 브라우저가 끌기를 끊었을 때). 많이 끌었으면 관성으로 더 구른다. */
    release(id: number, cancelled: boolean) {
      if (!drag || drag.id !== id) return
      const moved = drag.moved
      endDrag()
      if (moved > TAP_PX) {
        motion = 'coast'
        schedule()
        return
      }
      forget()
      if (!cancelled) hooks.nudge()
    },
    /** 키보드로 저절로 굴리기. 시작했으면 true. */
    autoRoll(): boolean {
      if (locked() || drag || motion === 'auto') return false
      if (!hooks.quick()) hooks.ring(true)
      motion = 'auto'
      schedule()
      return true
    },
    open() {
      endDrag()
      if (hooks.calm()) {
        fadeTo({ q: FRONT, phi: OPEN_PHI }, 'opened')
        return
      }
      doorFrom = phi ?? 0
      phi = doorFrom
      q = FRONT
      motion = 'opening'
      t0 = null
      schedule()
    },
    close() {
      endDrag()
      if (hooks.calm()) {
        fadeTo({ q: REST_Q, phi: null }, 'closed')
        return
      }
      doorFrom = phi ?? OPEN_PHI
      phi = doorFrom
      q = FRONT
      motion = 'closing'
      t0 = null
      schedule()
    },
    /** 움직임 없이 다 열린 문을 보인다. */
    showOpen() {
      endDrag()
      phi = OPEN_PHI
      q = FRONT
      motion = 'none'
      schedule()
    },
    /** 문이 보이고 있으면 바로 닫힌 공(쉬는 자세)으로 되돌린다. */
    reset() {
      if (phi === null) return
      phi = null
      q = REST_Q
      motion = 'none'
      forget()
      schedule()
    },
    redraw: schedule,
    dispose() {
      if (frame) cancelAnimationFrame(frame)
      frame = 0
      endDrag()
    },
  }
}

export type BallMotion = ReturnType<typeof createBallMotion>
