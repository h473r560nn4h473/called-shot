import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useLayoutEffect, useRef, useState, type FormEvent, type SyntheticEvent } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { getErrorMessage, sendErrorMessage } from '@/api/client'
import { editPost, fetchPost, uploadPostImage, writePost } from '@/api/post'
import { useAuth } from '@/auth/useAuth'
import PageHeader from '@/components/PageHeader'
import { Alert, Button, Card, Field, Spinner } from '@/components/ui'
import {
  composeHtml, emptyBlocks, imageCount, insertImages, isEmpty, moveImage, parseHtml, removeImage, type Block,
} from '@/lib/postContent'
import { TOO_LARGE_IMAGE, withinSize } from '@/lib/upload'
import { useLeaveGuard } from '@/lib/useLeaveGuard'
import { LoginPrompt } from '@/pages/me/MePage'
import type { PostDetail } from '@/types/content'

const MAX_IMAGES = 10

/** 글 칸 높이를 글 길이에 맞춰 늘려서 칸 안에 따로 스크롤이 생기지 않게 한다 */
function growToFit(el: HTMLTextAreaElement) {
  el.style.height = 'auto'
  el.style.height = `${el.scrollHeight + 2}px`
}

/** 글쓰기(/board/new)와 고치기(/board/:id/edit). */
export default function PostFormPage() {
  const params = useParams()
  const location = useLocation()
  const { isLoggedIn, isAdmin } = useAuth()
  const id = params.id ? Number(params.id) : undefined
  const existing = useQuery({ queryKey: ['posts', 'detail', id], queryFn: () => fetchPost(id!), enabled: isLoggedIn && id !== undefined })
  const title = id === undefined ? '서신 쓰기' : '서신 고치기'

  if (!isLoggedIn) return <LoginPrompt next={location.pathname} title={title} />
  if (id !== undefined && !existing.data) {
    return <><PageHeader title={title} back />{existing.isError ? <div className="narrow px-4"><Alert>{getErrorMessage(existing.error)}</Alert></div> : <Spinner />}</>
  }
  return <PostForm key={existing.data?.id ?? 'new'} title={title} post={existing.data} isAdmin={isAdmin} />
}

