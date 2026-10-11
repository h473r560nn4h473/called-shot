import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { listPosts } from '@/api/post'
import PageHeader from '@/components/PageHeader'
import Pager from '@/components/Pager'
import { Alert, Badge, Button, Card, Spinner } from '@/components/ui'
import { VoteStar } from '@/components/VoteButtons'
import { formatDay } from '@/lib/format'
import type { PostSearchField, PostSummary } from '@/types/content'

const FIELDS: { value: PostSearchField; label: string }[] = [
  { value: 'title_content', label: '제목+내용' },
  { value: 'title', label: '제목' },
  { value: 'author', label: '발신인' },
]

/** 교신 목록. 검색어·범위·쪽은 주소에 담아 뒤로 가기로 돌아와도 그대로다. */
export default function BoardPage() {
  const [params, setParams] = useSearchParams()
  const q = params.get('q')?.trim() || undefined
  const field = (params.get('field') as PostSearchField | null) ?? 'title_content'
  const page = Math.max(0, Number(params.get('page')) || 0)
  const list = useQuery({
    queryKey: ['posts', 'list', q, field, page],
    queryFn: () => listPosts({ q, field, page }),
    placeholderData: keepPreviousData,
  })

  const go = (next: { q?: string; field?: PostSearchField; page?: number }) => {
    const merged = { q, field, page, ...next }
    const search = new URLSearchParams()
    if (merged.q) search.set('q', merged.q)
    if (merged.field !== 'title_content') search.set('field', merged.field)
    if (merged.page) search.set('page', String(merged.page))
    setParams(search)
  }

  const posts = list.data?.posts
  return (
    <>
      <PageHeader title="교신" />
      {/* 글쓰기는 오른쪽 아래에 떠 있는 보라 동그라미 하나. 넓은 화면 전까지는 가운데 480px 칸의 오른쪽 아래이자 탭 위에 둔다. */}
      <Link to="/board/new" aria-label="서신 쓰기"
            className="fixed right-[max(1rem,calc(50%-240px+1rem))] bottom-[calc(5rem+env(safe-area-inset-bottom))] z-20 grid h-[50px] w-[50px] place-items-center rounded-full bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] text-[22px] text-white shadow-[0_0_18px_rgba(130,100,255,.6),0_6px_14px_rgba(0,0,0,.5)] lg:right-8 lg:bottom-8">
        <span aria-hidden="true">✎</span>
      </Link>
      {/* 마지막 글과 쪽 넘김이 떠 있는 글쓰기 단추에 가리지 않게 아래를 비운다 */}
      <div className="space-y-3 px-3.5 pb-24 lg:mx-auto lg:pb-6 lg:max-w-[900px] lg:px-0">
        <SearchForm key={`${q}|${field}`} q={q ?? ''} field={field} onSearch={(nq, nf) => go({ q: nq || undefined, field: nf, page: 0 })} />
        {list.isPending && <Spinner />}
        {list.isError && <Alert>{getErrorMessage(list.error, '서신을 불러오지 못했어요.')}</Alert>}
        {list.data && (
          <Card className="overflow-hidden">
            <ul>
              {list.data.pinned.map((p) => <PostRow key={`pin-${p.id}`} post={p} />)}
              {posts?.content.map((p) => <PostRow key={p.id} post={p} />)}
            </ul>
            {list.data.pinned.length === 0 && posts?.content.length === 0 && (
              <p className="p-6 text-center text-sm text-muted">{q ? '찾는 서신이 없어요.' : '아직 서신이 없어요. 첫 서신을 써 보세요.'}</p>
            )}
          </Card>
        )}
        {posts && <Pager page={page} totalPages={posts.totalPages} onChange={(next) => go({ page: next })} />}
      </div>
    </>
  )
}

function SearchForm({ q, field, onSearch }: { q: string; field: PostSearchField; onSearch: (q: string, field: PostSearchField) => void }) {
  const [query, setQuery] = useState(q)
  const [scope, setScope] = useState(field)
  const submit = (event: FormEvent) => {
    event.preventDefault()
    onSearch(query.trim(), scope)
  }
  return (
    <form role="search" onSubmit={submit} className="flex gap-2">
      <label htmlFor="board-field" className="sr-only">검색 범위</label>
      <select id="board-field" value={scope} onChange={(e) => setScope(e.target.value as PostSearchField)}
              className="rounded-md border border-line bg-glass-strong px-2 text-sm text-text">
        {FIELDS.map((f) => <option key={f.value} value={f.value}>{f.label}</option>)}
      </select>
      <label htmlFor="board-query" className="sr-only">검색어</label>
      <input id="board-query" value={query} maxLength={50} onChange={(e) => setQuery(e.target.value)} placeholder="검색어"
             className="min-w-0 flex-1 rounded-md border border-line bg-white/5 px-3 py-2 text-sm text-text outline-none placeholder:text-muted focus:border-[#8f7cf0]" />
      <Button type="submit" className="!px-3.5 !py-2 !text-sm">검색</Button>
    </form>
  )
}

/** 본문에 사진이 있으면 불이 켜지고(하늘색 빛) 없으면 어둡게 자리만 지킨다 */
function ImageMark({ lit }: { lit: boolean }) {
  return (
    <svg viewBox="0 0 24 24" role={lit ? 'img' : undefined} aria-label={lit ? '사진 있음' : undefined} aria-hidden={lit ? undefined : true}
         className={`h-4 w-4 shrink-0 ${lit ? 'text-[#bfe6ff] drop-shadow-[0_0_4px_rgba(140,210,255,.8)]' : 'text-white/15'}`}
         fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round">
      <rect x="3.5" y="5" width="17" height="14" rx="2" />
      <path d="M3.5 16l5-4.5 4 3.5 3-2.5 5 4" />
      <circle cx="15.5" cy="9.5" r="1.4" />
    </svg>
  )
}

/** 글 한 줄. 휴대폰 폭에서는 두 줄로 놓고 넓은 화면에서는 제목·글쓴이·추천·날짜 열로 놓는다. */
function PostRow({ post }: { post: PostSummary }) {
  const notice = post.type === 'NOTICE'
  return (
    <li className={`border-t border-line first:border-t-0 ${post.pinned ? 'bg-glass-strong' : ''}`}>
      <Link to={`/board/${post.id}`}
            className="block px-4 py-3 text-sm text-text lg:grid lg:grid-cols-[1fr_110px_70px_80px] lg:items-center lg:gap-2">
        <span className="flex min-w-0 items-center gap-1.5">
          <ImageMark lit={post.hasImage} />
          {notice && <Badge tone="notice" className="shrink-0">공지</Badge>}
          <span className={`truncate ${notice ? 'font-bold' : ''}`}>{post.title}</span>
          {post.commentCount > 0 && (
            <span aria-label={`답신 ${post.commentCount}개`} className="shrink-0 text-xs font-bold text-pink">{post.commentCount}</span>
          )}
        </span>
        <span className="mt-1 flex gap-2 text-xs text-muted lg:contents">
          <span className="truncate lg:text-right">{post.author.nickname}</span>
          <span className="flex items-center gap-1 lg:justify-end"><VoteStar bright className="h-3 w-3" />{post.upCount}</span>
          <span className="lg:text-right">{formatDay(post.createdAt)}</span>
        </span>
      </Link>
    </li>
  )
}
