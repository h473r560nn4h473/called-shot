import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { nicknameExists } from '@/api/auth'
import { broadcastLogout, getErrorMessage, sendErrorMessage } from '@/api/client'
import {
  changeNickname, changePassword, changeProfileImage, myMenuSubmissions, removeProfileImage, startSocialLink,
  unlinkSocial, withdraw,
} from '@/api/me'
import { cancelStoreReport, myStoreReports } from '@/api/storeReport'
import { tokenStore } from '@/auth/token'
import { useAuth } from '@/auth/useAuth'
import MiniBall from '@/components/MiniBall'
import PageHeader from '@/components/PageHeader'
import { Alert, Button, Card, Field, Spinner, StatusPill } from '@/components/ui'
import { foodGroupLabel } from '@/lib/foodGroups'
import { STORE_REPORT_TYPES } from '@/lib/storeReport'
import { TOO_LARGE_IMAGE, withinSize } from '@/lib/upload'
import { useBlurCheck } from '@/lib/useBlurCheck'
import { confirmError, nicknameError, PASSWORD_RULE, passwordError, SOCIAL_PROVIDERS } from '@/lib/validation'
import { LoginPrompt, MeLoadError } from '@/pages/me/MePage'

function useMeOrPrompt(path: string, title: string) {
  const auth = useAuth()
  const prompt = !auth.isLoggedIn ? <LoginPrompt next={path} title={title} />
    : !auth.me ? <><PageHeader title={title} back />{auth.meFailed ? <MeLoadError onRetry={auth.reloadMe} /> : <Spinner />}</> : null
  return { ...auth, prompt }
}

/** 저장한 뒤 버튼이 "저장했어요"로 머무는 시간 */
export const SAVED_SHOWN_MS = 2000

/** 사진은 고르기만 하고 저장 버튼을 눌러야 올린다. undefined 는 그대로이고 null 은 지우기다. url 은 올리기 전 미리보기 주소다. */
type PhotoChange = { file: File; url: string } | null | undefined

