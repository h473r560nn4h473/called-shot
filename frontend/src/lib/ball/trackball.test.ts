import { expect, test } from 'vitest'
import { INERTIA, REST_POSE, REST_Q, TURNS_TO_OPEN, localMatrix, rollBy, slerpToIdentity, type Quat } from '@/lib/ball/trackball'

const ID: Quat = [1, 0, 0, 0]

test('rollAngleIsDistanceOverRadius', () => {
  expect(rollBy(ID, 119, 0, 119).angle).toBeCloseTo(1, 9)
  expect(rollBy(ID, 30, 40, 100).angle).toBeCloseTo(0.5, 9)
  // 움직이지 않으면 회전도 없다
  expect(rollBy(ID, 0, 0, 119)).toEqual({ q: ID, angle: 0 })
})

test('slerpToIdentityEndsAtIdentity', () => {
  let q = ID
  for (let i = 0; i < 7; i++) q = rollBy(q, 37, -21, 119).q
  expect(slerpToIdentity(q, 1)).toEqual([1, 0, 0, 0])
  // 처음에는 지금 회전 그대로(부호가 반대인 같은 회전도 같은 것으로 본다)
  const start = slerpToIdentity(q, 0)
  const sign = Math.sign(q[0]) || 1
  start.forEach((v, i) => expect(v).toBeCloseTo(q[i] * sign, 9))
})

test('rollingRightTurnsTheFrontPointRight', () => {
  // 오른쪽으로 끌면 공 앞쪽에 있던 점이 오른쪽(+x)으로 간다
  const { q } = rollBy(ID, 119 * 0.3, 0, 119)
  const m = localMatrix(q)
  // 화면 앞 +z 방향에 지금 보이는 공 위의 점은 왼쪽(-x)에서 온 것
  expect(m[2]).toBeLessThan(0)
  // 행렬은 회전이라 행의 길이가 1이다
  expect(Math.hypot(m[0], m[1], m[2])).toBeCloseTo(1, 9)
})

test('constantsMatchTwoTurnsAndInertia', () => {
  expect(TURNS_TO_OPEN).toBeCloseTo(4 * Math.PI, 12)
  expect(INERTIA).toBe(0.95)
})

test('restPoseMatchesLogo', () => {
  const m = localMatrix(REST_Q)
  const t = (REST_POSE.tilt * Math.PI) / 180, a = (REST_POSE.toward * Math.PI) / 180
  // 흰 칠 중심(공 위 정면 축)이 화면에서 왼쪽 위로 tilt 만큼 비껴 있다
  expect(m[6]).toBeCloseTo(Math.sin(t) * Math.cos(a), 6)
  expect(m[7]).toBeCloseTo(Math.sin(t) * Math.sin(a), 6)
  expect(m[8]).toBeCloseTo(Math.cos(t), 6)
  // ∞ 의 가로줄은 로고처럼 흰 칠 타원의 긴 축(toward + 90°)에서 (turn - 긴 축)만큼 돈 뒤 납작해진 방향이다
  const major = a + Math.PI / 2, rel = (REST_POSE.turn * Math.PI) / 180 - major
  const lx = Math.cos(rel), ly = Math.sin(rel) * Math.cos(t)
  const want = [lx * Math.cos(major) - ly * Math.sin(major), lx * Math.sin(major) + ly * Math.cos(major)]
  const got = [m[0], m[1]]
  expect(got[0] * want[1] - got[1] * want[0]).toBeCloseTo(0, 6)
  expect(got[0] * want[0] + got[1] * want[1]).toBeGreaterThan(0)
})
