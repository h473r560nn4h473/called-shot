import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { fetchDashboard } from '@/api/admin'
import { getErrorMessage } from '@/api/client'
import { Alert, Card, Chip, Spinner } from '@/components/ui'
import type { DailyCount } from '@/types/admin'

export default function AdminDashboardPage() {
  const [days, setDays] = useState<7 | 30>(7)
  const data = useQuery({ queryKey: ['admin', 'dashboard', days], queryFn: () => fetchDashboard(days), placeholderData: keepPreviousData })

  if (data.isPending) return <Spinner />
  if (data.isError) return <Alert>{getErrorMessage(data.error, '대시보드를 불러오지 못했어요.')}</Alert>
  const d = data.data

  return (
    <div className="space-y-3.5">
      <div className="grid grid-cols-2 gap-2.5 lg:grid-cols-4">
        <StatTile label="리뷰 승인 대기" value={d.pendingReviews} to="/admin/reviews" alert={d.pendingReviews > 0} />
        <StatTile label="신고 대기" value={d.pendingReports} to="/admin/reports" alert={d.pendingReports > 0} />
        <StatTile label="공개 리뷰" value={d.publicReviews} />
        <StatTile label="게시글" value={d.posts} />
      </div>

      <div className="flex justify-end gap-1 text-sm" role="group" aria-label="기간">
        {([7, 30] as const).map((n) => (
          <Chip key={n} selected={days === n} onClick={() => setDays(n)} className="px-3 py-1 text-sm">{n}일</Chip>
        ))}
      </div>
      <div className="grid gap-3.5 lg:grid-cols-2">
        <DailyBars title="일별 신규 가입" unit="명" rows={d.dailySignups} />
        <DailyBars title="일별 추천 횟수" unit="번" rows={d.dailyPicks} />
      </div>

      <div className="grid gap-3.5 lg:grid-cols-2">
        <RankList title={`많이 나온 가게 (${d.days}일)`} rows={d.topRestaurants.map((r) => ({ key: r.id, name: r.name, count: r.pickCount, to: `/restaurants/${r.id}` }))} />
        <RankList title={`많이 나온 메뉴 (${d.days}일)`}
                  rows={d.topMenus.map((m) => ({ key: m.id, name: m.name, sub: m.restaurantName, count: m.pickCount, to: `/restaurants/${m.restaurantId}` }))} />
      </div>
    </div>
  )
}

function StatTile({ label, value, to, alert }: { label: string; value: number; to?: string; alert?: boolean }) {
  const body = (
    <>
      <span className="block text-xs text-muted">{label}</span>
      <b className={`mt-1 block text-2xl ${alert ? 'text-gold' : 'text-text'}`}>{value.toLocaleString('ko-KR')}</b>
    </>
  )
  // 처리할 일이 남은 칸은 금색 테두리로 눈에 띄게 한다
  const frame = `rounded-md border bg-glass p-3.5 ${alert ? 'border-gold' : 'border-line'}`
  const mark = alert ? { 'data-highlighted': 'true' } : {}
  return to
    ? <Link to={to} className={frame} {...mark}>{body}</Link>
    : <div className={frame} {...mark}>{body}</div>
}

/**
 * 날짜별 건수 막대(한 가지 값만 그리므로 범례 없이 제목이 이름이다).
 * 막대에 올리면 그날 건수가 뜨고 같은 값을 화면 읽기용 표로도 둔다.
 */
function DailyBars({ title, unit, rows }: { title: string; unit: string; rows: DailyCount[] }) {
  const max = Math.max(1, ...rows.map((r) => r.count))
  const total = rows.reduce((sum, r) => sum + r.count, 0)
  const day = (iso: string) => `${Number(iso.slice(5, 7))}/${Number(iso.slice(8, 10))}`
  return (
    <Card className="p-4">
      <div className="flex items-baseline justify-between">
        <h2 className="text-sm font-bold">{title}</h2>
        <span className="text-xs text-muted">합계 {total.toLocaleString('ko-KR')}{unit}</span>
      </div>
      <div aria-hidden="true" className="mt-3 flex h-32 items-end gap-[2px] border-b border-line">
        {rows.map((r) => (
          <div key={r.date} title={`${day(r.date)} · ${r.count}${unit}`} className="group relative flex h-full flex-1 items-end">
            <div className="w-full rounded-t-[4px] bg-violet group-hover:bg-violet-dark" style={{ height: `${(r.count / max) * 100}%`, minHeight: r.count > 0 ? 2 : 0 }} />
            <span className="pointer-events-none absolute bottom-full left-1/2 z-10 mb-1 hidden -translate-x-1/2 rounded-sm bg-night px-1.5 py-0.5 text-[11px] whitespace-nowrap text-text group-hover:block">
              {day(r.date)} · {r.count}{unit}
            </span>
          </div>
        ))}
      </div>
      <div aria-hidden="true" className="mt-1 flex justify-between text-[11px] text-muted">
        <span>{rows[0] && day(rows[0].date)}</span>
        <span>{rows.length > 0 && day(rows[rows.length - 1].date)}</span>
      </div>
      {/* 표 제목(caption)은 표 상자 밖에 그려져 표에 건 숨김을 빠져나오므로 감싼 상자를 숨긴다 */}
      <div className="sr-only">
        <table>
          <caption>{title}</caption>
          <tbody>{rows.map((r) => <tr key={r.date}><th>{r.date}</th><td>{r.count}{unit}</td></tr>)}</tbody>
        </table>
      </div>
    </Card>
  )
}

function RankList({ title, rows }: { title: string; rows: { key: number; name: string; sub?: string; count: number; to: string }[] }) {
  return (
    <Card>
      <h2 className="px-4 pt-3.5 pb-1.5 text-sm font-bold">{title}</h2>
      {rows.length === 0 ? <p className="px-4 pb-4 text-sm text-muted">아직 나온 기록이 없어요.</p> : (
        <ol>
          {rows.map((r, i) => (
            <li key={r.key} className="border-t border-line">
              <Link to={r.to} className="flex items-center gap-3 px-4 py-2.5 text-sm">
                <span className="w-5 text-right text-xs font-bold text-gold">{i + 1}</span>
                <span className="min-w-0 flex-1 truncate">{r.name}{r.sub && <span className="ml-1.5 text-xs text-muted">{r.sub}</span>}</span>
                <span className="text-xs text-muted">나온 횟수 {r.count.toLocaleString('ko-KR')}번</span>
              </Link>
            </li>
          ))}
        </ol>
      )}
    </Card>
  )
}
