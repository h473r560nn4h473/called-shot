/** 움직이지 않는 별 몇 개. 자리는 정해진 계산으로 구해 렌더링마다 같다. */
function starAt(i: number) {
  const x = (i * 37 + 11) % 100
  const y = (i * 53 + 7) % 100
  const size = 1 + ((i * 7) % 3)
  return { x, y, size, opacity: 0.25 + ((i * 13) % 5) * 0.06 }
}

export default function StillStars({ count = 14 }: { count?: number }) {
  return (
    <div aria-hidden="true" data-testid="still-stars" className="pointer-events-none absolute inset-0 overflow-hidden">
      {Array.from({ length: count }, (_, i) => {
        const s = starAt(i)
        return (
          <i
            key={i}
            className="absolute rounded-full bg-white shadow-[0_0_4px_rgba(210,200,255,.6)]"
            style={{ left: `${s.x}%`, top: `${s.y}%`, width: s.size, height: s.size, opacity: s.opacity }}
          />
        )
      })}
    </div>
  )
}
