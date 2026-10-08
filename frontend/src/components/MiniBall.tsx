import { useId } from 'react'
import { LOGO_BOX, logoBallMarkup } from '@/lib/logoBall'

/**
 * 작은 무한 공 로고: 흰 칠이 왼쪽 위로 비껴 보이는 검은 공과 ∞ 기호. 그림 파일 없이 SVG 로 그리며
 * 사이트 아이콘과 같은 그림을 쓴다.
 */
export default function MiniBall({ size = 28, className = '' }: { size?: number; className?: string }) {
  // 한 화면에 공이 여러 개여도 그라데이션 이름이 겹치지 않게 한다
  const id = `mb${useId().replace(/[^a-zA-Z0-9_-]/g, '')}`
  return (
    <span
      aria-hidden="true"
      className={`relative inline-block shrink-0 rounded-full shadow-[0_0_12px_rgba(150,120,255,.45)] ${className}`}
      style={{ width: size, height: size }}
    >
      <svg viewBox={`0 0 ${LOGO_BOX} ${LOGO_BOX}`} width={size} height={size} className="block" dangerouslySetInnerHTML={{ __html: logoBallMarkup(id) }} />
    </span>
  )
}
