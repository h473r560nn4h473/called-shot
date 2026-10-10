import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { expect, test, vi } from 'vitest'
import indexHtml from '../index.html?raw'
import RouteErrorPage from '@/pages/RouteErrorPage'
import { renderRoute } from '@/test/renderRoute'

test('없는 경로는 NotFound 페이지와 홈 링크', () => {
  renderRoute('/nope')

  expect(screen.getByText('페이지를 찾을 수 없어요')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: '홈으로' })).toHaveAttribute('href', '/')
})

test('하단 탭으로 계시·교신·성좌에 갈 수 있다', () => {
  renderRoute('/board')

  const tabs = screen.getByRole('navigation', { name: '주요 메뉴' })
  expect(tabs).toHaveTextContent('계시')
  expect(within(tabs).queryByRole('link', { name: /가게/ })).not.toBeInTheDocument()
  expect(screen.getByRole('link', { name: /교신/ })).toHaveAttribute('href', '/board')
  expect(screen.getByRole('link', { name: '점등' })).toHaveAttribute('href', '/login?next=%2Fboard')
})

test('화면을 그리다 오류가 나면 오류 화면과 홈 링크를 보여 준다', () => {
  vi.spyOn(console, 'error').mockImplementation(() => {})
  const Broken = () => {
    throw new Error('boom')
  }
  const router = createMemoryRouter([{ path: '/', element: <Broken />, errorElement: <RouteErrorPage /> }])
  render(
    <QueryClientProvider client={new QueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )

  expect(screen.getByText('문제가 생겼어요')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: '홈으로' })).toHaveAttribute('href', '/')
})

test('documentTitleIsCalledShot', () => {
  // 문서 제목과 주소창 색은 index.html 이 정한다(라우터는 제목을 바꾸지 않는다)
  expect(indexHtml).toContain('<title>Called Shot</title>')
  expect(indexHtml).toContain('<meta name="theme-color" content="#06050e" />')
})
