import type { VoteResult, VoteType } from '@/types/content'

type Props = VoteResult & {
  busy?: boolean
  onVote: (type: VoteType) => void
}

/** 추천·비추천 버튼. 내가 누른 쪽이 눌린 상태로 보인다. */
export default function VoteButtons({ upCount, downCount, myVote, busy, onVote }: Props) {
  const button = (type: VoteType, label: string, icon: string, count: number) => (
    <button
      type="button"
      aria-label={`${label} ${count}`}
      aria-pressed={myVote === type}
      disabled={busy}
      onClick={() => onVote(type)}
      className={`flex items-center gap-1 rounded-md border px-2.5 py-1 text-xs ${myVote === type ? 'border-[#8f7cf0] bg-violet/35 font-bold text-white' : 'border-line text-muted'}`}
    >
      <span aria-hidden="true">{icon}</span>{count}
    </button>
  )
  return (
    <div className="flex gap-1.5">
      {button('UP', '추천', '👍', upCount)}
      {button('DOWN', '비추천', '👎', downCount)}
    </div>
  )
}
