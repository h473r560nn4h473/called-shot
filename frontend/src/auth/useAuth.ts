import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useSyncExternalStore } from 'react'
import { authClient, broadcastLogout, client, reissue } from '@/api/client'
import { tokenStore } from '@/auth/token'
import type { Me } from '@/types/auth'

export function useAccessToken(): string | null {
  return useSyncExternalStore(tokenStore.subscribe, tokenStore.get)
}

/** 로그인한 회원 정보. 로그인하지 않았으면 me 가 없다. */
export function useAuth() {
  const token = useAccessToken()
  const queryClient = useQueryClient()
  const me = useQuery({
    queryKey: ['me'],
    queryFn: async () => (await client.get<Me>('/users/me')).data,
    enabled: token !== null,
    staleTime: 60_000,
  })

  const logout = async () => {
    try {
      await authClient.post('/auth/logout')
    }
    finally {
      tokenStore.set(null)
      broadcastLogout()
      queryClient.clear()
    }
  }

  return {
    me: token ? me.data : undefined,
    isLoggedIn: token !== null,
    isAdmin: token !== null && me.data?.role === 'ADMIN',
    loading: token !== null && me.isPending,
    logout,
  }
}

/** 앱을 열 때 Refresh 쿠키가 있으면 로그인 상태를 되살린다(없으면 비회원으로 계속). */
export async function restoreSession(): Promise<void> {
  try {
    await reissue()
  }
  catch {
    tokenStore.set(null)
  }
}
