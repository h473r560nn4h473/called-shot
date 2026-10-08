import { expect, test } from 'vitest'
import { safeNext } from '@/lib/navigation'

test('우리 사이트 안의 경로만 돌아갈 곳으로 받는다', () => {
  expect(safeNext('/board/3?x=1')).toBe('/board/3?x=1')
  expect(safeNext('//evil.example')).toBe('/')
  expect(safeNext('/\\evil.example')).toBe('/')
  expect(safeNext('https://evil.example')).toBe('/')
  expect(safeNext(null)).toBe('/')
})
