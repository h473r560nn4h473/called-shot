import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { deletePost, fetchPost, votePost } from '@/api/post'
import { useAuth } from '@/auth/useAuth'
import { useRequireLogin } from '@/auth/useRequireLogin'
import CommentThread from '@/components/comments/CommentThread'
import PageHeader from '@/components/PageHeader'
import NotFoundPage from '@/pages/NotFoundPage'
import ReportDialog from '@/components/ReportDialog'
import { Alert, Badge, Card, Spinner } from '@/components/ui'
import VoteButtons from '@/components/VoteButtons'
import { formatDay } from '@/lib/format'
import type { PostDetail, VoteType } from '@/types/content'

export default function PostDetailPage() {
  const id = Number(useParams().id)
  const detail = useQuery({ queryKey: ['posts', 'detail', id], queryFn: () => fetchPost(id), enabled: Number.isFinite(id) })

  // 번호가 아닌 주소는 물어볼 것이 없어 끝없이 기다리게 된다
  if (!Number.isFinite(id)) return <NotFoundPage />
  return (
    <>
      <PageHeader title="교신" back />
      <div className="space-y-3 px-3.5 pb-6 lg:mx-auto lg:max-w-[900px] lg:px-0">
        {detail.isPending && <Spinner />}
        {detail.isError && <Alert>{getErrorMessage(detail.error, '서신을 찾을 수 없어요.')}</Alert>}
        {detail.data && <PostBody key={detail.data.id} post={detail.data} />}
      </div>
    </>
  )
}

function PostBody({ post }: { post: PostDetail }) {
  const { me, isAdmin } = useAuth()
  const requireLogin = useRequireLogin()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [voting, setVoting] = useState(false)
  const [reporting, setReporting] = useState(false)
  const [error, setError] = useState<string>()
  const mine = me !== undefined && post.author.id === me.id

  const vote = async (type: VoteType) => {
    if (!requireLogin()) return
    setVoting(true)
    setError(undefined)
    try {
      const result = await votePost(post.id, type)
      // 화면은 늘 받아 둔 글에서 그린다(세션이 돌아와 다시 받으면 그 값을 따른다)
      queryClient.setQueryData<PostDetail>(['posts', 'detail', post.id], (old) => old && { ...old, ...result })
    }
    catch (e) {
      setError(getErrorMessage(e, '추천하지 못했어요.'))
    }
    finally {
      setVoting(false)
    }
  }

  const remove = async () => {
    if (!window.confirm('서신을 지울까요?')) return
    try {
      await deletePost(post.id)
      await queryClient.invalidateQueries({ queryKey: ['posts'] })
      await queryClient.invalidateQueries({ queryKey: ['me', 'posts'] })
      navigate('/board', { replace: true })
    }
    catch (e) {
      setError(getErrorMessage(e, '서신을 지우지 못했어요.'))
    }
  }

  return (
    <>
      {post.hidden && <Alert>신고가 쌓여 숨겨진 서신이에요. 지금은 나만 볼 수 있어요.</Alert>}
      <Card className="p-4 lg:p-6">
        <div className="flex items-center gap-1.5">
          {post.type === 'NOTICE' && <Badge tone="notice">공지</Badge>}
          <h1 className="text-xl font-bold break-words">{post.title}</h1>
        </div>
        <div className="mt-2 flex items-center gap-2 border-b border-line pb-3 text-xs text-muted">
          <b className="text-text">{post.author.nickname}</b>
          <span>{formatDay(post.createdAt)}</span>
          <span>조회 {post.viewCount}</span>
        </div>
        {/* 본문은 서버가 저장할 때 허용한 태그(p·br·strong·em·목록·링크·이미지)만 남겨 둔 HTML 이다 */}
        <div className="post-body mt-4 text-[15px] leading-relaxed break-words" dangerouslySetInnerHTML={{ __html: post.contentHtml }} />
        <div className="mt-5 flex items-center gap-2">
          <VoteButtons upCount={post.upCount} downCount={post.downCount} myVote={post.myVote} busy={voting} onVote={(type) => void vote(type)} />
          <span className="ml-auto flex gap-3 text-xs text-muted">
            {mine ? (
              <>
                <Link to={`/board/${post.id}/edit`}>고치기</Link>
                <button type="button" onClick={() => void remove()}>지우기</button>
              </>
            ) : !isAdmin && (
              <button type="button" aria-label="서신 신고" onClick={() => requireLogin() && setReporting(true)}>신고</button>
            )}
          </span>
        </div>
        {error && <p className="mt-1 text-xs text-bad">{error}</p>}
      </Card>
      {/* 숨겨진 글의 댓글은 서버가 보여 주지 않는다 */}
      {!post.hidden && (
        <Card className="p-4">
          <h2 className="mb-3 text-sm font-bold">답신 {post.commentCount}</h2>
          <CommentThread target={{ kind: 'posts', id: post.id }} notice={post.type === 'NOTICE'} />
        </Card>
      )}
      {reporting && <ReportDialog targetType="POST" targetId={post.id} onClose={() => setReporting(false)} />}
    </>
  )
}
