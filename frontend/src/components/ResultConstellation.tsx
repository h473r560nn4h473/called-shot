import { Link } from 'react-router'
import { LITTLE_DIPPER } from '@/lib/constellations'

interface Props {
  /** true면 선이 이어지고 링크가 눌린다. false면 흐린 별만 있고 링크는 막힌다. */
  show: boolean
  storeHref: string
  kakaoHref: string
  /** 있으면(메뉴가 등록되지 않은 가게) 북극성에서 두 번째 별이 "품목 제보" 단추가 된다 */
  reportHref?: string
  /** 공 지름. 넓은 화면(340)이면 공이 커진 만큼 판을 아래로 내려 간격을 지킨다 */
  ballSize?: 238 | 340
  /** 움직임 줄이기 설정이면 선·별·링크를 움직임 없이 한꺼번에 보인다 */
  reducedMotion?: boolean
}

const { stars, path, main, kakao } = LITTLE_DIPPER
const REPORT = 'e'

// 선을 긋기 시작하는 때와 선 사이 간격(초)
const START = 0.45
const GAP = 0.26

const SPIKE = 'M0 -9C1 -2 2 -1 9 0C2 1 1 2 0 9C-1 2 -2 1 -9 0C-2 -1 -1 -2 0 -9Z'
// 흐린 별과 작은 별의 반지름
const IDLE_R: Record<string, number> = { P: 1.7, d: 1.0, e: 1.0, z: 1.1, b: 1.4, g: 1.2, h: 1.0 }
const SMALL_R: Record<string, number> = { d: 1.3, e: 1.3, z: 1.4, g: 1.5, h: 1.2 }
const order = Object.keys(stars) as Array<keyof typeof stars>

/** 별이 나타나는 때: 북극성은 첫 선보다 조금 앞이고 나머지는 자기에게 닿는 선보다 조금 앞 */
function starDelay(key: string) {
  if (key === main) return START - 0.05
  const idx = path.findIndex((p) => p.split('-')[1] === key)
  return START + idx * GAP - 0.04
}

/**
 * 공 아래 작은곰자리. 폭 320px·높이 300px 판이며 판은 공(화면) 가운데에 가로로 맞추고 위쪽은 공 중심보다 14px 아래에 둔다.
 * 북극성이 "가게 보기"(같은 탭에서 가게 화면으로)이고 코카브가 "카카오맵"(새 탭)이다. 메뉴가 없으면 북극성에서 두 번째 별이 "품목 제보".
 */
export default function ResultConstellation({ show, storeHref, kakaoHref, reportHref, ballSize = 238, reducedMotion = false }: Props) {
  // 움직임 없이 바로 보일지
  const still = show && reducedMotion
  const lines = path.map((p, i) => {
    const [a, b] = p.split('-') as [keyof typeof stars, keyof typeof stars]
    const [x1, y1] = stars[a]
    const [x2, y2] = stars[b]
    return { d: `M${x1} ${y1} L${x2} ${y2}`, len: Math.ceil(Math.hypot(x2 - x1, y2 - y1)), delay: START + i * GAP }
  })
  const linkBase =
    'absolute leading-none text-[#f4efff] opacity-0 transition-opacity duration-[350ms] active:text-[#ffe39a] [text-shadow:0_0_10px_rgba(190,160,255,.9)]'
  const linkState = show ? 'pointer-events-auto opacity-100' : 'pointer-events-none'
  // 나타날 때만 차례로 번지고 공을 닫기 시작하면(show 가 꺼지면) 선·별처럼 바로 사라진다
  const linkDelay = (delay: string) => (still || !show ? { transition: 'none' } : { transitionDelay: delay })

  return (
    <div data-testid="result-constellation" className="pointer-events-none absolute left-[calc(50%-160px)] top-1/2 z-[5] h-[300px] w-[320px]"
      style={{ marginTop: ballSize / 2 - 105 }}
    >
      <svg viewBox="0 0 320 300" aria-hidden="true" className="absolute left-0 top-0 h-[300px] w-[320px] overflow-visible">
        {lines.map((l) => (
          <path
            key={l.d}
            d={l.d}
            fill="none"
            stroke="rgba(205,190,255,.75)"
            strokeWidth="1.3"
            strokeLinecap="round"
            strokeDasharray={l.len}
            strokeDashoffset={still ? 0 : l.len}
            style={show && !still ? { animation: `constDraw .28s ${l.delay.toFixed(2)}s ease-out forwards` } : undefined}
          />
        ))}
        <g fill="#fff" opacity={0.4}>
          {order.map((k) => (
            <circle key={k} cx={stars[k][0]} cy={stars[k][1]} r={IDLE_R[k]} />
          ))}
        </g>
        {order.map((k) => {
          const [x, y, size] = stars[k]
          const big = k === main || k === kakao
          const report = k === REPORT && reportHref !== undefined
          const style = {
            opacity: still ? 1 : 0,
            transformBox: 'fill-box',
            transformOrigin: 'center',
            transform: still ? 'none' : 'scale(.2)',
            ...(show && !still ? { animation: `constPop .35s ${starDelay(k).toFixed(2)}s cubic-bezier(.3,1.6,.5,1) forwards` } : {}),
          } as React.CSSProperties
          return (
            <g key={k} style={style}>
              {big ? (
                <>
                  <circle cx={x} cy={y} r={k === main ? 13 : 9} fill={k === main ? 'rgba(255,215,122,.16)' : 'rgba(200,190,255,.14)'} />
                  <g transform={`translate(${x} ${y}) scale(${k === main ? 1.15 : 0.7})`}>
                    <path d={SPIKE} fill={k === main ? '#ffe39a' : '#e6e0ff'} />
                  </g>
                </>
              ) : report ? (
                <>
                  <circle cx={x} cy={y} r={8} fill="rgba(140,210,255,.16)" />
                  <g transform={`translate(${x} ${y}) scale(.6)`}>
                    <path d={SPIKE} fill="#bfe6ff" />
                  </g>
                </>
              ) : (
                <circle cx={x} cy={y} r={SMALL_R[k] ?? size * 0.85} fill="#e6e0ff" />
              )}
            </g>
          )
        })}
      </svg>
      <Link
        to={storeHref}
        inert={!show}
        className={`${linkBase} ${linkState} text-[15px] font-bold`}
        style={{ left: 210, top: 148, padding: '10px 8px 10px 26px', ...linkDelay('0.50s') }}
      >
        가게 보기
      </Link>
      <a
        href={kakaoHref}
        target="_blank"
        rel="noopener noreferrer"
        inert={!show}
        className={`${linkBase} ${linkState} text-[13px] font-normal !text-[#ddd6ff] active:!text-[#ffe39a]`}
        style={{ right: 224, top: 146, padding: '10px 22px 10px 8px', ...linkDelay('1.55s') }}
      >
        카카오맵
      </a>
      {reportHref !== undefined && (
        // 아래 여백을 별 아래까지 늘려 별을 눌러도 이 링크가 눌리게 한다(글자 자리는 그대로)
        <Link
          to={reportHref}
          inert={!show}
          className={`${linkBase} ${linkState} -translate-x-1/2 -translate-y-full text-[12px] font-normal !text-[#bfe6ff] active:!text-[#ffe39a]`}
          style={{ left: stars[REPORT][0], top: stars[REPORT][1] + 10, padding: '8px 10px 22px', ...linkDelay('0.80s') }}
        >
          품목 제보
        </Link>
      )}
    </div>
  )
}
