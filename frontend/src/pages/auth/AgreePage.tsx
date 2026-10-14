import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Navigate, useNavigate, useSearchParams } from 'react-router'
import { broadcastLogout, getErrorMessage } from '@/api/client'
import { agreeToTerms, withdraw } from '@/api/me'
import { useAuth } from '@/auth/useAuth'
import { tokenStore } from '@/auth/token'
import PageHeader from '@/components/PageHeader'
import TermsConsent from '@/components/TermsConsent'
import { Alert, Button, Card } from '@/components/ui'
import { allAgreed, NO_CONSENT } from '@/lib/consent'

const CONFIRM_TEXT = '소멸합니다'

/**
 * 지금 판의 약관에 동의하지 않은 회원(외부 계정 첫 점등·약관 개정)이 동의하는 화면. 동의하지 않으면 계정을 소멸시킨다.
 * 동의하기 전에는 어느 화면으로 가든 이 화면으로 온다(약관 페이지는 예외).
 */
export default function AgreePage() {
  const { me, isLoggedIn, loading } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [params] = useSearchParams()
  const [consent, setConsent] = useState(NO_CONSENT)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string>()

  if (loading) return null
  if (!isLoggedIn || (me && me.termsAgreed !== false)) return <Navigate to="/" replace />

  const next = params.get('next') ?? '/'
  const agree = async () => {
    setBusy(true)
    try {
      await agreeToTerms()
      await queryClient.invalidateQueries({ queryKey: ['me'] })
      navigate(next.startsWith('/') ? next : '/', { replace: true })
    }
    catch (e) {
      setError(getErrorMessage(e, '동의를 저장하지 못했어요.'))
      setBusy(false)
    }
  }
  const decline = async () => {
    // 비밀번호가 있는 회원은 비밀번호로 본인을 확인해야 하므로 소멸 화면에서 마친다
    if (me?.hasPassword) {
      navigate('/me/withdraw')
      return
    }
    if (!window.confirm('약관에 동의하지 않으면 계정이 소멸해요. 계속할까요?')) return
    setBusy(true)
    try {
      await withdraw({ confirmation: CONFIRM_TEXT })
      tokenStore.set(null)
      broadcastLogout()
      queryClient.clear()
      navigate('/', { replace: true })
    }
    catch (e) {
      setError(getErrorMessage(e, '소멸하지 못했어요.'))
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="약관 동의" />
      <div className="narrow space-y-3.5 px-3.5">
        <Card className="space-y-4 p-4">
          <p className="text-sm">아래 약관에 동의하면 Called Shot 을 이용할 수 있어요. 동의하지 않으면 계정이 소멸해요.</p>
          <TermsConsent value={consent} onChange={setConsent} />
          {error && <Alert>{error}</Alert>}
          <Button type="button" className="w-full" disabled={busy || !allAgreed(consent)} onClick={() => void agree()}>동의하고 시작</Button>
          <button type="button" disabled={busy} onClick={() => void decline()} className="w-full text-center text-sm text-muted underline underline-offset-2">
            동의하지 않음
          </button>
        </Card>
      </div>
    </>
  )
}
