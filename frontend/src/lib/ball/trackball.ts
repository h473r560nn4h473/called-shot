/** 회전을 나타내는 사원수 [w·x·y·z]. w 가 1 이고 나머지가 0 이면 회전 없음(흰 칠이 정면). */
export type Quat = [number, number, number, number]

/** 굴린 양(라디안으로 잰 회전각의 합)이 이만큼(두 바퀴) 차면 문이 열린다. */
export const TURNS_TO_OPEN = 4 * Math.PI
/** 손을 뗀 뒤 프레임마다 속도에 곱하는 값(관성). */
export const INERTIA = 0.95
/** 관성으로 구르는 속도(프레임당 px)가 이보다 작아지면 멈춘다. */
export const COAST_STOP = 0.25
/** 두 바퀴를 채운 뒤 흰 칠이 정면으로 돌아오는 시간(ms). */
export const SETTLE_MS = 750

function mul(a: Quat, b: Quat): Quat {
  return [
    a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3],
    a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
    a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1],
    a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0],
  ]
}

function norm(a: Quat): Quat {
  const l = Math.hypot(a[0], a[1], a[2], a[3])
  return [a[0] / l, a[1] / l, a[2] / l, a[3] / l]
}

/**
 * 공을 화면에서 dx·dy 만큼 끈 만큼 트랙볼처럼 돌린다.
 * 축은 끈 방향에 수직인 방향(x 가 -dy 이고 y 가 dx 이며 z 가 0)이고 각은 끈 거리 ÷ 공 반지름(화면 px).
 * angle 은 이번에 돈 각도로 굴린 양을 셀 때 더한다.
 */
export function rollBy(q: Quat, dx: number, dy: number, radiusPx: number): { q: Quat; angle: number } {
  const len = Math.hypot(dx, dy)
  if (len === 0) return { q, angle: 0 }
  const th = len / radiusPx, s = Math.sin(th / 2)
  return { q: norm(mul([Math.cos(th / 2), (-dy / len) * s, (dx / len) * s, 0], q)), angle: th }
}

/**
 * 회전 from 에서 to 까지 구면 보간한 중간 회전. k 는 진행 비율(0~1)이고 1이면 정확히 to.
 * 같은 회전이 부호만 다른 두 사원수로 나타날 수 있어 짧은 쪽으로 돌도록 부호를 맞춘다.
 */
export function slerp(from: Quat, to: Quat, k: number): Quat {
  if (k >= 1) return [to[0], to[1], to[2], to[3]]
  const dot = from[0] * to[0] + from[1] * to[1] + from[2] * to[2] + from[3] * to[3]
  const f: Quat = dot < 0 ? [-from[0], -from[1], -from[2], -from[3]] : [from[0], from[1], from[2], from[3]]
  const ang = Math.acos(Math.min(1, Math.abs(dot)))
  if (ang < 1e-4) return [to[0], to[1], to[2], to[3]]
  const a = Math.sin((1 - k) * ang) / Math.sin(ang), b = Math.sin(k * ang) / Math.sin(ang)
  return norm([a * f[0] + b * to[0], a * f[1] + b * to[1], a * f[2] + b * to[2], a * f[3] + b * to[3]])
}

/** 지금 회전 from 에서 회전 없음(흰 칠이 정면)까지 구면 보간한 중간 회전. */
export function slerpToIdentity(from: Quat, k: number): Quat {
  return slerp(from, [1, 0, 0, 0], k)
}

/**
 * 공이 쉬는 자세(로고 공과 같은 각도). 화면 각은 도 단위이고 오른쪽이 0°이며 시계 방향이 + 이다.
 * tilt: 흰 칠이 정면에서 비껴 난 각. toward: 흰 칠이 비껴 간 쪽(왼쪽 위).
 * turn: 흰 칠 위 ∞ 의 가로줄이 화면에서 놓이는 각(기울기 전 흰 칠을 정면에서 본 모습).
 */
export const REST_POSE = { tilt: 36, toward: -125, turn: -23 } as const

/** 쉬는 자세의 회전: 먼저 흰 칠 축으로 turn 만큼 돌리고 흰 칠을 toward 쪽으로 tilt 만큼 기울인다. */
export function restQuat({ tilt, toward, turn }: { tilt: number; toward: number; turn: number } = REST_POSE): Quat {
  const rad = Math.PI / 180, t = tilt * rad, a = toward * rad, p = turn * rad
  const spin: Quat = [Math.cos(p / 2), 0, 0, Math.sin(p / 2)]
  // 정면 축 +z 를 x 가 sin t cos a 이고 y 가 sin t sin a 이며 z 가 cos t 인 방향으로 옮기는 가장 짧은 회전. 축은 둘의 외적 방향
  const lean: Quat = [Math.cos(t / 2), -Math.sin(a) * Math.sin(t / 2), Math.cos(a) * Math.sin(t / 2), 0]
  return norm(mul(lean, spin))
}

/** 공이 처음 놓이는 자세이자 문이 닫힌 뒤 돌아가는 자세 */
export const REST_Q: Quat = restQuat()

/** 정면 복귀에 쓰는 감속 곡선(처음 빠르고 끝에서 천천히). */
export function settleEase(k: number): number {
  return 1 - Math.pow(1 - k, 3)
}

/**
 * 화면 쪽 방향을 공 위의 좌표로 바꾸는 3×3 행렬(회전의 전치)이며 행 우선.
 * drawCap 에 그대로 넘긴다.
 */
export function localMatrix(q: Quat): number[] {
  const [W, X, Y, Z] = q
  return [
    1 - 2 * (Y * Y + Z * Z), 2 * (X * Y + W * Z), 2 * (X * Z - W * Y),
    2 * (X * Y - W * Z), 1 - 2 * (X * X + Z * Z), 2 * (Y * Z + W * X),
    2 * (X * Z + W * Y), 2 * (Y * Z - W * X), 1 - 2 * (X * X + Y * Y),
  ]
}
