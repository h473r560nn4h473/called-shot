import { useInfiniteQuery, useQueryClient } from '@tanstack/react-query'
import { useId, useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { deleteComment, editComment, fetchComments, writeComment, type CommentTarget } from '@/api/comment'
import { getErrorMessage } from '@/api/client'
import { useAuth } from '@/auth/useAuth'
import { useRequireLogin } from '@/auth/useRequireLogin'
import ReportDialog from '@/components/ReportDialog'
import { Alert } from '@/components/ui'
import { formatDay } from '@/lib/format'
import { flattenPages } from '@/lib/pages'
import type { Comment } from '@/types/content'

/**
 * 리뷰·게시글 아래 댓글. 댓글마다 답글을 달 수 있고(한 단계) 내 댓글은 고치거나 지울 수 있다.
 * 관리자는 공지 아래에서만 답신하고 신고하지 않는다.
 */
export default function CommentThread({ target, notice = false }: { target: CommentTarget; notice?: boolean }) {
  const { isLoggedIn, isAdmin } = useAuth()
  const canReply = !isAdmin || notice
  const location = useLocation()
  const queryClient = useQueryClient()
  const key = ['comments', target.kind, target.id]
  const list = useInfiniteQuery({
    queryKey: key,
    queryFn: ({ pageParam }) => fetchComments(target, pageParam),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.page + 1 < last.totalPages ? last.page + 1 : undefined),
  })
  const [replyTo, setReplyTo] = useState<number>()
  const [reporting, setReporting] = useState<number>()

  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: key })
    // 리뷰·글 목록의 댓글 수도 바뀐다
    await queryClient.invalidateQueries({ queryKey: [target.kind] })
  }

  const roots = flattenPages(list.data)
  const actions = { replyTo, setReplyTo, setReporting, refresh, target, canReply, canReport: !isAdmin }

  return (
    <div className="space-y-3">
      {list.isError && <Alert>{getErrorMessage(list.error, '답신을 불러오지 못했어요.')}</Alert>}
      {list.isSuccess && roots.length === 0 && <p className="text-sm text-muted">첫 답신을 남겨 보세요.</p>}
      {roots.length > 0 && (
        <ul className="space-y-3">
          {roots.map((root) => (
            <li key={root.id}>
              <CommentRow comment={root} rootId={root.id} {...actions} />
              {(root.replies?.length ?? 0) > 0 && (
                <ul className="mt-2 space-y-2 border-l-2 border-line pl-3">
                  {root.replies!.map((reply) => (
                    <li key={reply.id}><CommentRow comment={reply} rootId={root.id} {...actions} /></li>
                  ))}
                </ul>
              )}
              {replyTo !== undefined && replyOwner(root, replyTo) && (
                <div className="mt-2 pl-3">
                  <CommentForm
                    label="답신에 답신 쓰기"
                    submitLabel="답신 등록"
                    onCancel={() => setReplyTo(undefined)}
                    onSubmit={async (content) => {
                      await writeComment(target, content, replyTo)
                      setReplyTo(undefined)
                      await refresh()
                    }}
                  />
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
      {list.hasNextPage && (
        <button type="button" onClick={() => void list.fetchNextPage()} className="text-sm text-sky">답신 더 보기</button>
      )}
      {!canReply ? null : isLoggedIn ? (
        <CommentForm
          label="답신 쓰기"
          submitLabel="등록"
          onSubmit={async (content) => {
            await writeComment(target, content)
            await refresh()
          }}
        />
      ) : (
        <Link to={`/login?next=${encodeURIComponent(location.pathname + location.search)}`} className="block rounded-md border border-dashed border-line py-2.5 text-center text-sm text-sky">
          점등하고 답신 쓰기
        </Link>
      )}
      {reporting !== undefined && <ReportDialog targetType="COMMENT" targetId={reporting} onClose={() => setReporting(undefined)} />}
    </div>
  )
}

/** 답글 쓰기 칸은 고른 댓글이 속한 루트 댓글 아래에 연다 */
function replyOwner(root: Comment, id: number) {
  return root.id === id || (root.replies ?? []).some((r) => r.id === id)
}

type RowProps = {
  comment: Comment
  rootId: number
  replyTo: number | undefined
  setReplyTo: (id: number | undefined) => void
  setReporting: (id: number) => void
  refresh: () => Promise<void>
  target: CommentTarget
  canReply: boolean
  canReport: boolean
}

function CommentRow({ comment, setReplyTo, setReporting, refresh, canReply, canReport }: RowProps) {
  const { me } = useAuth()
  const requireLogin = useRequireLogin()
  const [editing, setEditing] = useState(false)
  const [error, setError] = useState<string>()

  if (comment.deleted) return <p className="text-sm text-muted">지워진 답신이에요.</p>

  const mine = me !== undefined && comment.author?.id === me.id
  const remove = async () => {
    if (!window.confirm('답신을 지울까요?')) return
    try {
      await deleteComment(comment.id)
      await refresh()
    }
    catch (e) {
      setError(getErrorMessage(e, '답신을 지우지 못했어요.'))
    }
  }

  return (
    <div className="text-sm">
      <div className="flex items-center gap-2 text-xs">
        <b className="text-text">{comment.author?.nickname ?? '알 수 없음'}</b>
        <span className="text-muted">{formatDay(comment.createdAt)}</span>
      </div>
      {editing ? (
        <div className="mt-1.5">
          <CommentForm
            label="답신 고치기"
            submitLabel="저장"
            initial={comment.content ?? ''}
            onCancel={() => setEditing(false)}
            onSubmit={async (content) => {
              await editComment(comment.id, content)
              setEditing(false)
              await refresh()
            }}
          />
        </div>
      ) : (
        <p className="mt-0.5 leading-relaxed break-words whitespace-pre-wrap">
          {comment.mentionNickname && <span className="mr-1 font-bold text-sky">@{comment.mentionNickname}</span>}
          {comment.content}
        </p>
      )}
      {error && <p className="mt-1 text-xs text-bad">{error}</p>}
      {!editing && (
        <div className="mt-1 flex gap-3 text-xs text-muted">
          {canReply && <button type="button" onClick={() => requireLogin() && setReplyTo(comment.id)}>답신</button>}
          {mine ? (
            <>
              <button type="button" onClick={() => setEditing(true)}>수정</button>
              <button type="button" onClick={() => void remove()}>삭제</button>
            </>
          ) : canReport && (
            <button type="button" aria-label="답신 신고" onClick={() => requireLogin() && setReporting(comment.id)}>신고</button>
          )}
        </div>
      )}
    </div>
  )
}

type FormProps = {
  label: string
  submitLabel: string
  initial?: string
  onSubmit: (content: string) => Promise<void>
  onCancel?: () => void
}

function CommentForm({ label, submitLabel, initial = '', onSubmit, onCancel }: FormProps) {
  const [content, setContent] = useState(initial)
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  const id = useId()

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    const trimmed = content.trim()
    if (!trimmed) {
      setError('내용을 적어 주세요.')
      return
    }
    setBusy(true)
    setError(undefined)
    try {
      await onSubmit(trimmed)
      setContent('')
    }
    catch (e) {
      setError(getErrorMessage(e, '답신을 올리지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate>
      <label className="sr-only" htmlFor={id}>{label}</label>
      <div className="flex gap-2">
        <textarea
          id={id}
          rows={1}
          maxLength={1000}
          value={content}
          placeholder={label}
          onChange={(e) => setContent(e.target.value)}
          className="min-h-10 flex-1 resize-y rounded-md border border-line bg-white/5 px-3 py-2 text-sm text-text outline-none placeholder:text-muted focus:border-[#8f7cf0]"
        />
        <button type="submit" disabled={busy} className="rounded-md bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] px-3.5 text-sm font-bold text-white disabled:opacity-50">
          {submitLabel}
        </button>
      </div>
      {error && <p className="mt-1 text-xs text-bad">{error}</p>}
      {onCancel && <button type="button" onClick={onCancel} className="mt-1 text-xs text-muted">취소</button>}
    </form>
  )
}