export function ProfileEditPage() {
  const { me, prompt } = useMeOrPrompt('/me/profile', '프로필')
  const queryClient = useQueryClient()
  const [nickname, setNickname] = useState<string>()
  const [photo, setPhoto] = useState<PhotoChange>()
  const [error, setError] = useState<string>()
  const [status, setStatus] = useState<'idle' | 'saving' | 'saved'>('idle')
  // 미리보기 주소는 다른 사진으로 바꾸거나 화면을 떠날 때 풀어 준다
  const lastPhoto = useRef<PhotoChange>(undefined)
  useEffect(() => { lastPhoto.current = photo })
  useEffect(() => () => { if (lastPhoto.current) URL.revokeObjectURL(lastPhoto.current.url) }, [])
  const changePhoto = (next: PhotoChange) => {
    if (photo) URL.revokeObjectURL(photo.url)
    setPhoto(next)
  }
  useEffect(() => {
    if (status !== 'saved') return
    const timer = setTimeout(() => setStatus('idle'), SAVED_SHOWN_MS)
    return () => clearTimeout(timer)
  }, [status])
  if (prompt || !me) return prompt
  const value = nickname ?? me.nickname
  const name = value.trim()
  const nameChanged = name !== me.nickname
  const dirty = nameChanged || photo !== undefined
  const shownPhoto = photo === undefined ? me.profileImageUrl : photo?.url

  // 고치기 시작하면 "저장했어요"를 거두고 다시 저장할 수 있게 한다
  const edit = () => {
    setError(undefined)
    if (status === 'saved') setStatus('idle')
  }

  const choosePhoto = (file?: File) => {
    if (!file) return
    edit()
    if (!withinSize([file]).ok.length) return setError(TOO_LARGE_IMAGE)
    changePhoto({ file, url: URL.createObjectURL(file) })
  }

  const save = async (event: FormEvent) => {
    event.preventDefault()
    if (!dirty || status !== 'idle') return
    if (nameChanged) {
      const invalid = nicknameError(name)
      if (invalid) return setError(invalid)
    }
    setError(undefined)
    setStatus('saving')
    // 별명이 맞는지 먼저 본다. 별명에서 막히면 사진도 보내지 않는다.
    let step: 'name' | 'photo' = 'name'
    let failure: string | undefined
    try {
      if (nameChanged) {
        if (await nicknameExists(name)) {
          setStatus('idle')
          return setError('이미 쓰고 있는 별명이에요.')
        }
        await changeNickname(name)
      }
      step = 'photo'
      if (photo !== undefined) await (photo ? changeProfileImage(photo.file) : removeProfileImage())
    }
    catch (e) {
      failure = step === 'name'
        ? getErrorMessage(e, '별명을 바꾸지 못했어요.')
        : sendErrorMessage(e, '사진이 바뀌지 않았다면 다시 올려 주세요.', '사진을 바꾸지 못했어요.')
    }
    // 저장된 것만 비워 둔다. 별명은 새 내 정보가 온 뒤에 비워야 입력칸이 옛 별명으로 잠깐 돌아가지 않는다.
    await queryClient.invalidateQueries({ queryKey: ['me'] })
    if (step === 'photo') setNickname(undefined)
    if (!failure) changePhoto(undefined)
    setError(failure)
    setStatus(failure ? 'idle' : 'saved')
  }

  const busy = status === 'saving'
  return (
    <>
      <PageHeader title="별명·대표 사진" back />
      <form onSubmit={save} noValidate className="narrow space-y-3.5 px-3.5">
        <Card className="flex items-center gap-4 p-4">
          {shownPhoto
            ? <img src={shownPhoto} alt="대표 사진" className="h-18 w-18 rounded-full object-cover" />
            : <MiniBall size={72} />}
          <div className="flex gap-2">
            <label aria-disabled={busy} className={`rounded-md bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] px-3 py-2 text-sm font-bold text-white shadow-[0_0_14px_rgba(130,100,255,.35)] ${busy ? 'cursor-wait opacity-60' : 'cursor-pointer'}`}>
              사진 바꾸기
              <input type="file" accept="image/jpeg,image/png,image/webp" className="hidden" disabled={busy}
                     onChange={(e) => { choosePhoto(e.target.files?.[0]); e.target.value = '' }} />
            </label>
            {shownPhoto && (
              <Button variant="sub" className="!py-2 !text-sm" disabled={busy}
                      onClick={() => { edit(); changePhoto(me.profileImageUrl ? null : undefined) }}>지우기</Button>
            )}
          </div>
        </Card>
        <Card className="p-4">
          <Field label="별명" value={value} readOnly={busy} onChange={(e) => { edit(); setNickname(e.target.value) }} hint="2~12자의 한글, 영문, 숫자" />
        </Card>
        <Button type="submit" className="w-full" disabled={!dirty || status !== 'idle'}>
          {busy ? '저장하는 중' : status === 'saved' ? '✓ 저장했어요' : '저장'}
        </Button>
        <p role="status" className="sr-only">{status === 'saved' ? '저장했어요' : ''}</p>
        {error && <Alert>{error}</Alert>}
      </form>
    </>
  )
}

export function PasswordChangePage() {
  const { prompt } = useMeOrPrompt('/me/password', '비밀번호 바꾸기')
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const nextCheck = useBlurCheck(next, passwordError)
  const confirmCheck = useBlurCheck(confirm, (value) => confirmError(next, value))
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  if (prompt) return prompt

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setError(undefined)
    if ([nextCheck.check(), confirmCheck.check()].some(Boolean)) return
    setBusy(true)
    try {
      await changePassword(current, next)
      tokenStore.set(null)
      broadcastLogout()
      queryClient.clear()
      navigate('/login?changed=1', { replace: true })
    }
    catch (e) {
      setError(getErrorMessage(e, '비밀번호를 바꾸지 못했어요.'))
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="비밀번호 바꾸기" back />
      <div className="narrow px-3.5">
        <Card className="p-4">
          <form onSubmit={submit} className="space-y-4" noValidate>
            <Field label="현재 비밀번호" type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} />
            <Field label="새 비밀번호" type="password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)}
                   onBlur={nextCheck.onBlur} error={nextCheck.error} hint={PASSWORD_RULE} />
            <Field label="새 비밀번호 확인" type="password" autoComplete="new-password" value={confirm} onChange={(e) => setConfirm(e.target.value)}
                   onBlur={confirmCheck.onBlur} error={confirmCheck.error} />
            {error && <Alert>{error}</Alert>}
            <p className="text-xs text-muted">바꾸면 모든 기기에서 소등돼요.</p>
            <Button type="submit" className="w-full" disabled={busy}>{busy ? '바꾸는 중' : '바꾸기'}</Button>
          </form>
        </Card>
      </div>
    </>
  )
}

