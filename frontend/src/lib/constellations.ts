/** 배경 별자리: 화면 폭 320px 기준 좌표. [x·y·크기·십자 모양 여부] */
export type BackgroundStar = [x: number, y: number, size: number, cross?: boolean]

/** 배경 별 좌표가 기준으로 삼는 공 중심 높이(휴대폰 폭 계시 화면에서 화면 위쪽부터 잰 값) */
export const BACKGROUND_BALL_Y = 247.5

export const BACKGROUND: Array<{ name: string; stars: BackgroundStar[] }> = [
  { name: '북두칠성', stars: [[14, 94, 2.2], [30, 86, 2], [44, 90, 2.4], [58, 94, 1.8], [62, 110, 2], [86, 112, 2.2], [88, 94, 2.6, true]] },
  { name: '사자자리 낫', stars: [[250, 108, 2.6, true], [254, 94, 1.7], [262, 82, 2.2], [278, 78, 1.8], [292, 84, 1.7], [296, 98, 1.9]] },
  { name: '삼각형자리', stars: [[296, 170, 2.2], [312, 192, 1.7], [298, 208, 2]] },
  { name: '화살자리', stars: [[292, 300, 1.7], [300, 312, 1.8], [310, 326, 2.2], [296, 326, 1.6]] },
  { name: '거문고자리', stars: [[20, 330, 2.6, true], [30, 344, 1.6], [38, 342, 1.7], [34, 358, 1.6], [26, 360, 1.7]] },
  { name: '오리온자리', stars: [[12, 532, 2.6], [40, 536, 2.2], [20, 556, 1.9], [26, 554, 1.9], [32, 552, 1.9], [14, 584, 1.9], [42, 580, 2.6, true]] },
  { name: '백조자리', stars: [[282, 508, 2.6, true], [282, 530, 2.2], [262, 526, 1.8], [302, 534, 1.8], [282, 578, 2]] },
]

/** 배경 별을 옮겨 놓을 공: 틀 위쪽부터 잰 공 중심 높이와 휴대폰 공에 대한 크기 배율 */
export type StarFrame = { ballY: number; scale: number }

/** 320px 틀의 가로 가운데(공 중심의 가로 자리) */
const FRAME_MID = 160

/** 휴대폰 기준 별 좌표를 공 중심을 축으로 옮기고 넓힌다. 별 크기는 그대로 둔다. */
export function placeStar(x: number, y: number, frame?: StarFrame) {
  if (!frame) return { x, y }
  return {
    x: FRAME_MID + (x - FRAME_MID) * frame.scale,
    y: frame.ballY + (y - BACKGROUND_BALL_Y) * frame.scale,
  }
}

export type DipperKey = 'P' | 'd' | 'e' | 'z' | 'b' | 'g' | 'h'

/** 작은곰자리: 북극성(P)을 축으로 35° 눕힌 좌표. 폭 320px 판 안에서 공 중심 높이를 0으로 두고 아래쪽이 +y */
export const LITTLE_DIPPER: {
  stars: Record<DipperKey, [x: number, y: number, size: number]>
  path: string[]
  main: 'P'
  kakao: 'b'
} = {
  stars: {
    P: [224, 166, 2.6],
    d: [196, 159, 1.6],
    e: [168, 155, 1.6],
    z: [126, 181, 1.7],
    b: [84, 162, 2.2],
    g: [74, 186, 1.9],
    h: [111, 205, 1.5],
  },
  path: ['P-d', 'd-e', 'e-z', 'z-b', 'b-g', 'g-h', 'h-z'],
  main: 'P',
  kakao: 'b',
}
