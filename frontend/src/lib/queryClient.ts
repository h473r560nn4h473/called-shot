import { QueryClient } from '@tanstack/react-query'
import { shouldRetry } from '@/lib/retry'

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: { retry: shouldRetry, staleTime: 30_000, refetchOnWindowFocus: false },
    mutations: { retry: false },
  },
})
