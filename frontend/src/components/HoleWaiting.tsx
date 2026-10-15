const SPARKLE = 'M12 2c.6 5.2 2.8 7.4 8 8-5.2.6-7.4 2.8-8 8-.6-5.2-2.8-7.4-8-8 5.2-.6 7.4-2.8 8-8Z'
/**
 * 별마다 [출발 각도(도) 출발 거리(구멍 반지름 대비) 크기(px) 한 바퀴 시간(초) 시작 위치(초) 도는 양(도)].
 * 거리·크기·빠르기를 고르지 않게 하고 시작 위치를 음수로 두어 처음부터 저마다 다른 지점을 날고 있게 한다
 */
const STARS = [
  [12, 0.86, 9, 2.3, -0.4, 210], [70, 0.52, 5, 1.6, -1.1, 150], [118, 0.74, 7, 2.0, -0.2, 260],
  [160, 0.38, 4, 1.3, -0.9, 120], [205, 0.9, 11, 2.6, -1.7, 300], [247, 0.6, 6, 1.8, -0.6, 180],
  [290, 0.8, 8, 2.2, -1.4, 240], [335, 0.45, 5, 1.5, -0.3, 140], [95, 0.95, 6, 2.5, -2.0, 280],
  [182, 0.66, 9, 1.9, -1.3, 200], [310, 0.3, 4, 1.2, -0.7, 110],
] as const

/**
 * 문이 열렸는데 계시가 아직 오지 않았을 때 구멍 속 블랙홀이 별을 빨아들인다.
 * transform·opacity 만 움직여 가볍게 돈다. 움직임 줄이기면 멈춘 그림으로 둔다.
 */
export default function HoleWaiting({ holeRadius = 57.7, frozen = false }: { holeRadius?: number; frozen?: boolean }) {
  const reach = Math.round(holeRadius * 0.78)
  // 검은 중심 지름. 원반과 번짐은 이 크기를 기준으로 키운다
  const core = Math.round(holeRadius * 0.38)
  return (
    <div data-testid="hole-waiting" aria-hidden="true" className="absolute inset-0 flex items-center justify-center">
      {/* 바깥으로 번지는 희미한 보랏빛 */}
      <span className="absolute rounded-full" style={{ width: core * 5.2, height: core * 5.2,
        background: 'radial-gradient(circle, rgba(150,110,255,.32) 0%, rgba(150,110,255,.12) 40%, transparent 70%)' }} />
      {/* 강착원반: 기울어진 납작한 빛의 원반이 중심을 돈다 */}
      <span className="absolute" style={{ width: core * 4.3, height: core * 4.3, transform: 'rotate(-18deg) scaleY(.36)' }}>
        <span className="absolute inset-0 rounded-full" style={{
          background: 'conic-gradient(from 0deg, rgba(255,214,140,0) 0deg, rgba(255,214,140,.85) 70deg, rgba(196,160,255,.55) 160deg, rgba(255,214,140,.1) 250deg, rgba(255,214,140,.7) 320deg, rgba(255,214,140,0) 360deg)',
          WebkitMask: 'radial-gradient(circle, transparent 30%, #000 34%, #000 58%, transparent 70%)',
          mask: 'radial-gradient(circle, transparent 30%, #000 34%, #000 58%, transparent 70%)',
          ...(frozen ? {} : { animation: 'hole-spin 2.4s linear infinite' }),
        }} />
      </span>
      {/* 광자 고리와 검은 중심 */}
      <span className="absolute rounded-full bg-[#030208]" style={{ width: core, height: core,
        boxShadow: '0 0 0 2px rgba(255,220,150,.9), 0 0 9px 3px rgba(255,200,120,.55), 0 0 22px 6px rgba(150,110,255,.45)' }} />
      {STARS.map(([angle, from, size, duration, offset, turn], i) => {
        const r = Math.round(reach * from)
        const timing = `${duration}s ${offset}s cubic-bezier(.55,0,.95,.55) infinite`
        return (
          <span key={i} className="absolute" style={{
            transform: `rotate(${angle}deg)`,
            ...(frozen ? {} : { animation: `hole-turn ${timing}`, '--a': `${angle}deg`, '--t': `${turn}deg` }),
          } as React.CSSProperties}>
            <svg viewBox="0 0 24 20" className="block" width={size} height={size} style={{
              transform: `translateX(${r}px)`,
              ...(frozen ? { opacity: 0.55 } : { animation: `hole-fall ${timing}`, '--r': `${r}px` }),
            } as React.CSSProperties}>
              <path d={SPARKLE} fill={i % 4 === 1 ? '#ffe39a' : '#ddd6ff'} />
            </svg>
          </span>
        )
      })}
    </div>
  )
}
