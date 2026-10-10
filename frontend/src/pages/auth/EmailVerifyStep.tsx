import { useEffect, useState, type FormEvent } from 'react'
import { confirmVerification, requestVerification, type VerificationPurpose } from '@/api/auth'
import { getErrorMessage } from '@/api/client'
import { Alert, Button, Field } from '@/components/ui'

const RESEND_AFTER_S = 60

/** 이메일로 받은 6자리 인증코드를 확인하고 다음 단계에 쓸 인증 토큰을 넘긴다. */
export default function EmailVerifyStep({ purpose, onVerified }: {
  purpose: VerificationPurpose
  onVerified: (email: string, verificationToken: string) => void
}) {
  const [email, setEmail] = useState('')
  const [code, setCode] = useState('')
  const [sent, setSent] = useState(false)
  const [wait, setWait] = useState(0)
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (wait <= 0) return
    const timer = setTimeout(() => setWait(wait - 1), 1000)
    return () => clearTimeout(timer)
  }, [wait])

  const send = async (event?: FormEvent) => {
    event?.preventDefault()
    setError(undefined)
    setBusy(true)
    try {
      await requestVerification(email.trim(), purpose)
      setSent(true)
      setWait(RESEND_AFTER_S)
    }
    catch (e) {
      setError(getErrorMessage(e))
    }
    finally {
      setBusy(false)
    }
  }

  const confirm = async (event: FormEvent) => {
    event.preventDefault()
    setError(undefined)
    setBusy(true)
    try {
      onVerified(email.trim(), await confirmVerification(email.trim(), purpose, code.trim()))
    }
    catch (e) {
      setError(getErrorMessage(e, '인증코드를 확인하지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  if (!sent) {
    return (
      <form onSubmit={send} className="space-y-4">
        <Field label="전자우편" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        {error && <Alert>{error}</Alert>}
        <Button type="submit" className="w-full" disabled={busy || !email.trim()}>인증코드 받기</Button>
      </form>
    )
  }
  return (
    <form onSubmit={confirm} className="space-y-4">
      <Alert tone="info"><b>{email}</b> 로 인증코드를 보냈어요. 메일이 안 보이면 스팸함도 확인해 주세요.</Alert>
      <Field label="인증코드" inputMode="numeric" autoComplete="one-time-code" maxLength={6} required
             value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))} />
      {error && <Alert>{error}</Alert>}
      <Button type="submit" className="w-full" disabled={busy || code.length !== 6}>확인</Button>
      <div className="flex justify-between text-sm">
        <button type="button" className="text-muted" onClick={() => { setSent(false); setCode('') }}>전자우편 다시 쓰기</button>
        <button type="button" className="text-sky disabled:text-muted" disabled={wait > 0 || busy} onClick={() => send()}>
          {wait > 0 ? `${wait}초 뒤 다시 보내기` : '코드 다시 보내기'}
        </button>
      </div>
    </form>
  )
}
