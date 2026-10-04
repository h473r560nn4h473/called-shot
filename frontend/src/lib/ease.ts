/**
 * CSS 의 cubic-bezier 에 x1·y1·x2·y2 를 준 것과 같은 움직임 곡선.
 * t 는 흐른 시간의 비율(0~1)이고 돌려주는 값은 그때의 진행 비율이다(y 가 1을 넘으면 지나쳤다 돌아온다).
 * 시간 축(x)에서 곡선 매개변수를 뉴턴법으로 찾은 뒤 그 매개변수의 y 를 돌려준다.
 */
export function bezier(x1: number, y1: number, x2: number, y2: number, t: number): number {
  let u = t
  for (let i = 0; i < 8; i++) {
    const cx = 3 * x1 * u * (1 - u) * (1 - u) + 3 * x2 * u * u * (1 - u) + u * u * u - t
    const dx = 3 * x1 * (1 - u) * (1 - 3 * u) + 3 * x2 * u * (2 - 3 * u) + 3 * u * u
    if (Math.abs(cx) < 1e-5 || dx === 0) break
    u -= cx / dx
  }
  return 3 * y1 * u * (1 - u) * (1 - u) + 3 * y2 * u * u * (1 - u) + u * u * u
}
