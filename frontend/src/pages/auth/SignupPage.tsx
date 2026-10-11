import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { login, nicknameExists, signup } from '@/api/auth'
import { getErrorMessage } from '@/api/client'
import { tokenStore } from '@/auth/token'
import PageHeader from '@/components/PageHeader'
import { Alert, Button, Card, Field } from '@/components/ui'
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
      await signup({ verificationToken: verified.token, password, nickname: nickname.trim() })
      const { accessToken } = await login(verified.email, password)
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
      <PageHeader title="회원가입" back />
      <div className="narrow space-y-4 px-4">
        {/* 끝낸 단계는 초록 체크이고 지금 단계는 보라 */}
        <ol className="flex gap-1.5 text-[11.5px] font-bold">
          <li className={`flex-1 rounded-md border py-1.5 text-center ${verified ? 'border-[rgba(60,190,140,.4)] text-ok' : 'border-[#8f7cf0] bg-violet/30 text-white'}`}>
            1. 전자우편 인증{verified && <> <span className="text-ok">✓</span></>}
          </li>
          <li className={`flex-1 rounded-md border py-1.5 text-center ${verified ? 'border-[#8f7cf0] bg-violet/30 text-white' : 'border-line text-muted'}`}>2. 비밀번호·별명</li>
        </ol>
        <Card className="p-4">
          {!verified ? (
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
