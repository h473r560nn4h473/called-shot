import { expect, test } from 'vitest'
import { flattenPages } from '@/lib/pages'
import { page } from '@/test/fixtures'

test('여러 쪽을 이어 붙이되, 쪽 사이에 밀려 다시 나온 항목은 한 번만 둔다', () => {
  const data = { pages: [page([{ id: 3 }, { id: 2 }]), page([{ id: 2 }, { id: 1 }])], pageParams: [0, 1] }
  expect(flattenPages(data).map((x) => x.id)).toEqual([3, 2, 1])
  expect(flattenPages(undefined)).toEqual([])
})
