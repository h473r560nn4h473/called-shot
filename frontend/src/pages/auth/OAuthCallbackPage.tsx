import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { useNavigate } from 'react-router'
import { reissue } from '@/api/client'
import { Spinner } from '@/components/ui'
import { takeAfterLogin } from '@/lib/navigation'

/**
 * 소셜 로그인이 끝나면 서버가 Refresh 쿠키를 심고 이곳으로 보낸다. 쿠키로 Access 토큰을 받아 로그인을 마치고
 * 로그인 버튼을 누를 때 적어 둔 화면으로 돌아간다.
 */
export default function OAuthCallbackPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const started = useRef(false)

  useEffect(() => {
    if (started.current) return
    started.current = true
    reissue()
      .then(() => queryClient.invalidateQueries({ queryKey: ['me'] }))
      .then(() => navigate(takeAfterLogin(), { replace: true }))
      .catch(() => navigate('/login?error=social', { replace: true }))
  }, [navigate, queryClient])

  return (
    <div className="py-24">
      <Spinner label="로그인하는 중" />
      <p className="text-center text-sm text-muted">로그인하는 중이에요</p>
    </div>
  )
}
