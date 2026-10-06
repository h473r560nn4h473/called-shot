import { useEffect, useRef, useState } from 'react'
import { KAKAO_JS_KEY, loadKakaoMaps } from '@/lib/kakaoMaps'
import type { Place } from '@/types/pick'

/** 어두운 지도 빛깔로 바꾸는 필터. 지도 그림 층에만 건다. */
export const DARK_MAP_FILTER = 'invert(.92) hue-rotate(180deg) brightness(.85) contrast(.9)'

type Point = { x: number; y: number }
type Target = { lat: number; lng: number; name: string }

/**
 * 가게 위치를 보여 주는 어두운 지도.
 * 지도 그림 층(필터를 건다)과 표시 층(가게 ✦ · 내 점)을 따로 쌓아서 표시가 필터에 색이 바뀌지 않게 한다.
 * 지도 키가 없거나 불러오지 못하면 격자 바탕에 대략적인 자리만 보여 준다.
 */
export default function DarkMap({ from, to }: { from: Place | null; to: Target }) {
  const tiles = useRef<HTMLDivElement>(null)
  const [points, setPoints] = useState<{ store: Point; me?: Point }>()
  const fromLat = from?.lat
  const fromLng = from?.lng

  useEffect(() => {
    if (!KAKAO_JS_KEY || !tiles.current) return
    const container = tiles.current
    let cancelled = false
    let detach: (() => void) | undefined
    loadKakaoMaps(KAKAO_JS_KEY).then((maps) => {
      if (cancelled) return
      const store = new maps.LatLng(to.lat, to.lng)
      const me = fromLat !== undefined && fromLng !== undefined ? new maps.LatLng(fromLat, fromLng) : undefined
      // 가게나 기준 위치가 바뀌어 다시 그릴 때 앞 지도를 비우고 새로 만든다(한 칸에 지도가 겹쳐 쌓이지 않게)
      container.replaceChildren()
      const map = new maps.Map(container, { center: store, level: 4, draggable: false, scrollwheel: false, disableDoubleClickZoom: true })
      map.relayout()
      if (me) {
        const bounds = new maps.LatLngBounds()
        bounds.extend(store)
        bounds.extend(me)
        map.setBounds(bounds, 24, 24, 24, 24)
      }
      const place = () => {
        if (cancelled) return
        const projection = map.getProjection()
        setPoints({ store: projection.containerPointFromCoords(store), me: me && projection.containerPointFromCoords(me) })
      }
      place()
      maps.event.addListener(map, 'idle', place)
      detach = () => maps.event.removeListener(map, 'idle', place)
    }).catch(() => {})
    return () => {
      cancelled = true
      detach?.()
      container.replaceChildren()
    }
  }, [to.lat, to.lng, fromLat, fromLng])

  const mapReady = points !== undefined
  const at = (p: Point) => ({ left: p.x, top: p.y })
  return (
    <div
      role="img"
      aria-label={`${to.name} 위치 지도`}
      className="relative h-28 overflow-hidden rounded-md border border-line bg-[#0d0b20] bg-[linear-gradient(90deg,rgba(160,150,255,.08)_1px,transparent_1px),linear-gradient(rgba(160,150,255,.08)_1px,transparent_1px)] bg-[length:22px_22px]"
    >
      {/* 지도 그림 층: 필터는 여기에만 */}
      <div ref={tiles} data-layer="tiles" className="absolute inset-0" style={{ filter: DARK_MAP_FILTER }} />
      {/* 표시 층: 필터 밖 */}
      <div data-layer="overlays" className="pointer-events-none absolute inset-0">
        {mapReady ? (
          <>
            {points.me && <span data-mark="me" style={at(points.me)} className="absolute h-2 w-2 -translate-x-1/2 -translate-y-1/2 rounded-full bg-sky shadow-[0_0_0_5px_rgba(143,216,255,.2)]" />}
            <span data-mark="store" style={at(points.store)} className="absolute -translate-x-1/2 -translate-y-1/2 text-xl text-gold [text-shadow:0_0_10px_rgba(255,215,122,.9)]">✦</span>
          </>
        ) : (
          <>
            {from && <span data-mark="me" className="absolute top-[66%] left-[30%] h-2 w-2 rounded-full bg-sky shadow-[0_0_0_5px_rgba(143,216,255,.2)]" />}
            <span data-mark="store" className="absolute top-[38%] left-[62%] text-xl text-gold [text-shadow:0_0_10px_rgba(255,215,122,.9)]">✦</span>
          </>
        )}
      </div>
    </div>
  )
}
