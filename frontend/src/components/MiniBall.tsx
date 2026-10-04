/** 작은 무한 공 로고: 검은 공 위에 흰 원과 ∞ 기호. 그림 파일 없이 CSS 로만 그린다. */
export default function MiniBall({ size = 28, className = '' }: { size?: number; className?: string }) {
  const disc = Math.round(size * 0.48)
  return (
    <span
      aria-hidden="true"
      className={`relative inline-block shrink-0 rounded-full shadow-[0_0_12px_rgba(150,120,255,.45)] ${className}`}
      style={{ width: size, height: size, background: 'radial-gradient(circle at 35% 30%, #55556a, #08080d 62%, #000)' }}
    >
      <span
        className="absolute top-1/2 left-1/2 grid place-items-center rounded-full bg-[#f1eee4] font-sans font-bold text-[#111]"
        style={{ width: disc, height: disc, marginTop: -disc / 2, marginLeft: -disc / 2, fontSize: Math.round(disc * 0.72), lineHeight: 1 }}
      >
        ∞
      </span>
    </span>
  )
}
