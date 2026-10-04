/** 카카오 지도 SDK 중 이 앱이 쓰는 부분만 타입으로 적었다. */
export type LatLng = { readonly __latLng: unique symbol }

export type KakaoMap = {
  setBounds(bounds: LatLngBounds, top?: number, right?: number, bottom?: number, left?: number): void
  relayout(): void
  /** 지도 위 좌표를 지도 칸 안의 화면 좌표(px)로 바꿔 주는 도구 */
  getProjection(): { containerPointFromCoords(point: LatLng): { x: number; y: number } }
}

export type LatLngBounds = { extend(point: LatLng): void }

export type KakaoMaps = {
  load(callback: () => void): void
  LatLng: new (lat: number, lng: number) => LatLng
  LatLngBounds: new () => LatLngBounds
  Map: new (container: HTMLElement, options: { center: LatLng; level: number; draggable?: boolean; scrollwheel?: boolean; disableDoubleClickZoom?: boolean }) => KakaoMap
  event: {
    addListener(target: KakaoMap, type: string, handler: () => void): void
    removeListener(target: KakaoMap, type: string, handler: () => void): void
  }
}

declare global {
  interface Window { kakao?: { maps: KakaoMaps } }
}

/** 브라우저용 카카오 지도 키. 환경 변수에 없으면 undefined 이고 그때는 지도 SDK 를 불러오지 않는다. */
export const KAKAO_JS_KEY: string | undefined = import.meta.env.VITE_KAKAO_JS_KEY || undefined

let loading: Promise<KakaoMaps> | undefined

/** SDK 를 한 번만 불러온다. 실패하면 다음 호출에서 다시 시도한다. */
export function loadKakaoMaps(appKey: string): Promise<KakaoMaps> {
  loading ??= new Promise<KakaoMaps>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `https://dapi.kakao.com/v2/maps/sdk.js?appkey=${encodeURIComponent(appKey)}&autoload=false`
    script.async = true
    script.onload = () => {
      const kakao = window.kakao
      if (kakao) kakao.maps.load(() => resolve(kakao.maps))
      else reject(new Error('카카오 지도 SDK 를 불러오지 못했습니다.'))
    }
    script.onerror = () => reject(new Error('카카오 지도 SDK 를 불러오지 못했습니다.'))
    document.head.append(script)
  }).catch((error: unknown) => {
    loading = undefined
    throw error
  })
  return loading
}
