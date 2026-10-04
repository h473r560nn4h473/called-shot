import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { createBallMotion, holeOpacity, type BallFrame } from '@/components/oracleBall/ballMotion'
import { OPEN_PHI } from '@/lib/ball/door'
import { REST_Q, type Quat } from '@/lib/ball/trackball'

const FRAME = 16

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout', 'performance'] })
  vi.stubGlobal('requestAnimationFrame', (cb: FrameRequestCallback) => setTimeout(() => cb(performance.now()), FRAME))
  vi.stubGlobal('cancelAnimationFrame', (id: ReturnType<typeof setTimeout>) => clearTimeout(id))
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

const FRONT: Quat = [1, 0, 0, 0]

function setup(calm = false, quick = false) {
  const frames: BallFrame[] = []
  const hooks = {
    radius: () => 119,
    paint: (f: BallFrame) => frames.push(f),
    ring: vi.fn(),
    dragging: vi.fn(),
    nudge: vi.fn(),
    calm: () => calm,
    quick: () => quick,
    rolled: vi.fn(),
    opened: vi.fn(),
    doorClosed: vi.fn(),
    closed: vi.fn(),
  }
  const motion = createBallMotion(hooks)
  return { motion, hooks, frames, last: () => frames[frames.length - 1] }
}

function near(a: Quat, b: Quat) {
  a.forEach((v, i) => expect(v).toBeCloseTo(b[i], 6))
}

test('startsAtRestPose', () => {
  const { motion, last } = setup()
  motion.redraw()
  vi.advanceTimersByTime(FRAME)
  near(last().q, REST_Q)
  expect(last().phi).toBeNull()
})

test('closingEasesBackToRestPose', () => {
  const { motion, hooks, last } = setup()
  motion.open()
  vi.advanceTimersByTime(1200)
  expect(hooks.opened).toHaveBeenCalledTimes(1)
  // 문이 열려 있는 동안은 흰 칠이 정면이다
  near(last().q, [1, 0, 0, 0])

  motion.close()
  vi.advanceTimersByTime(700)
  // 문은 다 닫혔지만 아직 쉬는 자세로 돌아가는 중: 굴리기를 받지 않는다
  expect(last().phi).toBeNull()
  expect(hooks.closed).not.toHaveBeenCalled()
  expect(motion.press(10, 10, 1)).toBe(false)
  expect(motion.autoRoll()).toBe(false)

  vi.advanceTimersByTime(900)
  expect(hooks.closed).toHaveBeenCalledTimes(1)
  near(last().q, REST_Q)
  expect(motion.autoRoll()).toBe(true)
})

test('closeTellsDoorShutBeforeEasingToRest', () => {
  const { motion, hooks, last } = setup()
  motion.showOpen()
  vi.advanceTimersByTime(FRAME)
  motion.close()
  vi.advanceTimersByTime(600)
  expect(hooks.doorClosed).not.toHaveBeenCalled()
  // 문이 다 닫히면(0.65초) 먼저 알리고 쉬는 자세로 돌아가는 동안에는 아직 닫힘을 알리지 않는다
  vi.advanceTimersByTime(100)
  expect(hooks.doorClosed).toHaveBeenCalledTimes(1)
  expect(hooks.closed).not.toHaveBeenCalled()
  expect(last().phi).toBeNull()
  expect(motion.press(10, 10, 1)).toBe(false)

  vi.advanceTimersByTime(900)
  expect(hooks.closed).toHaveBeenCalledTimes(1)
  expect(hooks.doorClosed).toHaveBeenCalledTimes(1)
  expect(hooks.doorClosed.mock.invocationCallOrder[0]).toBeLessThan(hooks.closed.mock.invocationCallOrder[0])
})

/** 흐려졌다 나타나는 전환 동안의 프레임: 자세는 처음에 한 번만 바뀌고 사이에는 섞는 비율만 커진다. */
function expectFade(frames: BallFrame[], from: { q: Quat; phi: number | null }, to: { q: Quat; phi: number | null }) {
  expect(frames.length).toBeGreaterThan(10)
  let k = -1
  for (const f of frames) {
    near(f.q, to.q)
    expect(f.phi).toBe(to.phi)
    expect(f.fade).not.toBeNull()
    near(f.fade!.from.q, from.q)
    expect(f.fade!.from.phi).toBe(from.phi)
    expect(f.fade!.k).toBeGreaterThanOrEqual(k)
    expect(f.fade!.k).toBeLessThan(1)
    k = f.fade!.k
  }
  expect(frames[0].fade!.k).toBe(0)
}

test('reducedMotionFadesOpen', () => {
  const { motion, hooks, frames, last } = setup(true)
  motion.redraw()
  vi.advanceTimersByTime(FRAME)
  const before = frames.length
  motion.open()
  vi.advanceTimersByTime(280)
  // 약 0.3초 동안은 열림을 알리지 않고 굴리기도 받지 않는다
  expect(hooks.opened).not.toHaveBeenCalled()
  expect(motion.press(10, 10, 1)).toBe(false)
  expect(motion.autoRoll()).toBe(false)
  expectFade(frames.slice(before), { q: REST_Q, phi: null }, { q: FRONT, phi: OPEN_PHI })

  vi.advanceTimersByTime(60)
  expect(hooks.opened).toHaveBeenCalledTimes(1)
  expect(last().fade).toBeNull()
  expect(last().phi).toBe(OPEN_PHI)
  near(last().q, FRONT)
})

