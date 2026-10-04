import { vi } from 'vitest'
import { loadPostcode, type PostcodeApi, type PostcodeData } from '@/lib/postcode'

/** '@/lib/postcode' 를 vi.mock 한 테스트에서 쓴다. 창을 끼워 넣자마자 `result` 를 고른 것으로 친다. */
export function fakePostcode(result: PostcodeData) {
  const Fake = function (this: unknown, options: { oncomplete: (r: PostcodeData) => void }) {
    return { embed: () => options.oncomplete(result) }
  }
  vi.mocked(loadPostcode).mockResolvedValue(Fake as unknown as PostcodeApi)
}
