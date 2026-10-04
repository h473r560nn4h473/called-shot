import { useMemo } from 'react'
import { BACKGROUND, placeStar, type StarFrame } from '@/lib/constellations'

interface Props {
  /** 계시가 나온 동안 true: 별이 밝아진다 */
  bright: boolean
  /** 0 이상 1 미만 값을 돌려주는 함수(테스트에서 고정 수열로 바꾼다) */
  random: () => number
  /** 줄인 움직임 설정이면 반짝임을 두지 않는다 */
  reducedMotion: boolean
  /** 공이 커지고 내려간 넓은 화면: 공 중심 높이와 배율에 맞춰 별 자리를 공 둘레로 넓힌다 */
  around?: StarFrame
}

const SHAPES = ['twA', 'twB', 'twC'] as const

interface StarSpec {
  key: string
  x: number
  y: number
  size: number
  cross: boolean
  o0: number
  ob: number
  bd: number
  twinkle: { shape: string; dur: number; delay: number; amp: number } | null
}

/** 별마다 반짝임 여부·모양·주기·시작·세기·밝아지는 순간을 정한다. random 부르는 순서는 항상 같다. */
function buildStars(random: () => number): StarSpec[] {
  const out: StarSpec[] = []
  BACKGROUND.forEach((c, ci) => {
    c.stars.forEach(([x, y, size, cross], si) => {
      let twinkle: StarSpec['twinkle'] = null
      if (random() < 0.5) {
        const shape = SHAPES[Math.floor(random() * 3)]
        const dur = 8 + random() * 10
        const delay = -random() * dur
        const amp = 1.5 + random() * 0.9
        twinkle = { shape, dur, delay, amp }
      }
      const bd = 0.2 + random() * 1.4
      out.push({
        key: `${ci}-${si}`,
        x,
        y,
        size,
        cross: !!cross,
        o0: 0.32 + (size - 1.5) * 0.2,
        ob: 0.7 + (size - 1.5) * 0.25,
        bd,
        twinkle,
      })
    })
  })
  return out
}

/** 선 없는 별자리 배경. 320px 폭 틀을 화면 가운데에 두고 그 안의 좌표를 쓴다. */
export default function StarField({ bright, random, reducedMotion, around }: Props) {
  // 처음 한 번만 계산해 다시 그려도 반짝임이 바뀌지 않게 한다
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const stars = useMemo(() => buildStars(random), [])

  return (
    <div
      aria-hidden="true"
      data-testid="star-field"
      data-bright={bright ? 'true' : 'false'}
      className="group pointer-events-none absolute inset-0 overflow-hidden"
    >
      <div className="absolute inset-y-0 left-[calc(50%-160px)] w-[320px]">
      {stars.map((s) => {
        const tw = !reducedMotion ? s.twinkle : null
        const delay = `${s.bd.toFixed(2)}s`
        const at = placeStar(s.x, s.y, around)
        const style = {
          left: at.x,
          top: at.y,
          width: s.size,
          height: s.size,
          marginLeft: -s.size / 2,
          marginTop: -s.size / 2,
          opacity: 'var(--o)',
          '--o0': s.o0.toFixed(2),
          '--ob': s.ob.toFixed(2),
          '--sz': `${s.size}px`,
          // 별마다 다른 순간에 밝아지고 공이 닫히면 기다리지 않고 한꺼번에 어두워진다
          transition: reducedMotion ? 'none' : bright ? `--o 1.4s ease ${delay}, box-shadow 1.4s ease ${delay}` : '--o .4s ease, box-shadow .4s ease',
          ...(tw
            ? {
                '--amp': tw.amp.toFixed(2),
                animation: `${tw.shape} ${tw.dur.toFixed(1)}s ease-in-out ${tw.delay.toFixed(1)}s infinite`,
              }
            : {}),
        } as React.CSSProperties
        const dot = s.cross
          ? ''
          : 'rounded-full bg-white shadow-[0_0_calc(var(--sz)*1.5)_rgba(210,200,255,.6)] group-data-[bright=true]:shadow-[0_0_calc(var(--sz)*3)_rgba(220,210,255,.95)]'
        return (
          <i
            key={s.key}
            data-star=""
            className={`absolute [--o:var(--o0)] group-data-[bright=true]:[--o:var(--ob)] ${dot} ${tw ? 'tw' : ''}`}
            style={style}
          >
            {s.cross && (
              <>
                <span className="absolute left-1/2 top-1/2 -ml-[6.5px] -mt-[0.7px] h-[1.4px] w-[13px] bg-[linear-gradient(90deg,transparent,#fff,transparent)]" />
                <span className="absolute left-1/2 top-1/2 -ml-[0.7px] -mt-[6.5px] h-[13px] w-[1.4px] bg-[linear-gradient(transparent,#fff,transparent)]" />
              </>
            )}
          </i>
        )
      })}
      </div>
    </div>
  )
}