test('reducedMotionFadesClosedToRestPose', () => {
  const { motion, hooks, frames, last } = setup(true)
  motion.showOpen()
  vi.advanceTimersByTime(FRAME)
  const before = frames.length
  motion.close()
  vi.advanceTimersByTime(280)
  // 문을 젖히거나 공을 돌리지 않고 다 열린 문에서 쉬는 자세의 닫힌 공으로 흐려지며 바뀐다
  expect(hooks.doorClosed).not.toHaveBeenCalled()
  expect(hooks.closed).not.toHaveBeenCalled()
  expect(motion.press(10, 10, 1)).toBe(false)
  expectFade(frames.slice(before), { q: FRONT, phi: OPEN_PHI }, { q: REST_Q, phi: null })

  vi.advanceTimersByTime(60)
  expect(hooks.doorClosed).toHaveBeenCalledTimes(1)
  expect(hooks.closed).toHaveBeenCalledTimes(1)
  expect(hooks.doorClosed.mock.invocationCallOrder[0]).toBeLessThan(hooks.closed.mock.invocationCallOrder[0])
  expect(last().fade).toBeNull()
  expect(last().phi).toBeNull()
  near(last().q, REST_Q)
  expect(motion.autoRoll()).toBe(true)
})

test('reducedMotionSkipsSettleTurn', () => {
  const { motion, hooks, frames } = setup(true)
  motion.autoRoll()
  vi.advanceTimersByTime(4000)
  expect(hooks.rolled).toHaveBeenCalledTimes(1)
  // 두 바퀴를 채운 자세 그대로 멈춘다(정면으로 돌아가는 회전 없이 문을 열 때 흐려지며 바뀐다)
  const full = frames.findIndex((f) => f.progress >= 1)
  expect(full).toBeGreaterThan(0)
  for (const f of frames.slice(full)) near(f.q, frames[full].q)
})

test('normalMotionStillTurnsToFront', () => {
  const { motion, hooks, frames, last } = setup()
  motion.autoRoll()
  vi.advanceTimersByTime(4000)
  expect(hooks.rolled).toHaveBeenCalledTimes(1)
  near(last().q, FRONT)
  expect(frames.every((f) => f.fade === null)).toBe(true)
})

test('holeOpacityFollowsDoorAndFade', () => {
  expect(holeOpacity({ q: FRONT, phi: OPEN_PHI, progress: 0, fade: null })).toBe(1)
  expect(holeOpacity({ q: REST_Q, phi: null, progress: 0, fade: null })).toBe(0)
  expect(holeOpacity({ q: FRONT, phi: OPEN_PHI, progress: 0, fade: { from: { q: REST_Q, phi: null }, k: 0.25 } })).toBeCloseTo(0.25)
  expect(holeOpacity({ q: REST_Q, phi: null, progress: 0, fade: { from: { q: FRONT, phi: OPEN_PHI }, k: 0.25 } })).toBeCloseTo(0.75)
})

test('quickFinishesOnFirstTurnWithoutRing', () => {
  const { motion, hooks, last } = setup(false, true)
  expect(motion.press(100, 100, 1)).toBe(true)
  // 끌기로 칠 만큼(8px 넘게) 움직이면 바로 굴리기를 멈추고 정면으로 돌아온다
  motion.move(105, 100, 1)
  vi.advanceTimersByTime(FRAME)
  expect(hooks.rolled).not.toHaveBeenCalled()
  expect(hooks.dragging).toHaveBeenLastCalledWith(true)
  motion.move(109, 100, 1)
  vi.advanceTimersByTime(FRAME)
  expect(hooks.dragging).toHaveBeenLastCalledWith(false)
  // 손을 더 움직여도 더 돌지 않는다
  motion.move(160, 140, 1)
  motion.release(1, false)
  vi.advanceTimersByTime(700)
  expect(hooks.rolled).not.toHaveBeenCalled()
  vi.advanceTimersByTime(100)
  expect(hooks.rolled).toHaveBeenCalledTimes(1)
  near(last().q, FRONT)
  expect(hooks.ring).not.toHaveBeenCalledWith(true)
  expect(hooks.nudge).not.toHaveBeenCalled()
})

test('quickKeyboardRollOpensAtOnce', () => {
  const { motion, hooks } = setup(false, true)
  expect(motion.autoRoll()).toBe(true)
  vi.advanceTimersByTime(800)
  expect(hooks.rolled).toHaveBeenCalledTimes(1)
  expect(hooks.ring).not.toHaveBeenCalledWith(true)
})

test('quickTapStillNudges', () => {
  const { motion, hooks } = setup(false, true)
  // 손가락이 8px 까지 흔들린 누르기는 그냥 누른 것이다
  motion.press(100, 100, 1)
  motion.move(103, 102, 1)
  motion.move(106, 104, 1)
  vi.advanceTimersByTime(FRAME)
  motion.release(1, false)
  vi.advanceTimersByTime(2000)
  expect(hooks.nudge).toHaveBeenCalledTimes(1)
  expect(hooks.rolled).not.toHaveBeenCalled()
})

test('quickWithReducedMotionSkipsSettleTurn', () => {
  const { motion, hooks } = setup(true, true)
  motion.press(100, 100, 1)
  motion.move(110, 100, 1)
  vi.advanceTimersByTime(FRAME * 2)
  expect(hooks.rolled).toHaveBeenCalledTimes(1)
})
