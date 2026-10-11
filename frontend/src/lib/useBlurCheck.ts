import { useState } from 'react'

/**
 * 입력 칸 검사 시점: 치는 동안에는 조용히 있다가 칸을 벗어날 때 처음 검사하고 그 뒤로는 고치는 대로 다시 검사한다.
 * 빈 칸을 지나치기만 했으면 알리지 않는다. 보낼 때는 check() 로 바로 검사해 결과를 보여 준다.
 */
export function useBlurCheck(value: string, rule: (value: string) => string | undefined) {
  const [shown, setShown] = useState(false)
  return {
    error: shown ? rule(value) : undefined,
    onBlur: () => {
      if (value !== '') setShown(true)
    },
    check: () => {
      setShown(true)
      return rule(value)
    },
  }
}