export function SocialAccountsPage() {
  const { me, isAdmin, prompt } = useMeOrPrompt('/me/social', '외부 계정 연동')
  const queryClient = useQueryClient()
  const [error, setError] = useState<string>()
  // 연동·해제를 처리하는 동안 다른 단추를 막는다
  const [busy, setBusy] = useState(false)
  if (prompt || !me) return prompt

  const link = async (provider: string) => {
    setBusy(true)
    try {
      window.location.assign(await startSocialLink(provider))
    }
    catch (e) {
      setError(getErrorMessage(e, '연동을 시작하지 못했어요.'))
      setBusy(false)
    }
  }
  const unlink = async (provider: string) => {
    if (!window.confirm('연동을 해제할까요?')) return
    setBusy(true)
    try {
      await unlinkSocial(provider)
      await queryClient.invalidateQueries({ queryKey: ['me'] })
    }
    catch (e) {
      setError(getErrorMessage(e, '해제하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="외부 계정 연동" back />
      <div className="narrow space-y-3.5 px-3.5">
        {isAdmin && <Alert tone="info">관리자 계정은 전자우편으로만 점등해서 외부 계정을 연동할 수 없어요.</Alert>}
        <Card>
          {SOCIAL_PROVIDERS.map((p) => {
            const isLinked = me.socialProviders.includes(p.id)
            return (
              <div key={p.id} className="flex items-center justify-between border-t border-line px-4 py-3.5 first:border-t-0">
                <span className="text-sm">{p.label} {isLinked && <span className="ml-1 text-xs text-ok">연동됨</span>}</span>
                {isLinked
                  ? <Button variant="sub" className="!px-3 !py-1.5 !text-xs" disabled={busy} onClick={() => unlink(p.id)}>해제</Button>
                  : <Button className="!px-3 !py-1.5 !text-xs" disabled={isAdmin || busy} onClick={() => link(p.id)}>연동</Button>}
              </div>
            )
          })}
        </Card>
        {error && <Alert>{error}</Alert>}
      </div>
    </>
  )
}

export function MenuSubmissionsPage() {
  const { isLoggedIn, prompt } = useMeOrPrompt('/me/menu-submissions', '품목 등록 신청')
  const list = useQuery({ queryKey: ['me', 'menu-submissions'], queryFn: () => myMenuSubmissions(), enabled: isLoggedIn })
  if (prompt) return prompt
  return (
    <>
      <PageHeader title="품목 등록 신청" back />
      <div className="narrow space-y-3 px-3.5 pb-6">
        {list.isPending && <Spinner />}
        {list.isError && <Alert>{getErrorMessage(list.error, '목록을 불러오지 못했어요.')}</Alert>}
        {list.data?.content.length === 0 && <p className="py-10 text-center text-sm text-muted">신청한 품목이 없어요.</p>}
        {list.data?.content.map((s) => (
          <Card key={s.id} className="p-4">
            <div className="flex items-center justify-between text-sm font-bold">{s.restaurantName}<StatusPill status={s.status} /></div>
            <ul className="mt-2 space-y-1 text-sm">
              {s.items.map((item) => (
                <li key={item.id} className="flex justify-between">
                  <span>{item.name}{item.price !== null && <span className="ml-1 text-muted">{item.price.toLocaleString('ko-KR')}원</span>}</span>
                  <StatusPill status={item.status} />
                </li>
              ))}
            </ul>
            {s.rejectReason && <p className="mt-2 rounded-[4px] border border-[rgba(255,110,90,.4)] bg-[rgba(255,110,90,.12)] px-2 py-1.5 text-xs text-bad">반려 사유: {s.rejectReason}</p>}
          </Card>
        ))}
      </div>
    </>
  )
}

export function StoreReportsPage() {
  const { isLoggedIn, prompt } = useMeOrPrompt('/me/store-reports', '내 가게 제보')
  const queryClient = useQueryClient()
  const list = useQuery({ queryKey: ['me', 'store-reports'], queryFn: () => myStoreReports(), enabled: isLoggedIn })
  const cancel = useMutation({
    mutationFn: (id: number) => cancelStoreReport(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['me', 'store-reports'] }),
  })
  if (prompt) return prompt
  return (
    <>
      <PageHeader title="내 가게 제보" back />
      <div className="narrow space-y-3 px-3.5 pb-6">
        {list.isPending && <Spinner />}
        {list.isError && <Alert>{getErrorMessage(list.error, '목록을 불러오지 못했어요.')}</Alert>}
        {cancel.isError && <Alert>{getErrorMessage(cancel.error, '취소하지 못했어요.')}</Alert>}
        {list.data?.content.length === 0 && <p className="py-10 text-center text-sm text-muted">제보한 가게가 없어요.</p>}
        {list.data?.content.map((r) => (
          <Card key={r.id} className="p-4">
            <div className="flex items-center justify-between gap-2 text-sm font-bold">
              <span className="truncate">
                <span className="mr-1.5 text-xs text-sky">{STORE_REPORT_TYPES[r.type]}</span>
                {r.restaurantName ?? r.name}
              </span>
              <StatusPill status={r.status} />
            </div>
            {r.type !== 'CLOSURE' && (
              <p className="mt-1.5 text-xs text-muted">
                {[r.type === 'UPDATE' && r.name && `이름 ${r.name}`, r.foodGroup && foodGroupLabel(r.foodGroup), r.address]
                  .filter(Boolean).join(' · ')}
              </p>
            )}
            {r.description && <p className="mt-1.5 text-[13px]">{r.description}</p>}
            {r.rejectReason && <p className="mt-2 rounded-[4px] border border-[rgba(255,110,90,.4)] bg-[rgba(255,110,90,.12)] px-2 py-1.5 text-xs text-bad">반려 사유: {r.rejectReason}</p>}
            {r.status === 'PENDING' && (
              <button type="button" onClick={() => cancel.mutate(r.id)} disabled={cancel.isPending}
                      className="mt-2 text-xs text-muted underline underline-offset-2">제보 취소</button>
            )}
          </Card>
        ))}
      </div>
    </>
  )
}

const CONFIRM_TEXT = '소멸합니다'

export function WithdrawPage() {
  const { me, prompt } = useMeOrPrompt('/me/withdraw', '소멸')
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [input, setInput] = useState('')
  const [error, setError] = useState<string>()
  const [done, setDone] = useState(false)
  const [busy, setBusy] = useState(false)
  // 소멸하면 점등 정보가 사라져 아래 점등 안내로 바뀌므로 그보다 먼저 끝났다는 화면을 보여 준다
  if (done) {
    return (
      <>
        <PageHeader title="소멸" />
        <div className="narrow space-y-3.5 px-3.5">
          <Card className="space-y-4 p-5 text-center">
            <p className="text-base font-bold">당신의 성좌가 소멸했습니다.</p>
            <p className="text-sm text-muted">모든 교신을 종료합니다.</p>
            <Button type="button" className="w-full" onClick={() => navigate('/', { replace: true })}>확인</Button>
          </Card>
        </div>
      </>
    )
  }
  if (prompt || !me) return prompt

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setBusy(true)
    try {
      await withdraw(me.hasPassword ? { password: input } : { confirmation: input })
      setDone(true)
      tokenStore.set(null)
      broadcastLogout()
      queryClient.clear()
    }
    catch (e) {
      setError(getErrorMessage(e, '소멸하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="소멸" back />
      <div className="narrow space-y-3.5 px-3.5">
        <Alert>소멸하면 되돌릴 수 없어요. 공개된 후기와 서신은 "소멸한 회원"이 쓴 것으로 남고, 승인 전 후기는 지워져요.</Alert>
        <Card className="p-4">
          <form onSubmit={submit} className="space-y-4">
            {me.hasPassword
              ? <Field label="비밀번호" type="password" autoComplete="current-password" value={input} onChange={(e) => setInput(e.target.value)} />
              : <Field label={`확인을 위해 "${CONFIRM_TEXT}"라고 써 주세요`} value={input} onChange={(e) => setInput(e.target.value)} />}
            {error && <Alert>{error}</Alert>}
            <Button type="submit" variant="main" className="w-full" disabled={!input || busy}>{busy ? '처리하는 중' : '소멸'}</Button>
          </form>
        </Card>
      </div>
    </>
  )
}
