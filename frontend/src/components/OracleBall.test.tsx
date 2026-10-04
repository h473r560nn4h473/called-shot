import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import OracleBall, { ROLLED_KEY, type OracleBallState } from '@/components/OracleBall'

// 지름 238px 공의 반지름. 두 바퀴 = 4π × 반지름만큼 끌기
const R = 119
const TWO_TURNS = 4 * Math.PI * R
const FRAME = 16

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval', 'Date', 'performance'] })
  // 화면 갱신(requestAnimationFrame)은 가짜 시계의 16ms 타이머로 바꿔 시간을 흘린 만큼만 돌게 한다
  vi.stubGlobal('requestAnimationFrame', (cb: FrameRequestCallback) => setTimeout(() => cb(performance.now()), FRAME))
  vi.stubGlobal('cancelAnimationFrame', (id: ReturnType<typeof setTimeout>) => clearTimeout(id))
  localStorage.clear()
})

afterEach(() => {
  cleanup()
  document.body.style.userSelect = ''
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

type Props = Partial<Parameters<typeof OracleBall>[0]>

function setup(props: Props = {}) {
  const handlers = {
    onRolled: vi.fn(),
    onOpened: vi.fn(),
    onClosed: vi.fn(),
    onDoorClosed: vi.fn(),
    onCloseRequest: vi.fn(),
  }
  const view = (state: OracleBallState, extra: Props = {}) => (
    <OracleBall size={238} state={state} reducedMotion={false} {...handlers} {...props} {...extra} />
  )
  const utils = render(view(props.state ?? 'idle'))
  return {
    ...handlers,
    ...utils,
    setState: (state: OracleBallState, extra: Props = {}) => utils.rerender(view(state, extra)),
  }
}

function theBall() {
  return screen.getByRole('button')
}

function wait(ms: number) {
  act(() => {
    vi.advanceTimersByTime(ms)
  })
}

let x = 100

function press(el: HTMLElement) {
  x = 100
  fireEvent.pointerDown(el, { pointerId: 1, button: 0, clientX: x, clientY: 100 })
}

/** 오른쪽으로 step 씩 끌며 프레임 하나씩 흘린다. */
function moveBy(el: HTMLElement, distance: number, step = 10) {
  for (let moved = 0; moved < distance; moved += step) {
    x += step
    fireEvent.pointerMove(el, { pointerId: 1, clientX: x, clientY: 100 })
    wait(FRAME)
  }
}

function release(el: HTMLElement) {
  fireEvent.pointerUp(el, { pointerId: 1, clientX: x, clientY: 100 })
}

test('keyboardEnterRollsUntilOpen', () => {
  const { onRolled } = setup()
  fireEvent.keyDown(theBall(), { key: 'Enter' })
  wait(500)
  expect(onRolled).not.toHaveBeenCalled()
  wait(3000)
  expect(onRolled).toHaveBeenCalledTimes(1)
  wait(3000)
  expect(onRolled).toHaveBeenCalledTimes(1)
})

test('dragTwoTurnsCallsOnRolled', () => {
  const { onRolled } = setup()
  const ball = theBall()

  // 한 바퀴쯤 끌고 천천히 놓으면 관성이 멎은 뒤에도 열리지 않는다
  press(ball)
  moveBy(ball, TWO_TURNS / 2)
  moveBy(ball, 5, 1)
  release(ball)
  wait(3000)
  expect(onRolled).not.toHaveBeenCalled()

  // 두 바퀴를 채우면 정면 복귀(0.75초) 뒤에 한 번
  press(ball)
  moveBy(ball, TWO_TURNS)
  release(ball)
  expect(onRolled).not.toHaveBeenCalled()
  wait(1000)
  expect(onRolled).toHaveBeenCalledTimes(1)
  wait(3000)
  expect(onRolled).toHaveBeenCalledTimes(1)
})

test('shortTapNudgesWithoutRolling', () => {
  const { onRolled } = setup()
  const ball = theBall()
  press(ball)
  fireEvent.pointerMove(ball, { pointerId: 1, clientX: 105, clientY: 104 })
  fireEvent.pointerUp(ball, { pointerId: 1, clientX: 105, clientY: 104 })
  expect(ball).toHaveClass('nudge')
  wait(3000)
  expect(onRolled).not.toHaveBeenCalled()
})

test('ignoresInputWhileDoorMoves', () => {
  const { onRolled, onOpened, onClosed, onCloseRequest, setState } = setup()
  const ball = theBall()

  // 정면 복귀 중에 다시 눌러 끌어도 두 번째 계시가 되지 않는다
  press(ball)
  moveBy(ball, TWO_TURNS)
  press(ball)
  moveBy(ball, TWO_TURNS)
  release(ball)
  wait(3000)
  expect(onRolled).toHaveBeenCalledTimes(1)

  // 문이 열리는 중
  setState('opening')
  press(ball)
  moveBy(ball, TWO_TURNS)
  release(ball)
  fireEvent.keyDown(ball, { key: 'Enter' })
  wait(2000)
  expect(onRolled).toHaveBeenCalledTimes(1)
  expect(onCloseRequest).not.toHaveBeenCalled()
  expect(onOpened).toHaveBeenCalledTimes(1)

  // 문이 닫히는 중
  setState('closing')
  press(ball)
  moveBy(ball, 100)
  release(ball)
  fireEvent.keyDown(ball, { key: ' ' })
  wait(2000)
  expect(onCloseRequest).not.toHaveBeenCalled()
  expect(onClosed).toHaveBeenCalledTimes(1)
  expect(onRolled).toHaveBeenCalledTimes(1)

  // 다 닫히면 다시 굴릴 수 있다
  setState('idle')
  press(ball)
  moveBy(ball, TWO_TURNS)
  release(ball)
  wait(1000)
  expect(onRolled).toHaveBeenCalledTimes(2)
})

test('pointerCancelEndsDrag', () => {
  document.body.style.userSelect = 'auto'
  const { onRolled } = setup()
  const ball = theBall()
  press(ball)
  moveBy(ball, 50)
  expect(document.body.style.userSelect).toBe('none')
  expect(ball.style.cursor).toBe('grabbing')
  fireEvent.pointerCancel(ball, { pointerId: 1 })
  // 끊기면 글자 선택과 커서가 원래대로 돌아온다
  expect(document.body.style.userSelect).toBe('auto')
  expect(ball.style.cursor).toBe('grab')
  wait(3000)

  // 끌기가 끝났으니 누르지 않고 움직이는 것은 굴리기가 아니다
  moveBy(ball, TWO_TURNS)
  wait(3000)
  expect(onRolled).not.toHaveBeenCalled()

  // 다시 누르고 끌면 정상으로 굴러간다
  press(ball)
  moveBy(ball, TWO_TURNS)
  release(ball)
  wait(1000)
  expect(onRolled).toHaveBeenCalledTimes(1)
})

test('secondPointerDoesNotTakeOverDrag', () => {
  document.body.style.userSelect = 'auto'
  const { onRolled } = setup()
  const ball = theBall()
  press(ball)
  moveBy(ball, 50)

  // 두 번째 손가락은 끌기를 빼앗지 못한다: 두 바퀴를 끌어도 굴리기가 아니다
  fireEvent.pointerDown(ball, { pointerId: 2, button: 0, clientX: 300, clientY: 300 })
  for (let y = 300, moved = 0; moved < TWO_TURNS; moved += 10) {
    y += 10
    fireEvent.pointerMove(ball, { pointerId: 2, clientX: 300, clientY: y })
    wait(FRAME)
  }
  fireEvent.pointerUp(ball, { pointerId: 2, clientX: 300, clientY: 300 })
  expect(document.body.style.userSelect).toBe('none')

  // 처음 손가락을 떼면 글자 선택이 원래 값으로 돌아온다
  release(ball)
  expect(document.body.style.userSelect).toBe('auto')
  expect(ball.style.cursor).toBe('grab')
  wait(3000)
  expect(onRolled).not.toHaveBeenCalled()

  // 마우스 오른쪽 단추는 굴리기를 시작하지 않는다
  fireEvent.pointerDown(ball, { pointerId: 1, pointerType: 'mouse', button: 2, clientX: 100, clientY: 100 })
  expect(document.body.style.userSelect).toBe('auto')
})

test('openBallPressRequestsClose', () => {
  const { onCloseRequest, onRolled } = setup({ state: 'open' })
  const ball = screen.getByRole('button', { name: '계시 닫기' })
  press(ball)
  release(ball)
  press(ball)
  release(ball)
  wait(1000)
  expect(onCloseRequest).toHaveBeenCalledTimes(1)
  expect(onRolled).not.toHaveBeenCalled()
})

test('holeHidesOnceDoorShuts', () => {
  const { container, setState, onDoorClosed, onClosed } = setup()
  setState('open')
  wait(FRAME)
  const hole = container.querySelector<HTMLElement>('[data-hole]')!
  expect(hole.style.visibility).toBe('visible')

  // 문이 닫히는 동안은 문 뒤 구멍이 그대로 있다
  setState('closing')
  wait(300)
  expect(hole.style.visibility).toBe('visible')
  expect(onDoorClosed).not.toHaveBeenCalled()

  // 문이 다 닫히면(0.65초) 공이 쉬는 자세로 돌아가기(0.75초) 전에 구멍을 감추고 알린다
  wait(450)
  expect(onDoorClosed).toHaveBeenCalledTimes(1)
  expect(hole.style.visibility).toBe('hidden')
  expect(onClosed).not.toHaveBeenCalled()
  wait(900)
  expect(onClosed).toHaveBeenCalledTimes(1)
  expect(hole.style.visibility).toBe('hidden')
})

test('hintHidesOnFirstPress', () => {
  const first = setup()
  const hints = first.container.querySelectorAll('[data-hint]')
  expect(hints).toHaveLength(2)
  hints.forEach((h) => expect(h).toBeVisible())
  hints.forEach((h) => expect(h).toHaveAttribute('pointer-events', 'none'))

  press(theBall())
  release(theBall())
  first.container.querySelectorAll('[data-hint]').forEach((h) => expect(h).not.toBeVisible())
  expect(JSON.parse(localStorage.getItem(ROLLED_KEY) ?? 'null')).toBe(true)
  expect(ROLLED_KEY).toBe('called-shot:rolled')
  first.unmount()

  const again = setup()
  again.container.querySelectorAll('[data-hint]').forEach((h) => expect(h).not.toBeVisible())
})

test('reducedMotionFadesDoor', () => {
  const calm = setup({ reducedMotion: true })
  const hole = calm.container.querySelector<HTMLElement>('[data-hole]')!
  calm.setState('opening')
  wait(FRAME)
  expect(calm.onOpened).not.toHaveBeenCalled()
  // 약 0.3초 동안 구멍이 흐리게 나타나고 다 나타난 뒤에야 열림을 알린다
  wait(150)
  expect(Number(hole.style.opacity)).toBeGreaterThan(0)
  expect(Number(hole.style.opacity)).toBeLessThan(1)
  wait(120)
  expect(calm.onOpened).not.toHaveBeenCalled()
  wait(60)
  expect(calm.onOpened).toHaveBeenCalledTimes(1)
  expect(hole.style.opacity).toBe('1')

  calm.setState('open')
  calm.setState('closing')
  wait(150)
  expect(Number(hole.style.opacity)).toBeGreaterThan(0)
  expect(Number(hole.style.opacity)).toBeLessThan(1)
  wait(130)
  expect(calm.onClosed).not.toHaveBeenCalled()
  expect(calm.onDoorClosed).not.toHaveBeenCalled()
  wait(60)
  expect(calm.onDoorClosed).toHaveBeenCalledTimes(1)
  expect(calm.onClosed).toHaveBeenCalledTimes(1)
  expect(hole.style.visibility).toBe('hidden')
  calm.unmount()

  // 움직임을 줄이지 않으면 열림에 0.8초가 걸린다
  const normal = setup()
  normal.setState('opening')
  wait(FRAME)
  expect(normal.onOpened).not.toHaveBeenCalled()
  wait(1000)
  expect(normal.onOpened).toHaveBeenCalledTimes(1)
})

test('openOnFirstTurnRollsAtOnceWithoutRing', () => {
  const { onRolled, container } = setup({ openOnFirstTurn: true })
  const ball = theBall()
  const ring = container.querySelector<SVGSVGElement>('svg[viewBox="0 0 300 300"]')!
  press(ball)
  moveBy(ball, 30, 10)
  release(ball)
  wait(900)
  expect(onRolled).toHaveBeenCalledTimes(1)
  // 진행 고리는 보이지 않는다
  expect(ring.style.opacity).toBe('0')

  // 같은 공에서도 위치가 생기면 다시 두 바퀴를 채워야 한다
  const twoTurns = setup({ openOnFirstTurn: false })
  const other = screen.getAllByRole('button')[1]
  press(other)
  moveBy(other, 30, 10)
  release(other)
  wait(900)
  expect(twoTurns.onRolled).not.toHaveBeenCalled()
})
