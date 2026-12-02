import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { login, nicknameExists, signup } from '@/api/auth'
import { getErrorMessage } from '@/api/client'
import { tokenStore } from '@/auth/token'
import PageHeader from '@/components/PageHeader'
import TermsConsent from '@/components/TermsConsent'
import { Alert, Button, Card, Field } from '@/components/ui'
import { allAgreed, NO_CONSENT } from '@/lib/consent'
import { useBlurCheck } from '@/lib/useBlurCheck'
import { confirmError, nicknameError, PASSWORD_RULE, passwordError } from '@/lib/validation'
import EmailVerifyStep from '@/pages/auth/EmailVerifyStep'

export default function SignupPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [verified, setVerified] = useState<{ email: string; token: string }>()
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [nickname, setNickname] = useState('')
  const passwordCheck = useBlurCheck(password, passwordError)
  const confirmCheck = useBlurCheck(confirm, (value) => confirmError(password, value))
  const nicknameCheck = useBlurCheck(nickname, (value) => nicknameError(value.trim()))
  // 별명 중복은 서버에 물어봐야 해서 보낼 때만 안다
  const [nicknameTaken, setNicknameTaken] = useState<string>()
  const [consent, setConsent] = useState(NO_CONSENT)
  // 약관 동의를 마쳐야 전자우편 인증 단계로 넘어간다
  const [agreed, setAgreed] = useState(false)
  const [formError, setFormError] = useState<string>()
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (!verified) return
    const invalid = [passwordCheck.check(), confirmCheck.check(), nicknameCheck.check()].some(Boolean)
    setFormError(undefined)
    if (invalid) return
    setBusy(true)
    try {
      if (await nicknameExists(nickname.trim())) {
        setNicknameTaken('이미 쓰고 있는 별명이에요.')
        return
      }
      await signup({ verificationToken: verified.token, password, nickname: nickname.trim(), agreedToTerms: true })
      // 가입은 끝났으므로 이어지는 점등만 실패하면 가입 실패로 알리지 않고 점등 화면으로 보낸다
      const { accessToken } = await login(verified.email, password).catch(() => ({ accessToken: null }))
      if (!accessToken) {
        navigate('/login?joined=1', { replace: true })
        return
      }
      tokenStore.set(accessToken)
      await queryClient.invalidateQueries({ queryKey: ['me'] })
      navigate('/', { replace: true })
    }
    catch (e) {
      setFormError(getErrorMessage(e, '가입하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="성좌 등록" back />
      <div className="narrow space-y-4 px-4">
        {/* 끝낸 단계는 초록 체크이고 지금 단계는 보라 */}
        <ol className="flex gap-1.5 text-[11.5px] font-bold">
          {['약관 동의', '전자우편 인증', '비밀번호·별명'].map((label, i) => {
            const step = !agreed ? 0 : !verified ? 1 : 2
            const style = i < step ? 'border-[rgba(60,190,140,.4)] text-ok' : i === step ? 'border-[#8f7cf0] bg-violet/30 text-white' : 'border-line text-muted'
            return (
              <li key={label} className={`flex-1 rounded-md border py-1.5 text-center ${style}`}>
                {i + 1}. {label}{i < step && <> <span className="text-ok">✓</span></>}
              </li>
            )
          })}
        </ol>
        <Card className="p-4">
          {!agreed ? (
            <div className="space-y-4">
              <TermsConsent value={consent} onChange={setConsent} />
              <Button type="button" className="w-full" disabled={!allAgreed(consent)} onClick={() => setAgreed(true)}>다음</Button>
            </div>
          ) : !verified ? (
            <EmailVerifyStep purpose="SIGNUP" onVerified={(email, token) => setVerified({ email, token })} />
          ) : (
            <form onSubmit={submit} className="space-y-4" noValidate>
              <p className="text-sm text-muted"><b className="text-text">{verified.email}</b> 인증을 마쳤어요.</p>
              <Field label="비밀번호" type="password" autoComplete="new-password" value={password}
                     onChange={(e) => setPassword(e.target.value)} onBlur={passwordCheck.onBlur} error={passwordCheck.error} hint={PASSWORD_RULE} />
              <Field label="비밀번호 확인" type="password" autoComplete="new-password" value={confirm}
                     onChange={(e) => setConfirm(e.target.value)} onBlur={confirmCheck.onBlur} error={confirmCheck.error} />
              <Field label="별명" autoComplete="nickname" value={nickname}
                     onChange={(e) => { setNickname(e.target.value); setNicknameTaken(undefined) }} onBlur={nicknameCheck.onBlur}
                     error={nicknameCheck.error ?? nicknameTaken} hint="2~12자의 한글, 영문, 숫자" />
              {formError && <Alert>{formError}</Alert>}
              <Button type="submit" className="w-full" disabled={busy}>가입하기</Button>
            </form>
          )}
        </Card>
        <p className="text-center text-sm text-muted">이미 회원이에요 · <Link to="/login" className="text-sky">점등</Link></p>
      </div>
    </>
  )
}
