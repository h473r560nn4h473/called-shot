import { useAuth } from '@/auth/useAuth'
import type { VoteResult, VoteType } from '@/types/content'

type Props = VoteResult & {
  busy?: boolean
  onVote: (type: VoteType) => void
}

const SPARKLE = 'M12 2c.6 5.2 2.8 7.4 8 8-5.2.6-7.4 2.8-8 8-.6-5.2-2.8-7.4-8-8 5.2-.6 7.4-2.8 8-8Z'

/** 추천은 빛나는 금색 별이고 비추천은 빛이 꺼진 어두운 별 */
export function VoteStar({ bright, className = 'h-3.5 w-3.5' }: { bright: boolean; className?: string }) {
  return (
    <svg viewBox="0 0 24 20" aria-hidden="true" className={`shrink-0 ${className}`}>
      {bright && <circle cx="12" cy="10" r="8" fill="rgba(255,215,122,.22)" />}
      <path d={SPARKLE} fill={bright ? '#ffd77a' : '#3b3554'} stroke={bright ? '#ffe9b0' : '#7d7699'} strokeWidth="1.2" />
    </svg>
  )
}

/** 추천·비추천 버튼. 내가 누른 쪽이 눌린 상태로 보인다. 관리자는 평가하지 않으므로 개수만 보인다. */
export default function VoteButtons({ upCount, downCount, myVote, busy, onVote }: Props) {
  const { isAdmin } = useAuth()
  const button = (type: VoteType, label: string, count: number) => isAdmin ? (
    <span aria-label={`${label} ${count}`} className="flex items-center gap-1 rounded-md border border-line px-2.5 py-1 text-xs text-muted">
      <VoteStar bright={type === 'UP'} />{count}
    </span>
  ) : (
    <button
      type="button"
      aria-label={`${label} ${count}`}
      aria-pressed={myVote === type}
      disabled={busy}
      onClick={() => onVote(type)}
      className={`flex items-center gap-1 rounded-md border px-2.5 py-1 text-xs ${myVote === type ? 'border-[#8f7cf0] bg-violet/35 font-bold text-white' : 'border-line text-muted'}`}
    >
      <VoteStar bright={type === 'UP'} />{count}
    </button>
  )
  return (
    <div className="flex gap-1.5">
      {button('UP', '추천', upCount)}
      {button('DOWN', '비추천', downCount)}
    </div>
  )
}
