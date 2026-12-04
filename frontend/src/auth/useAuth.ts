import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useSyncExternalStore } from 'react'
import { authClient, broadcastLogout, isSessionRejected, reissue } from '@/api/client'
import { fetchMe } from '@/api/me'
import { tokenStore } from '@/auth/token'

export function useAccessToken(): string | null {
  return useSyncExternalStore(tokenStore.subscribe, tokenStore.get)
}

/** 로그인한 회원 정보. 로그인하지 않았으면 me 가 없다. */
export function useAuth() {
  const token = useAccessToken()
  const restoring = useSyncExternalStore(tokenStore.subscribe, tokenStore.isRestoring)
  const queryClient = useQueryClient()
  const me = useQuery({
    queryKey: ['me'],
    queryFn: fetchMe,
    enabled: token !== null,
    staleTime: 60_000,
  })

  const logout = async () => {
    try {
      await authClient.post('/auth/logout')
    }
    catch (e) {
      // 서버에 닿지 못했으면 Refresh 쿠키가 남아 다음에 열 때 다시 점등된다. 꺼진 것처럼 보이게 두지 않고 알린다.
      if (!isSessionRejected(e)) {
        window.alert('소등하지 못했어요. 연결을 확인하고 다시 눌러 주세요.')
        return
      }
    }
    tokenStore.set(null)
    broadcastLogout()
    queryClient.clear()
  }

  return {
    me: token ? me.data : undefined,
    isLoggedIn: token !== null,
    isAdmin: token !== null && me.data?.role === 'ADMIN',
    // 앱을 열며 로그인을 되살리는 동안에는 회원인지 아직 모르므로 기다리게 한다
    loading: restoring || (token !== null && me.isPending),
    // 점등은 했지만 내 정보를 받지 못했다. 화면이 끝없이 기다리지 않고 다시 받아 보게 한다
    meFailed: token !== null && me.isError,
    reloadMe: () => { void me.refetch() },
    logout,
  }
}

/** 앱을 열 때 Refresh 쿠키가 있으면 로그인 상태를 되살린다(없으면 비회원으로 계속). */
export async function restoreSession(): Promise<void> {
  tokenStore.setRestoring(true)
  try {
    await reissue()
  }
  catch (e) {
    if (isSessionRejected(e)) tokenStore.set(null)
    else retryWhenBack()
  }
  finally {
    tokenStore.setRestoring(false)
  }
}

/** 연결이 끊겨 서버에 묻지 못했으면 Refresh 쿠키는 살아 있을 수 있다. 연결이 돌아오거나 화면으로 돌아올 때 다시 묻는다. */
function retryWhenBack() {
  const retry = () => {
    window.removeEventListener('online', retry)
    window.removeEventListener('focus', retry)
    reissue().catch((e) => {
      if (!isSessionRejected(e)) retryWhenBack()
    })
  }
  window.addEventListener('online', retry)
  window.addEventListener('focus', retry)
}
