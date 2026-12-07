import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, type RenderResult } from '@testing-library/react'
import type { ReactNode } from 'react'
import { createMemoryRouter, RouterProvider, type RouteObject } from 'react-router'
import { routes } from '@/router'

/** 따로 받는 화면을 미리 다 불러 둔다. 그래야 테스트가 렌더링한 바로 뒤에 화면을 찾을 수 있다 */
async function loadAll(list: RouteObject[]): Promise<RouteObject[]> {
  return Promise.all(list.map(async (route) => {
    const { lazy, children, ...rest } = route
    const loaded = typeof lazy === 'function' ? await lazy() : {}
    return { ...rest, ...loaded, ...(children ? { children: await loadAll(children) } : {}) } as RouteObject
  }))
}

const loadedRoutes = await loadAll(routes)

const testQueryClient = () => new QueryClient({ defaultOptions: { queries: { retry: false } } })

/** 주어진 경로로 앱 라우트를 렌더링한다. 테스트마다 새 QueryClient(재시도 없음)를 쓴다. */
export function renderRoute(path: string): RenderResult {
  const router = createMemoryRouter(loadedRoutes, { initialEntries: [path] })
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
