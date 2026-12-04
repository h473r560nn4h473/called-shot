import { useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { myComments, myMenuSubmissions, myPosts, myReviews } from '@/api/me'
import { myStoreReports } from '@/api/storeReport'
import { useAuth } from '@/auth/useAuth'
import MiniBall from '@/components/MiniBall'
import PageHeader from '@/components/PageHeader'
import Pager from '@/components/Pager'
import { Alert, Badge, Button, Card, Spinner, StatusPill } from '@/components/ui'
import { providerLabel } from '@/lib/validation'
import { formatDay } from '@/lib/format'

const LINK_ERRORS: Record<string, string> = {
  'in-use': '이미 다른 회원에게 연결된 외부 계정이에요.',
  'already-linked': '이미 연동된 서비스예요. 해제한 뒤 다시 연동해 주세요.',
  admin: '관리자 계정은 외부 계정을 연동할 수 없어요.',
  unavailable: '연동을 마치지 못했어요. 광고 차단 확장을 쓰고 있다면 끄고 다시 시도해 주세요.',
}

/** 로그인이 필요한 화면에서 쓴다. */
/**
 * 점등은 했지만 내 정보를 받지 못했을 때 스피너 자리에 그린다.
 * 머리글은 부르는 쪽이 스피너일 때와 같은 자리에 둔다. 머리글까지 새로 그리면 그때마다 내 정보를 다시 물어 끝없이 되풀이한다.
 */
export function MeLoadError({ onRetry }: { onRetry: () => void }) {
  return (
    <div className="narrow space-y-3 px-4 py-6">
      <Alert>내 정보를 불러오지 못했어요.</Alert>
      <Button variant="sub" className="w-full" onClick={onRetry}>다시 받기</Button>
    </div>
  )
}

export function LoginPrompt({ next, title }: { next: string; title: string }) {
  // 앱을 열며 로그인을 되살리는 중이면 점등 안내 대신 기다린다(회원에게 점등 안내가 잠깐 비치지 않게)
  const { loading } = useAuth()
  if (loading) return <><PageHeader title={title} /><Spinner /></>
  return (
    <>
      <PageHeader title={title} />
      <div className="px-6 py-14 text-center">
        <p className="font-sans text-xl text-text">점등이 필요해요</p>
        <Link to={`/login?next=${encodeURIComponent(next)}`} className="mt-5 inline-block rounded-md bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] px-6 py-2.5 text-sm font-bold text-white shadow-[0_0_14px_rgba(130,100,255,.35)]">
          점등
        </Link>
      </div>
    </>
  )
}

export default function MePage() {
  const { me, isLoggedIn, isAdmin, loading, logout, meFailed, reloadMe } = useAuth()
  const [params, setParams] = useSearchParams()
  const reviewPage = pageNumber(params.get('reviewPage'))
  const postPage = pageNumber(params.get('postPage'))
  const commentPage = pageNumber(params.get('commentPage'))
  const reviews = useQuery({ queryKey: ['me', 'reviews', 'list', reviewPage], queryFn: () => myReviews(reviewPage), enabled: isLoggedIn })
  const posts = useQuery({ queryKey: ['me', 'posts', 'list', postPage], queryFn: () => myPosts(postPage), enabled: isLoggedIn })
  const comments = useQuery({ queryKey: ['me', 'comments', 'list', commentPage], queryFn: () => myComments(commentPage), enabled: isLoggedIn })
  // 활동 수는 첫 쪽에 딸려 오는 전체 개수만 쓴다
  const menuSubmissions = useQuery({ queryKey: ['me', 'menu-submissions', 'count'], queryFn: () => myMenuSubmissions(0, 1), enabled: isLoggedIn })
  const storeReports = useQuery({ queryKey: ['me', 'store-reports', 'count'], queryFn: () => myStoreReports(0), enabled: isLoggedIn })

  // 한 화면에 목록이 셋이라 쪽을 넘겨도 보던 자리에 둔다
  const turnPage = (key: string, page: number) => setParams((current) => {
    const next = new URLSearchParams(current)
    if (page === 0) next.delete(key)
    else next.set(key, String(page))
    return next
  }, { preventScrollReset: true })

  if (!isLoggedIn) return <LoginPrompt next="/me" title="성좌" />
  if (loading || !me) return <><PageHeader title="성좌" />{meFailed ? <MeLoadError onRetry={reloadMe} /> : <Spinner />}</>

  const linked = params.get('linked')
  const linkError = LINK_ERRORS[params.get('linkError') ?? '']
  return (
    <>
      <PageHeader title="성좌">
        <div className="mt-3 flex items-center gap-3.5">
          {me.profileImageUrl
            ? <img src={me.profileImageUrl} alt="" className="h-15 w-15 rounded-full border-2 border-line object-cover" />
            : <MiniBall size={60} />}
          <div>
            <p className="text-lg font-bold">{me.nickname}</p>
            {me.email && <p className="text-xs text-muted">{me.email}</p>}
            <div className="mt-1.5 flex flex-wrap gap-1.5">
              {me.hasPassword && <span className="rounded-[4px] border border-line bg-glass-strong px-2 py-0.5 text-[11px] text-muted">전자우편</span>}
              {me.socialProviders.map((p) => <span key={p} className="rounded-[4px] border border-line bg-glass-strong px-2 py-0.5 text-[11px] text-muted">{providerLabel(p)} 연동</span>)}
              {isAdmin && <Badge tone="notice">관리자</Badge>}
            </div>
          </div>
        </div>
      </PageHeader>

      {/* 넓은 화면에서는 메뉴를 왼쪽 칸에 두고 나머지를 오른쪽 칸에 둔다 */}
      <div className="space-y-3.5 px-3.5 pb-6 wide lg:grid lg:grid-cols-[260px_1fr] lg:items-start lg:gap-5 lg:space-y-0 lg:px-6 lg:*:col-start-2">
        {linked && <Alert tone="info">{providerLabel(linked)} 연동을 마쳤어요.</Alert>}
        {linkError && <Alert>{linkError}</Alert>}

        {/* 관리자는 후기·제보를 하지 않으므로 활동 수와 내 후기를 두지 않는다 */}
        {!isAdmin && (
          <>
            <Card className="py-3">
              <ul aria-label="활동" className="grid grid-cols-3 text-center">
                <li><b className="block text-base text-text">{reviews.data?.totalElements ?? '-'}</b><span className="text-[11.5px] text-muted">후기</span></li>
                <li><b className="block text-base text-text">{menuSubmissions.data?.totalElements ?? '-'}</b><span className="text-[11.5px] text-muted">품목 제보</span></li>
                <li><b className="block text-base text-text">{storeReports.data?.totalElements ?? '-'}</b><span className="text-[11.5px] text-muted">가게 제보</span></li>
              </ul>
            </Card>

            <Card>
              <h2 className="px-4 pt-3.5 pb-1.5 text-sm font-bold">내 후기</h2>
              {reviews.isPending && <Spinner label="내 후기를 불러오는 중" />}
              {reviews.isError && <div className="px-4 pb-4"><Alert>{getErrorMessage(reviews.error, '내 후기를 불러오지 못했어요.')}</Alert></div>}
              {reviews.data?.content.length === 0 && <p className="px-4 pb-4 text-sm text-muted">아직 쓴 후기가 없어요.</p>}
              {reviews.data?.content.map((r) => (
                <div key={r.id} className="border-t border-line px-4 py-3 first-of-type:border-t-0">
                  <div className="flex items-center justify-between gap-2 text-sm">
                    <Link to={`/restaurants/${r.restaurantId}`} className="truncate">{r.restaurantName}</Link>
                    <span className="flex shrink-0 items-center gap-2">
                      {/* 대기·반려된 리뷰는 가게 화면에 보이지 않으므로 여기서 고치러 간다 */}
                      {r.status !== 'APPROVED' && !r.hidden && (
                        <Link to={`/reviews/${r.id}/edit`} state={{ review: r }} className="text-xs text-sky">고치기</Link>
                      )}
                      <StatusPill status={r.status} hidden={r.hidden} />
                    </span>
                  </div>
                  {r.status === 'REJECTED' && r.rejectReason
                    ? <p className="mt-1.5 rounded-[4px] border border-[rgba(255,110,90,.4)] bg-[rgba(255,110,90,.12)] px-2 py-1.5 text-xs text-bad">반려 사유: {r.rejectReason}</p>
                    : <p className="mt-0.5 text-xs text-muted">{'★'.repeat(r.rating)} · {r.visitDate}</p>}
                </div>
              ))}
              {reviews.data && <div className="py-3"><Pager page={reviewPage} totalPages={reviews.data.totalPages} onChange={(page) => turnPage('reviewPage', page)} /></div>}
            </Card>
          </>
        )}

        <Card>
          <h2 className="px-4 pt-3.5 pb-1.5 text-sm font-bold">내 서신</h2>
          {posts.isPending && <Spinner label="내 서신을 불러오는 중" />}
          {posts.isError && <div className="px-4 pb-4"><Alert>{getErrorMessage(posts.error, '내 서신을 불러오지 못했어요.')}</Alert></div>}
          {posts.data?.content.length === 0 && <p className="px-4 pb-4 text-sm text-muted">아직 쓴 서신이 없어요.</p>}
          {posts.data?.content.map((p) => (
            <Link key={p.id} to={`/board/${p.id}`} className="flex items-center justify-between border-t border-line px-4 py-3 text-sm first-of-type:border-t-0">
              <span className="truncate">{p.title}</span>
              {p.hidden && <StatusPill status="APPROVED" hidden />}
            </Link>
          ))}
          {posts.data && <div className="py-3"><Pager page={postPage} totalPages={posts.data.totalPages} onChange={(page) => turnPage('postPage', page)} /></div>}
        </Card>

        <Card>
          <h2 className="px-4 pt-3.5 pb-1.5 text-sm font-bold">내 답신</h2>
          {comments.isPending && <Spinner label="내 답신을 불러오는 중" />}
          {comments.isError && <div className="px-4 pb-4"><Alert>{getErrorMessage(comments.error, '내 답신을 불러오지 못했어요.')}</Alert></div>}
          {comments.data?.content.length === 0 && <p className="px-4 pb-4 text-sm text-muted">아직 쓴 답신이 없어요.</p>}
          {comments.data?.content.map((comment) => (
            <div key={comment.id} className="border-t border-line px-4 py-3 text-sm first-of-type:border-t-0">
              <p className="whitespace-pre-wrap break-words">{comment.content}</p>
              <div className="mt-1.5 flex items-center justify-between gap-2 text-xs text-muted">
                {comment.targetLabel !== null
                  ? <Link to={comment.targetType === 'POST' ? `/board/${comment.targetId}` : `/restaurants/${comment.restaurantId}`} className="truncate text-sky">
                      {comment.targetLabel}{comment.targetType === 'REVIEW' ? ' 후기' : ''}
                    </Link>
                  : <span>원문을 볼 수 없어요.</span>}
                <span className="shrink-0">{formatDay(comment.createdAt)}{comment.hidden && ' · 숨김'}</span>
              </div>
            </div>
          ))}
          {comments.data && <div className="py-3"><Pager page={commentPage} totalPages={comments.data.totalPages} onChange={(page) => turnPage('commentPage', page)} /></div>}
        </Card>

        <Card className="lg:col-start-1! lg:row-span-7 lg:row-start-1">
          {/* 관리자 계정은 서버에서만 바꾸고 회원 활동도 하지 않으므로 가게 검색만 남긴다 */}
          {(isAdmin ? [['/me/stores', '가게 검색', ICONS.search]] : [
            ['/me/profile', '별명·대표 사진 바꾸기', ICONS.profile],
            ...(me.hasPassword ? [['/me/password', '비밀번호 바꾸기', ICONS.password]] : []),
            ['/me/social', '외부 계정 연동', ICONS.link],
            ['/me/stores', '가게 검색', ICONS.search],
            ['/me/menu-submissions', '품목 등록 신청 내역', ICONS.list],
            ['/me/store-reports', '내 가게 제보', ICONS.pin],
          ]).map(([to, label, icon]) => (
            <Link key={to} to={to} className={`${ROW} first:border-t-0`}>
              <RowIcon d={icon} />{label}<span className="ml-auto text-muted">›</span>
            </Link>
          ))}
          <button type="button" onClick={logout} className={`${ROW} w-full`}>
            <RowIcon d={ICONS.moon} />소등<span className="ml-auto text-muted">›</span>
          </button>
          {!isAdmin && (
            <Link to="/me/withdraw" className={`${ROW} text-bad`}>
              <RowIcon d={ICONS.fade} dashed className="text-bad" />소멸<span className="ml-auto text-muted">›</span>
            </Link>
          )}
        </Card>
      </div>
    </>
  )
}

const ROW = 'flex items-center gap-3 border-t border-line px-4 py-3.5 text-sm'

/** 성좌 목록 줄마다 무엇을 하는 곳인지 짐작하게 하는 선 그림(24칸 기준) */
const ICONS = {
  profile: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM5 20a7 7 0 0 1 14 0',
  password: 'M7 11V8a5 5 0 0 1 10 0v3M5 11h14v9H5ZM12 14.5v2.5',
  link: 'M10 14a4 4 0 0 0 5.7 0l3-3A4 4 0 0 0 13 5.3l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1',
  search: 'M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14ZM16 16l4 4',
  list: 'M9 4h6v3H9ZM7 5.5H5V21h14V5.5h-2M9 11h6M9 15h6',
  pin: 'M12 21s-6-5.5-6-11a6 6 0 0 1 12 0c0 5.5-6 11-6 11ZM12 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Z',
  moon: 'M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5Z',
  fade: 'M12 3c.6 4.8 2.6 6.8 7.5 7.5-4.9.7-6.9 2.7-7.5 7.5-.6-4.8-2.6-6.8-7.5-7.5C9.4 9.8 11.4 7.8 12 3Z',
}

function RowIcon({ d, dashed = false, className = 'text-[#b9b2e8]' }: { d: string; dashed?: boolean; className?: string }) {
  return (
    <svg viewBox="0 0 24 24" className={`h-[18px] w-[18px] shrink-0 ${className}`} fill="none" stroke="currentColor"
         strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={d} strokeDasharray={dashed ? '2 2.6' : undefined} />
    </svg>
  )
}

function pageNumber(value: string | null): number {
  const page = Number(value)
  return Number.isSafeInteger(page) && page >= 0 ? page : 0
}
