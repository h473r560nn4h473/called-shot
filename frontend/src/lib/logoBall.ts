import { CAP_COS, CAP_RATIO, SYMBOL_PATH } from '@/lib/ball/sphere'
import { REST_POSE } from '@/lib/ball/trackball'

/**
 * 로고 공(앱 안 작은 공과 사이트 아이콘이 함께 쓴다): 64×64 칸 SVG.
 * 흰 칠이 왼쪽 위로 비껴 보이는 각도로 흰 칠은 기운 만큼 납작한 타원이 되고 ∞ 도 흰 칠과 함께 돈다.
 * 몸통의 빛 반사는 오른쪽 위에 두고 아래쪽은 더 어둡게 한다.
 */
export const LOGO_BOX = 64

const C = LOGO_BOX / 2
/** 공 반지름(가장자리 1칸 여유) */
const R = 31
/** 흰 칠이 정면에서 비껴 난 각과 비껴 간 쪽(도). 큰 공이 쉬는 자세와 같다. */
const TILT = REST_POSE.tilt
const TOWARD = REST_POSE.toward
/**
 * 흰 칠 타원의 긴 축에서 ∞ 를 되돌리는 각(도). 흰 칠과 함께 돌되 화면에서 약 25° 만 기울게 한다
 * (더 세우면 작은 크기에서 숫자 8 처럼 읽힌다).
 */
const SYMBOL_TURN = REST_POSE.turn - (TOWARD + 90)
/** ∞ 크기(92칸 경로 기준 배율)와 선 굵기 */
const SYMBOL_SCALE = 0.32
const SYMBOL_LINE = 9

const round = (n: number) => Math.round(n * 100) / 100

/** 흰 칠 타원의 중심·반지름·기울기 */
function disc() {
  const t = (TILT * Math.PI) / 180
  const a = (TOWARD * Math.PI) / 180
  // 흰 칠 둘레가 놓인 원판의 중심은 공 중심에서 CAP_COS·R 만큼 앞에 있다
  const shift = CAP_COS * R * Math.sin(t)
  return {
    x: round(C + shift * Math.cos(a)),
    y: round(C + shift * Math.sin(a)),
    r: round(CAP_RATIO * R),
    squash: round(Math.cos(t)),
    // 타원의 긴 축은 비껴 간 쪽과 직각
    angle: TOWARD + 90,
  }
}

/** 공 그림(svg 안쪽 내용). id 는 한 화면에 여러 개 있어도 그라데이션 이름이 겹치지 않게 붙인다. */
export function logoBallMarkup(id: string): string {
  const d = disc()
  return [
    '<defs>',
    `<radialGradient id="${id}-body" cx="62%" cy="30%" r="80%">`,
    '<stop offset="0" stop-color="#4b4b5e"/><stop offset=".32" stop-color="#17171f"/>',
    '<stop offset=".72" stop-color="#050508"/><stop offset="1" stop-color="#000"/>',
    '</radialGradient>',
    `<radialGradient id="${id}-shine">`,
    '<stop offset="0" stop-color="#fff" stop-opacity=".55"/><stop offset="1" stop-color="#fff" stop-opacity="0"/>',
    '</radialGradient>',
    '</defs>',
    `<circle cx="${C}" cy="${C}" r="${R}" fill="url(#${id}-body)"/>`,
    `<ellipse cx="44" cy="15" rx="8" ry="3.6" fill="url(#${id}-shine)" transform="rotate(32 44 15)"/>`,
    `<ellipse cx="53" cy="29" rx="2.4" ry="5" fill="url(#${id}-shine)" transform="rotate(-12 53 29)"/>`,
    `<g transform="translate(${d.x} ${d.y}) rotate(${d.angle}) scale(1 ${d.squash})">`,
    `<circle r="${d.r}" fill="#f1eee4"/>`,
    `<path d="${SYMBOL_PATH}" fill="none" stroke="#111" stroke-width="${SYMBOL_LINE}" stroke-linejoin="round"`,
    ` transform="rotate(${SYMBOL_TURN}) scale(${SYMBOL_SCALE}) translate(-46 -46)"/>`,
    '</g>',
  ].join('')
}

/** 사이트 아이콘 파일(public/favicon.svg) 내용 */
export function faviconSvg(): string {
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${LOGO_BOX} ${LOGO_BOX}" width="${LOGO_BOX}" height="${LOGO_BOX}">${logoBallMarkup('logo')}</svg>\n`
}