function PostForm({ title, post, isAdmin }: { title: string; post?: PostDetail; isAdmin: boolean }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [heading, setHeading] = useState(post?.title ?? '')
  const [blocks, setBlocks] = useState<Block[]>(() => (post ? parseHtml(post.contentHtml) : emptyBlocks()))
  const [initialHtml] = useState(() => composeHtml(blocks))
  // 관리자는 공지만 쓰고 회원은 일반 서신만 쓴다
  const notice = post ? post.type === 'NOTICE' : isAdmin
  const [pinned, setPinned] = useState(post?.pinned ?? false)
  const [errors, setErrors] = useState<{ title?: string; body?: string; image?: string; form?: string }>({})
  const [busy, setBusy] = useState(false)
  const [uploading, setUploading] = useState(false)
  // 사진 넣기 단추를 누르면 글 칸의 포커스가 빠지므로 마지막 커서 자리를 기억해 두었다가 그 자리에 넣는다
  const caret = useRef<{ key: string; pos: number } | undefined>(undefined)
  const photos = imageCount(blocks)
  const allowLeave = useLeaveGuard(heading !== (post?.title ?? '') || composeHtml(blocks) !== initialHtml)
  const blocksBox = useRef<HTMLDivElement>(null)
  // 사진을 넣어 글이 나뉘거나 합쳐져도 모든 칸의 높이를 글에 맞춘다
  useLayoutEffect(() => {
    blocksBox.current?.querySelectorAll('textarea').forEach(growToFit)
  }, [blocks])

  const remember = (blockKey: string) => (e: SyntheticEvent<HTMLTextAreaElement>) => {
    caret.current = { key: blockKey, pos: e.currentTarget.selectionStart }
  }

  const addImages = async (files: FileList | null) => {
    if (!files) return
    setUploading(true)
    const { ok, tooLarge } = withinSize(Array.from(files))
    setErrors((e) => ({ ...e, image: tooLarge ? TOO_LARGE_IMAGE : undefined }))
    const urls: string[] = []
    try {
      for (const file of ok.slice(0, MAX_IMAGES - photos)) {
        urls.push((await uploadPostImage(file)).url)
      }
    }
    catch (e) {
      setErrors((prev) => ({ ...prev, image: sendErrorMessage(e, '사진이 들어가지 않았다면 다시 넣어 주세요.', '사진을 올리지 못했어요.') }))
    }
    finally {
      // 자리를 먼저 꺼내 둔다(setBlocks 의 함수는 나중에 불리므로 그때는 이미 지워져 있다)
      const at = caret.current
      caret.current = undefined
      if (urls.length) setBlocks((prev) => insertImages(prev, urls, at))
      setUploading(false)
    }
  }

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    const found = {
      title: heading.trim() === '' ? '제목을 적어 주세요.' : undefined,
      body: isEmpty(blocks) ? '본문을 적어 주세요.' : undefined,
    }
    setErrors(found)
    if (found.title || found.body) return
    const contentHtml = composeHtml(blocks)
    // 고정은 공지에만 할 수 있다
    const pin = notice && pinned
    setBusy(true)
    try {
      const saved = post
        ? await editPost(post.id, { title: heading.trim(), contentHtml, pinned: pin })
        : await writePost({ type: notice ? 'NOTICE' : 'GENERAL', title: heading.trim(), contentHtml, pinned: pin })
      await queryClient.invalidateQueries({ queryKey: ['posts'] })
      await queryClient.invalidateQueries({ queryKey: ['me', 'posts'] })
      allowLeave()
      navigate(`/board/${saved.id}`, { replace: true })
    }
    catch (e) {
      setErrors({ form: sendErrorMessage(e, '서신이 올라가지 않았다면 다시 작성해 주세요.', '서신을 올리지 못했어요.') })
    }
    finally {
      setBusy(false)
    }
  }

  let textIndex = 0
  let imageIndex = 0
  const iconButton = 'grid h-7 w-7 place-items-center rounded-full bg-black/65 text-xs text-white disabled:opacity-35'
  return (
    <>
      <PageHeader title={title} back right={(
        <button type="submit" form="post-form" disabled={busy || uploading} className="text-sm font-bold text-sky disabled:opacity-50">{post ? '고쳐서 올리기' : '올리기'}</button>
      )} />
      <form id="post-form" onSubmit={submit} noValidate className="space-y-3.5 px-3.5 pb-6 lg:mx-auto lg:max-w-[720px] lg:px-0">
        {isAdmin && (
          <Card className="flex flex-wrap gap-x-5 gap-y-2 p-3.5 text-sm">
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={notice && pinned} disabled={!notice} onChange={(e) => setPinned(e.target.checked)} className="accent-violet" />
              목록 맨 위에 고정
            </label>
          </Card>
        )}
        <Card className="space-y-3.5 p-3.5">
          <Field label="제목" value={heading} maxLength={100} onChange={(e) => setHeading(e.target.value)} error={errors.title} />
          <div>
            <p className="mb-1.5 text-xs font-bold text-muted">본문</p>
            <div ref={blocksBox} className="space-y-2">
              {blocks.map((block) => {
                if (block.kind === 'text') {
                  const n = ++textIndex
                  return (
                    <textarea
                      key={block.key}
                      aria-label={n === 1 ? '본문' : `본문 이어 쓰기 ${n}`}
                      aria-invalid={errors.body ? true : undefined}
                      value={block.text}
                      placeholder={n === 1 ? undefined : '여기에 이어 쓰기'}
                      rows={n === 1 && blocks.length === 1 ? 8 : 2}
                      onChange={(e) => {
                        const text = e.target.value
                        setBlocks((prev) => prev.map((b) => (b.key === block.key ? { ...b, text } : b)))
                        remember(block.key)(e)
                      }}
                      onSelect={remember(block.key)}
                      onClick={remember(block.key)}
                      onKeyUp={remember(block.key)}
                      className={`w-full resize-none break-keep rounded-md border bg-white/5 px-3 py-2.5 text-[15px] leading-relaxed text-text outline-none placeholder:text-muted/60 focus:border-[#8f7cf0] focus:shadow-[0_0_0_3px_rgba(122,98,230,.25)] ${errors.body ? 'border-bad' : 'border-line'}`}
                    />
                  )
                }
                const n = ++imageIndex
                return (
                  <figure key={block.key} className="relative overflow-hidden rounded-md bg-glass-strong">
                    <img src={block.src} alt={`넣은 사진 ${n}`} className="mx-auto max-h-64 w-full object-contain" />
                    <div className="absolute top-1.5 right-1.5 flex gap-1">
                      <button type="button" aria-label={`사진 ${n} 앞으로`} disabled={n === 1}
                              onClick={() => setBlocks((prev) => moveImage(prev, block.key, -1))} className={iconButton}>↑</button>
                      <button type="button" aria-label={`사진 ${n} 뒤로`} disabled={n === photos}
                              onClick={() => setBlocks((prev) => moveImage(prev, block.key, 1))} className={iconButton}>↓</button>
                      <button type="button" aria-label={`사진 ${n} 빼기`}
                              onClick={() => setBlocks((prev) => removeImage(prev, block.key))} className={iconButton}>✕</button>
                    </div>
                  </figure>
                )
              })}
            </div>
            {errors.body && <p className="mt-1 text-xs text-bad">{errors.body}</p>}
          </div>
          {photos < MAX_IMAGES && (
            <label className="flex cursor-pointer items-center justify-center gap-1.5 rounded-md border-[1.5px] border-dashed border-[#8f7cf0] py-2.5 text-sm text-[#c4b0ff]">
              {uploading ? '올리는 중' : <><span aria-hidden="true">＋</span>사진 넣기 <span className="text-xs text-muted">({photos}/{MAX_IMAGES})</span></>}
              <input type="file" accept="image/jpeg,image/png,image/webp" multiple aria-label="사진 넣기" className="sr-only" disabled={uploading}
                     onChange={(e) => {
                       void addImages(e.target.files)
                       e.target.value = ''
                     }} />
            </label>
          )}
          {errors.image && <p className="text-xs text-bad">{errors.image}</p>}
        </Card>
        {errors.form && <Alert>{errors.form}</Alert>}
        {/* 긴 글을 쓴 뒤 맨 위 머리까지 올라가지 않아도 되게 아래에도 둔다 */}
        <Button type="submit" variant="main" className="w-full font-sans !text-[17px]" disabled={busy || uploading}>
          {post ? '고친 서신 올리기' : '서신 올리기'}
        </Button>
      </form>
    </>
  )
}
