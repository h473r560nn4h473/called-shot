import { useEffect } from 'react'

/** 이전·다음 쪽 버튼. 쪽이 하나뿐이면 그리지 않는다. page 는 0부터. */
export default function Pager({ page, totalPages, onChange }: { page: number; totalPages: number; onChange: (page: number) => void }) {
  // 보던 쪽의 마지막 항목이 처리돼 쪽 수가 줄면 빈 쪽에 머물지 않고 남은 마지막 쪽으로 돌아간다
  useEffect(() => {
    if (page > 0 && page >= totalPages) onChange(Math.max(0, totalPages - 1))
  }, [page, totalPages, onChange])

  if (totalPages <= 1) return null
  return (
    <nav aria-label="쪽 넘기기" className="flex items-center justify-center gap-4 text-sm">
      <button type="button" disabled={page === 0} onClick={() => onChange(page - 1)} className="text-sky disabled:text-muted/50">이전 쪽</button>
      <span className="text-muted">{page + 1} / {totalPages}</span>
      <button type="button" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)} className="text-sky disabled:text-muted/50">다음 쪽</button>
    </nav>
  )
}
