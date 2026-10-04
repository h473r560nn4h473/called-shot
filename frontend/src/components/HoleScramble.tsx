import ScrambleText from '@/components/ScrambleText'

type HoleScrambleProps = {
  frozen: boolean
}

/** 드문 계시: 구멍 속에 메뉴·가격·가게 자리 세 줄이 계속 바뀌는 글자로 떠오른다. 줄마다 글자 수가 적어 구멍 안에 들어간다. */
export default function HoleScramble({ frozen }: HoleScrambleProps) {
  const jitter = frozen ? '' : 'scramble-jitter'
  return (
    <div aria-hidden="true" className="hole-answer absolute top-1/2 left-1/2 w-[104px] -translate-x-1/2 -translate-y-1/2 text-center">
      <b className={`block text-[18px] leading-[1.2] font-bold text-[#f4efff] [text-shadow:0_1px_2px_rgba(0,0,0,.7),0_0_10px_rgba(190,160,255,.8)] ${jitter}`}>
        <ScrambleText length={4} frozen={frozen} />
      </b>
      <span className={`mt-0.5 block text-[11px] leading-[1.2] font-bold text-gold ${jitter}`}>
        <ScrambleText length={4} frozen={frozen} />
      </span>
      <span className={`mt-0.5 block text-[10px] leading-[1.2] text-[#c9bcff] ${jitter}`}>
        <ScrambleText length={5} frozen={frozen} />
      </span>
    </div>
  )
}
