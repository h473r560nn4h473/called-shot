import { useEffect, useState } from 'react'
import { scramble } from '@/lib/rareOracle'

type ScrambleTextProps = {
  length: number
  intervalMs?: number
  /** 움직임을 줄이는 설정이면 처음 만든 글자 그대로 둔다 */
  frozen?: boolean
  className?: string
}

/** 쉬지 않고 바뀌어 끝내 읽히지 않는 글자. 고정폭이라 줄 너비가 흔들리지 않는다. */
export default function ScrambleText({ length, intervalMs = 90, frozen = false, className = '' }: ScrambleTextProps) {
  const [text, setText] = useState(() => scramble(length, Math.random))
  useEffect(() => {
    if (frozen) return
    const id = setInterval(() => setText(scramble(length, Math.random)), intervalMs)
    return () => clearInterval(id)
  }, [length, intervalMs, frozen])
  return (
    <span aria-hidden="true" data-scramble="" className={`font-mono ${className}`}>
      {text}
    </span>
  )
}
