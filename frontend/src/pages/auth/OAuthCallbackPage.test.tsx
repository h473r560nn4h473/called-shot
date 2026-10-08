import { fireEvent, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { reissue } from '@/api/client'
import { listPosts } from '@/api/post'
import { tokenStore } from '@/auth/token'
import { page } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'

vi.mock('@/api/client', async (importOriginal) => ({ ...(await importOriginal<typeof import('@/api/client')>()), reissue: vi.fn() }))
vi.mock('@/api/post')
vi.mock('@/api/me', () => ({ fetchMe: vi.fn(() => new Promise(() => {})) }))
vi.mock('@/api/notification')

beforeEach(() => {
  sessionStorage.clear()
  vi.mocked(reissue).mockImplementation(async () => {
    tokenStore.set('token')
    return 'token'
  })
  vi.mocked(listPosts).mockResolvedValue({ pinned: [], posts: page([]) })
})

afterEach(() => tokenStore.set(null))

test('소셜 로그인 버튼은 로그인 뒤 돌아갈 곳을 기억해 둔다', async () => {
  renderRoute(`/login?next=${encodeURIComponent('/board')}`)
  const kakao = await screen.findByRole('link', { name: '카카오로 계속하기' })
  // 실제 이동(외부 사이트)은 막고 누를 때 하는 일만 본다
  kakao.addEventListener('click', (e) => e.preventDefault())
  fireEvent.click(kakao)

  expect(sessionStorage.getItem('called-shot:after-login')).toBe('/board')
})

test('소셜 로그인을 마치면 기억해 둔 화면으로 돌아간다', async () => {
  sessionStorage.setItem('called-shot:after-login', '/board')
  renderRoute('/oauth/callback')

  expect(await screen.findByRole('heading', { name: '교신' })).toBeInTheDocument()
  expect(sessionStorage.getItem('called-shot:after-login')).toBeNull()
})

test('기억해 둔 곳이 우리 사이트 밖이면 첫 화면으로 간다', async () => {
  sessionStorage.setItem('called-shot:after-login', '//evil.example')
  renderRoute('/oauth/callback')

  expect(await screen.findByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
})
