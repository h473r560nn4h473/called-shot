/** 다음(카카오) 우편번호 창 중 이 앱이 쓰는 부분만 타입으로 적었다. */
export type PostcodeResult = {
  roadAddress: string
  buildingName: string
}

/** 창이 고른 주소에 담아 주는 값. 지번 주소를 고르면 roadAddress 가 비어 있을 수 있다. */
export type PostcodeData = PostcodeResult & {
  /** 지번을 골랐을 때 창이 짐작해 붙여 주는 도로명 주소 */
  autoRoadAddress?: string
  jibunAddress?: string
}

export type PostcodeTheme = Partial<Record<
  'bgColor' | 'searchBgColor' | 'contentBgColor' | 'pageBgColor' | 'textColor' | 'queryTextColor' | 'postcodeTextColor' | 'emphTextColor' | 'outlineColor',
  string
>>

export type PostcodeApi = new (options: {
  oncomplete: (result: PostcodeData) => void
  theme?: PostcodeTheme
  width?: string | number
  height?: string | number
}) => { embed(container: HTMLElement): void }

declare global {
  interface Window {
    daum?: { Postcode?: PostcodeApi }
  }
}

const POSTCODE_SRC = 'https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js'
const TIMEOUT_MS = 10_000

let loading: Promise<PostcodeApi> | undefined

/** 스크립트가 만든 Postcode 생성자. 스크립트에 따라 daum 또는 kakao 아래에 있다. */
function findPostcode(): PostcodeApi | undefined {
  const kakao = window.kakao as { Postcode?: PostcodeApi } | undefined
  return window.daum?.Postcode ?? kakao?.Postcode
}

/** 우편번호 스크립트를 한 번만 불러온다. 실패하면 다음 호출에서 다시 시도한다. */
export function loadPostcode(): Promise<PostcodeApi> {
  loading ??= new Promise<PostcodeApi>((resolve, reject) => {
    const existing = findPostcode()
    if (existing) {
      resolve(existing)
      return
    }
    const script = document.createElement('script')
    const fail = () => reject(new Error('우편번호 스크립트를 불러오지 못했습니다.'))
    const timer = setTimeout(fail, TIMEOUT_MS)
    script.src = POSTCODE_SRC
    script.async = true
    script.onload = () => {
      clearTimeout(timer)
      const found = findPostcode()
      if (found) resolve(found)
      else fail()
    }
    script.onerror = () => {
      clearTimeout(timer)
      fail()
    }
    document.head.append(script)
  }).catch((error: unknown) => {
    loading = undefined
    throw error
  })
  return loading
}
