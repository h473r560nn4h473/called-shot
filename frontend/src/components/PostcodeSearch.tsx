import { useEffect, useRef } from 'react'
import { loadPostcode, type PostcodeResult } from '@/lib/postcode'

export const POSTCODE_ERROR = '주소 찾기 창을 열지 못했어요. 잠시 뒤 다시 해 주세요.'

type PostcodeSearchProps = {
  onPick: (address: PostcodeResult) => void
  onError: (message: string) => void
  className?: string
}

/** 다음 우편번호 창을 이 자리에 끼워 넣는다. 고른 도로명 주소(없으면 짐작한 도로명이고 그것도 없으면 지번)와 건물 이름만 넘긴다. */
export default function PostcodeSearch({ onPick, onError, className = '' }: PostcodeSearchProps) {
  const container = useRef<HTMLDivElement>(null)
  // 부모가 다시 그려져도 창을 다시 열지 않도록 최신 함수는 ref 로 들고 있는다
  const handlers = useRef({ onPick, onError })
  useEffect(() => {
    handlers.current = { onPick, onError }
  })

  useEffect(() => {
    let alive = true
    loadPostcode().then((Postcode) => {
      if (!alive || !container.current) return
      new Postcode({
        oncomplete: ({ roadAddress, autoRoadAddress, jibunAddress, buildingName }) =>
          handlers.current.onPick({ roadAddress: roadAddress || autoRoadAddress || jibunAddress || '', buildingName }),
        theme: {
          bgColor: '#0d0b20',
          searchBgColor: '#1a153a',
          contentBgColor: '#0d0b20',
          pageBgColor: '#0d0b20',
          textColor: '#ecebff',
          queryTextColor: '#ecebff',
          postcodeTextColor: '#ffd77a',
          emphTextColor: '#ffd77a',
          outlineColor: '#3a3258',
        },
        width: '100%',
        height: '100%',
      }).embed(container.current)
    }).catch(() => {
      if (alive) handlers.current.onError(POSTCODE_ERROR)
    })
    return () => {
      alive = false
    }
  }, [])

  return <div ref={container} className={`h-[420px] overflow-hidden rounded-md border border-line ${className}`} />
}
