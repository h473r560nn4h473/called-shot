import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { login } from '@/api/auth'
import { getErrorMessage } from '@/api/client'
import { tokenStore } from '@/auth/token'
import MiniBall from '@/components/MiniBall'
import PageHeader from '@/components/PageHeader'
import SocialLogo from '@/components/SocialLogo'
import { Alert, Button, Card, Field } from '@/components/ui'
import { rememberAfterLogin, safeNext } from '@/lib/navigation'
import { SOCIAL_PROVIDERS } from '@/lib/validation'

const SOCIAL_ERRORS: Record<string, string> = {
  suspended: '이용이 정지된 계정이에요.',
  admin: '관리자 계정은 전자우편으로 점등해 주세요.',
  social: '외부 점등을 마치지 못했어요. 광고 차단 확장을 쓰고 있다면 끄고 다시 시도해 주세요.',
}

const SOCIAL_STYLE: Record<string, string> = {
  kakao: 'bg-[#FEE500] text-[#191919]',
  naver: 'bg-[#03C75A] text-white',
  google: 'border border-[#dadce0] bg-white text-[#1f1f1f]',
}

export default function LoginPage() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  const notice = params.get('reset') ? '비밀번호를 바꿨어요. 새 비밀번호로 점등해 주세요.'
    : params.get('changed') ? '비밀번호가 바뀌어 다시 점등해 주세요.'
      : params.get('joined') ? '성좌 등록을 마쳤어요. 점등해 주세요.' : undefined

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setError(undefined)
    setBusy(true)
    try {
      const { accessToken } = await login(email.trim(), password)
      tokenStore.set(accessToken)
      await queryClient.invalidateQueries({ queryKey: ['me'] })
      navigate(safeNext(params.get('next')), { replace: true })
    }
    catch (e) {
      setError(getErrorMessage(e, '점등하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  const socialError = SOCIAL_ERRORS[params.get('error') ?? '']
  return (
    <>
      <PageHeader title="점등" back />
      <div className="narrow space-y-4 px-4">
        {notice && <Alert tone="info">{notice}</Alert>}
        {socialError && <Alert>{socialError}</Alert>}
        <div className="flex items-center justify-center gap-2.5 py-2">
          <MiniBall size={36} />
          <span className="font-logo text-xl font-bold tracking-wide text-text">Called Shot</span>
        </div>
        <Card className="p-4">
          <form onSubmit={submit} className="space-y-4">
            <Field label="전자우편" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
            <Field label="비밀번호" type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
            {error && <Alert>{error}</Alert>}
            <Button type="submit" className="w-full" disabled={busy}>점등</Button>
          </form>
          <div className="mt-3 grid grid-cols-2 gap-2 text-sm font-bold">
            <Link to="/signup" className="rounded-md border-[1.5px] border-[rgba(190,170,255,.45)] py-2.5 text-center text-sky">성좌 등록</Link>
            <Link to="/password/reset" className="rounded-md border-[1.5px] border-line py-2.5 text-center text-text">성좌 회상</Link>
          </div>
        </Card>
        <div className="space-y-2">
          {SOCIAL_PROVIDERS.map((p) => (
            <a key={p.id} href={`/api/oauth2/authorization/${p.id}`} onClick={() => rememberAfterLogin(params.get('next'))}
               className={`flex items-center justify-center gap-2 rounded-md py-3 text-[15px] font-bold ${SOCIAL_STYLE[p.id]}`}>
              <SocialLogo provider={p.id} />{p.label}로 계속하기
            </a>
          ))}
        </div>
      </div>
    </>
  )
}
