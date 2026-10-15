/** 드문 계시가 나올 확률 */
export const RARE_CHANCE = 0.01

/** 계시를 기다리는 동안 블랙홀 대신 고양이가 나올 확률 */
export const CAT_CHANCE = 0.01

/** 시험에서 바꿔 끼울 수 있게 모아 둔 난수와 확률 */
export const rareDeps = { random: Math.random as () => number, chance: RARE_CHANCE, catChance: CAT_CHANCE }

/** 이번 굴리기가 드문 계시인지. 0 이상 1 미만 난수가 확률보다 작으면 걸린다. */
export function rollRare(random: () => number, chance: number = RARE_CHANCE): boolean {
  return random() < chance
}

/** 해독 실패에 쓰는 글자: 라틴·그리스·키릴 글자와 숫자 및 기호. 한글은 넣지 않는다. */
export const SCRAMBLE_CHARS = Array.from('ẞ∆Ж§¥Ψ#%&?!01▒░▓╳ΩλξЯЮЩ@$€¿¡∑∂≠≈ØæÞ')

/** 위 글자들로 길이가 정확히 len 인 글자를 만든다. */
export function scramble(len: number, random: () => number): string {
  let out = ''
  for (let i = 0; i < len; i++) out += SCRAMBLE_CHARS[Math.floor(random() * SCRAMBLE_CHARS.length)]
  return out
}
