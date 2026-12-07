import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { lazyPage, pageReload } from '@/lib/lazyPage'

const Page = () => null
const gone = () => Promise.reject(new TypeError('Failed to fetch dynamically imported module'))

let now = 1_000_000
const reload = vi.fn()

beforeEach(() => {
  sessionStorage.clear()
  now = 1_000_000
  reload.mockReset()
  vi.spyOn(pageReload, 'now').mockImplementation(() => now)
  vi.spyOn(pageReload, 'reload').mockImplementation(reload)
})

afterEach(() => vi.restoreAllMocks())

test('pageComesFromTheDefaultOrTheNamedExport', async () => {
  await expect(lazyPage(async () => ({ default: Page }))()).resolves.toEqual({ Component: Page })
  await expect(lazyPage(async () => ({ Other: Page }), 'Other')()).resolves.toEqual({ Component: Page })
})

test('missingPageFileReloadsOnceThenShowsTheError', async () => {
  void lazyPage(gone)()
  await vi.waitFor(() => expect(reload).toHaveBeenCalledTimes(1))

  // 새로 고친 뒤에도 곧바로 또 못 받으면 되풀이하지 않고 오류를 넘긴다
  now += 3_000
  await expect(lazyPage(gone)()).rejects.toThrow('dynamically imported')
  expect(reload).toHaveBeenCalledTimes(1)

  // 한참 뒤(다음 배포 등)에는 다시 한 번 새로 고친다
  now += 60_000
  void lazyPage(gone)()
  await vi.waitFor(() => expect(reload).toHaveBeenCalledTimes(2))
})
