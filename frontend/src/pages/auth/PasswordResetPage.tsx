import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { resetPassword } from '@/api/auth'
import { getErrorMessage } from '@/api/client'
import PageHeader from '@/components/PageHeader'
import { Alert, Button, Card, Field } from '@/components/ui'
import { confirmError, PASSWORD_RULE, passwordError } from '@/lib/validation'
import EmailVerifyStep from '@/pages/auth/EmailVerifyStep'

export default function PasswordResetPage() {
  const navigate = useNavigate()
  const [token, setToken] = useState<string>()
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState<string>()
  const [confirmMismatch, setConfirmMismatch] = useState<string>()
  const [formError, setFormError] = useState<string>()
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (!token) return
    const invalid = passwordError(password)
    const mismatch = confirmError(password, confirm)
    setError(invalid)
    setConfirmMismatch(mismatch)
    if (invalid || mismatch) return
    setBusy(true)
    try {
      await resetPassword({ verificationToken: token, newPassword: password })
      navigate('/login?reset=1', { replace: true })
    }
    catch (e) {
      setFormError(getErrorMessage(e, '비밀번호를 바꾸지 못했어요.'))
    }
    finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="비밀번호 재설정" back />
      <div className="narrow px-4">
        <Card className="p-4">
          {!token ? (
            <EmailVerifyStep purpose="PASSWORD_RESET" onVerified={(_, t) => setToken(t)} />
          ) : (
            <form onSubmit={submit} className="space-y-4" noValidate>
              <Field label="새 비밀번호" type="password" autoComplete="new-password" value={password}
                     onChange={(e) => setPassword(e.target.value)} error={error} hint={PASSWORD_RULE} />
              <Field label="새 비밀번호 확인" type="password" autoComplete="new-password" value={confirm}
                     onChange={(e) => setConfirm(e.target.value)} error={confirmMismatch} />
              {formError && <Alert>{formError}</Alert>}
              <Button type="submit" className="w-full" disabled={busy}>비밀번호 바꾸기</Button>
            </form>
          )}
        </Card>
      </div>
    </>
  )
}
