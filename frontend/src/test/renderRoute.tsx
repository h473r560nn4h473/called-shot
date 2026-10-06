import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, type RenderResult } from '@testing-library/react'
import type { ReactNode } from 'react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { routes } from '@/router'

const testQueryClient = () => new QueryClient({ defaultOptions: { queries: { retry: false } } })

/** 주어진 경로로 앱 라우트를 렌더링한다. 테스트마다 새 QueryClient(재시도 없음)를 쓴다. */
export function renderRoute(path: string): RenderResult {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  return render(
    <QueryClientProvider client={testQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
}

/** 화면 일부(컴포넌트 하나)를 라우터·QueryClient 안에서 렌더링한다. */
export function renderWithProviders(ui: ReactNode): RenderResult {
  const router = createMemoryRouter([{ path: '*', element: ui }])
  return render(
    <QueryClientProvider client={testQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
}
