import { useLocation, useNavigate } from 'react-router'
import { useAuth } from '@/auth/useAuth'

/**
 * 로그인이 필요한 버튼(추천·신고·답글 등)에서 쓴다.
 * 로그인했으면 true 이고 아니면 로그인 화면으로 보내고(끝나면 지금 화면으로 돌아옴) false.
 */
export function useRequireLogin() {
  const { isLoggedIn } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  return () => {
    if (isLoggedIn) return true
    navigate(`/login?next=${encodeURIComponent(location.pathname + location.search)}`)
    return false
  }
}
