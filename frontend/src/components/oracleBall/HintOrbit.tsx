import { useId, useState } from 'react'
import { BASE_SIZE } from '@/components/oracleBall/ballCanvas'

/** 화살표 머리(오른쪽을 가리킴). */
const ARROW = 'M7 0 L-6 -6 L-3 0 L-6 6 Z'
/** 궤도는 공을 28° 기울어진 타원(340 칸 기준 가로 반지름 152·세로 64)으로 감는다. */
const TILT = -28
const BACK_PATH = 'M-152 0 A152 64 0 0 1 152 0'
const FRONT_PATH = 'M152 0 A152 64 0 0 1 -152 0'

/**
 * 굴리기 안내: 공을 비스듬히 감는 점선 궤도. 뒤쪽 반(back)은 공 아래 층에 흐리게 두고 앞쪽 반(front)은 공 위 층에 밝게
 * 그리고 앞쪽을 따라 화살표 머리 둘이 흐른다. 누르기를 가로채지 않는다.
 * calm(움직임 줄이기)이면 점선과 화살표가 흐르지 않고 화살표 하나가 앞쪽 가운데에 멈춰 있다.
 */
export default function HintOrbit({ size, side, hidden, calm }: { size: number; side: 'back' | 'front'; hidden: boolean; calm: boolean }) {
  const id = `orbit-${useId().replace(/[^\w-]/g, '')}`
  const box = (340 * size) / BASE_SIZE
  // 다 사라진 뒤에는 보이지 않는 점선과 화살표를 계속 그리지 않게 흐름을 멈춘다(사라지는 동안은 그대로 흐른다)
  const [faded, setFaded] = useState(hidden)
  const still = hidden && faded
  const flow = calm || still ? undefined : 'orbit-flow'
  return (
    <svg
      data-hint={side}
      aria-hidden="true"
      viewBox="-170 -170 340 340"
      pointerEvents="none"
      className="pointer-events-none absolute top-1/2 left-1/2 overflow-visible transition-opacity duration-400"
      style={{ width: box, height: box, margin: -box / 2, zIndex: side === 'back' ? 1 : 5, opacity: hidden ? 0 : 1 }}
      onTransitionEnd={() => setFaded(hidden)}
    >
      <g transform={`rotate(${TILT})`} fill="none" strokeLinecap="round">
        {side === 'back'
          ? <path className={flow} d={BACK_PATH} stroke="rgba(200,185,255,.22)" strokeWidth={2} strokeDasharray="4 7" />
          : (
              <>
                <path id={id} className={flow} d={FRONT_PATH} stroke="rgba(225,215,255,.6)" strokeWidth={2.5} strokeDasharray="6 7" />
                {still
                  ? null
                  : calm
                  ? <path d={ARROW} fill="rgba(235,228,255,.85)" transform="translate(0 64) rotate(180)" />
                  : [0, 1.2].map((begin) => (
                      <path key={begin} d={ARROW} fill="rgba(235,228,255,.85)" opacity={0}>
                        <animateMotion dur="2.4s" begin={`${begin}s`} repeatCount="indefinite" rotate="auto" keyPoints="0;1;1" keyTimes="0;.62;1" calcMode="linear">
                          <mpath href={`#${id}`} />
                        </animateMotion>
                        <animate attributeName="opacity" values="0;1;1;0;0" keyTimes="0;.08;.54;.62;1" dur="2.4s" begin={`${begin}s`} repeatCount="indefinite" />
                      </path>
                    ))}
              </>
            )}
      </g>
    </svg>
  )
}
