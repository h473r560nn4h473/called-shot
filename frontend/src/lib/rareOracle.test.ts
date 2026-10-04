import { expect, test } from 'vitest'
import { rareDeps, RARE_CHANCE, rollRare, scramble } from '@/lib/rareOracle'

test('rollRareFollowsChance', () => {
  expect(rollRare(() => 0.5, 1)).toBe(true)
  expect(rollRare(() => 0, 0)).toBe(false)
  expect(rollRare(() => 0.999, 0)).toBe(false)
  expect(rollRare(() => 0.005)).toBe(true)
  expect(rollRare(() => 0.5)).toBe(false)
  expect(rareDeps.chance).toBe(RARE_CHANCE)
})

test('scrambleHasNoHangul', () => {
  const hangul = /[가-힣ㄱ-ㅎㅏ-ㅣᄀ-ᇿ]/
  for (let i = 0; i < 1000; i++) {
    const len = 4 + (i % 2)
    const text = scramble(len, Math.random)
    expect([...text]).toHaveLength(len)
    expect(hangul.test(text)).toBe(false)
  }
})
