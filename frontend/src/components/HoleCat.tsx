import catUrl from '@/assets/hole-cat.webp'

/** 계시를 기다리는 동안 아주 드물게 블랙홀 대신 나오는 고양이. 구멍 테두리 안쪽에 둥글게 자른다 */
export default function HoleCat({ holeRadius = 57.7 }: { holeRadius?: number }) {
  const size = Math.round(holeRadius * 2 * 0.86)
  return (
    <img data-testid="hole-cat" src={catUrl} alt="" width={size} height={size}
         className="absolute rounded-full object-cover" style={{ width: size, height: size }} />
  )
}
