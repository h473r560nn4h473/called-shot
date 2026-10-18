import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterEach, beforeEach } from 'vitest'
import { saveLocationConsent } from '@/lib/locationConsent'

// 파일마다 첫 화면은 모듈을 처음 불러오느라 느려서 여러 파일을 함께 돌리면 기본 1초를 넘길 때가 있다
configure({ asyncUtilTimeout: 3000 })

afterEach(() => cleanup())

// jsdom 에는 화면 스크롤이 없다(새 화면을 맨 위에서 여는 ScrollRestoration 이 부른다)
window.scrollTo = () => {}

/**
 * jsdom 에는 캔버스 그리기가 없다. 2D 컨텍스트를 달라고 하면 아무것도 그리지 않는 가짜를 준다.
 * 픽셀을 읽으면 빈(투명) 픽셀을 돌려주고 그라데이션을 만들면 색을 받아만 두는 물건을 돌려주며 나머지 함수는 아무 일도 하지 않는다.
 */
function fakeContext2d(canvas: HTMLCanvasElement): CanvasRenderingContext2D {
  const noop = () => {}
  const pixels = (w: number, h: number) => ({ width: w, height: h, data: new Uint8ClampedArray(Math.max(0, w * h * 4)) })
  const known: Record<PropertyKey, unknown> = {
    canvas,
    getImageData: (_x: number, _y: number, w: number, h: number) => pixels(w, h),
    createImageData: (w: number, h: number) => pixels(w, h),
    createLinearGradient: () => ({ addColorStop: noop }),
    createRadialGradient: () => ({ addColorStop: noop }),
    measureText: () => ({ width: 0 }),
  }
  return new Proxy(known, {
    get: (target, key) => (key in target ? target[key] : noop),
    set: (target, key, value) => {
      target[key] = value
      return true
    },
  }) as unknown as CanvasRenderingContext2D
}

Object.defineProperty(HTMLCanvasElement.prototype, 'getContext', {
  configurable: true,
  writable: true,
  value: function getContext(this: HTMLCanvasElement, kind: string) {
    return kind === '2d' ? fakeContext2d(this) : null
  },
})

// 대부분의 화면 테스트는 위치 동의를 마친 기기라고 본다. 동의 전 흐름은 그 테스트에서 지운다
beforeEach(() => saveLocationConsent())
