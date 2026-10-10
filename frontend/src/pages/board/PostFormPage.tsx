import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { editPost, fetchPost, uploadPostImage, writePost } from '@/api/post'
import { useAuth } from '@/auth/useAuth'
import PageHeader from '@/components/PageHeader'
import { Alert, Card, Field, Spinner, TextArea } from '@/components/ui'
import { composeHtml, splitHtml } from '@/lib/postContent'
import { LoginPrompt } from '@/pages/me/MePage'
import type { PostDetail } from '@/types/content'

const MAX_IMAGES = 10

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
  const initial = post ? splitHtml(post.contentHtml) : { text: '', images: [] }
  const [heading, setHeading] = useState(post?.title ?? '')
  const [text, setText] = useState(initial.text)
  const [images, setImages] = useState<string[]>(initial.images)
  const [notice, setNotice] = useState(post?.type === 'NOTICE')
  const [pinned, setPinned] = useState(post?.pinned ?? false)
  const [errors, setErrors] = useState<{ title?: string; body?: string; image?: string; form?: string }>({})
  const [busy, setBusy] = useState(false)
  const [uploading, setUploading] = useState(false)

  const addImages = async (files: FileList | null) => {
    if (!files) return
    setUploading(true)
    setErrors((e) => ({ ...e, image: undefined }))
    try {
      for (const file of Array.from(files).slice(0, MAX_IMAGES - images.length)) {
        const uploaded = await uploadPostImage(file)
        setImages((prev) => [...prev, uploaded.url])
      }
    }
    catch (e) {
      setErrors((prev) => ({ ...prev, image: getErrorMessage(e, '사진을 올리지 못했어요.') }))
    }
    finally {
      setUploading(false)
    }
  }

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    const found = {
      title: heading.trim() === '' ? '제목을 적어 주세요.' : undefined,
      body: text.trim() === '' && images.length === 0 ? '본문을 적어 주세요.' : undefined,
    }
    setErrors(found)
    if (found.title || found.body) return
    const contentHtml = composeHtml(text, images)
    // 고정은 공지에만 할 수 있다
    const pin = notice && pinned
    setBusy(true)
    try {
      const saved = post
        ? await editPost(post.id, { title: heading.trim(), contentHtml, pinned: pin })
        : await writePost({ type: notice ? 'NOTICE' : 'GENERAL', title: heading.trim(), contentHtml, pinned: pin })
      await queryClient.invalidateQueries({ queryKey: ['posts'] })
      await queryClient.invalidateQueries({ queryKey: ['me', 'posts'] })
      navigate(`/board/${saved.id}`, { replace: true })
    }
    catch (e) {
      setErrors({ form: getErrorMessage(e, '서신을 올리지 못했어요.') })
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title={title} back right={(
        <button type="submit" form="post-form" disabled={busy || uploading} className="text-sm font-bold text-sky disabled:opacity-50">{post ? '고쳐서 올리기' : '올리기'}</button>
      )} />
      <form id="post-form" onSubmit={submit} noValidate className="space-y-3.5 px-3.5 pb-6 lg:mx-auto lg:max-w-[720px] lg:px-0">
        {isAdmin && (
          <Card className="flex flex-wrap gap-x-5 gap-y-2 p-3.5 text-sm">
            {/* 공지 여부는 처음 쓸 때만 정한다 */}
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={notice} disabled={post !== undefined} onChange={(e) => setNotice(e.target.checked)} className="accent-violet" />
              공지로 올리기
            </label>
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={notice && pinned} disabled={!notice} onChange={(e) => setPinned(e.target.checked)} className="accent-violet" />
              목록 맨 위에 고정
            </label>
          </Card>
        )}
        <Card className="space-y-3.5 p-3.5">
          <Field label="제목" value={heading} maxLength={100} onChange={(e) => setHeading(e.target.value)} error={errors.title} />
          <TextArea label="본문" rows={10} value={text} onChange={(e) => setText(e.target.value)} error={errors.body}
                    hint="빈 줄을 넣으면 문단이 나뉘어요." />
        </Card>
        <Card className="p-3.5">
          <p className="mb-1.5 text-xs font-bold text-muted">사진 (본문 아래에 붙어요, 최대 {MAX_IMAGES}장)</p>
          <div className="flex flex-wrap gap-2">
            {images.map((src, i) => (
              <div key={src} className="relative h-20 w-20 overflow-hidden rounded-md bg-glass-strong">
                <img src={src} alt={`넣은 사진 ${i + 1}`} className="h-full w-full object-cover" />
                <button type="button" aria-label={`사진 ${i + 1} 빼기`} onClick={() => setImages(images.filter((x) => x !== src))}
                        className="absolute top-0.5 right-0.5 grid h-5 w-5 place-items-center rounded-full bg-black/60 text-xs text-white">✕</button>
              </div>
            ))}
            {images.length < MAX_IMAGES && (
              <label className="grid h-20 w-24 cursor-pointer place-items-center text-center rounded-md border-[1.5px] border-dashed border-[#8f7cf0] text-[#c4b0ff]">
                {uploading ? <span className="text-xs">올리는 중</span> : <span aria-hidden="true" className="text-xs leading-tight"><span className="block text-xl">＋</span>사진 더하기</span>}
                <input type="file" accept="image/jpeg,image/png,image/webp" multiple aria-label="사진 넣기" className="sr-only" disabled={uploading}
                       onChange={(e) => {
                         void addImages(e.target.files)
                         e.target.value = ''
                       }} />
              </label>
            )}
          </div>
          {errors.image && <p className="mt-1 text-xs text-bad">{errors.image}</p>}
        </Card>
        {errors.form && <Alert>{errors.form}</Alert>}
      </form>
    </>
  )
}
