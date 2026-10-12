import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import {
  actionLogs, approveReview, approveStoreReport, contents, fetchDashboard, fetchStoreReportEvidence, hideContent, hideRestaurant,
  menuSubmissionQueue, rejectReview, rejectStoreReport, reportDetail, reportQueue, resolveReport, reviewMenuSubmission, reviewQueue,
  searchAdminRestaurants, searchUsers, storeReportQueue, suspendUser, updateMenu,
} from '@/api/admin'
import { fetchRestaurant } from '@/api/restaurant'
import { tokenStore } from '@/auth/token'
import { logIn, ME, page, restaurant, review } from '@/test/fixtures'
import { renderRoute } from '@/test/renderRoute'
import type { AdminStoreReport } from '@/types/admin'

vi.mock('@/api/admin')
vi.mock('@/api/restaurant')
vi.mock('@/api/me')
vi.mock('@/api/notification')

const ADMIN = { ...ME, role: 'ADMIN' as const }

beforeEach(() => logIn(ADMIN))
afterEach(() => tokenStore.set(null))

test('관리자가 아니면 관리자 화면을 막는다', async () => {
  logIn(ME)
  renderRoute('/admin')

  expect(await screen.findByText('관리자만 볼 수 있어요.')).toBeInTheDocument()
  expect(fetchDashboard).not.toHaveBeenCalled()
})

test('대시보드: 대기 건수와 많이 뽑힌 가게를 보여 주고 기간을 바꿀 수 있다', async () => {
  vi.mocked(fetchDashboard).mockResolvedValue({
    days: 7, dailySignups: [{ date: '2026-10-01', count: 2 }], dailyPicks: [{ date: '2026-10-01', count: 9 }],
    topRestaurants: [{ id: 7, name: '별 국밥', pickCount: 12 }], topMenus: [],
    pendingReviews: 3, pendingReports: 1, publicReviews: 40, posts: 8,
  })
  renderRoute('/admin')

  const pending = await screen.findByRole('link', { name: /리뷰 승인 대기/ })
  expect(pending).toHaveTextContent('3')
  expect(pending).toHaveAttribute('href', '/admin/reviews')
  expect(screen.getByText('별 국밥')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '30일' }))
  expect(fetchDashboard).toHaveBeenLastCalledWith(30)
})

test('리뷰 승인: 확인한 수정 시각과 함께 승인하고, 반려는 사유를 받는다', async () => {
  vi.mocked(reviewQueue).mockResolvedValue(page([
    { review: review({ id: 4, status: 'PENDING', updatedAt: '2026-10-02T12:00:00' }), receiptUrl: '/api/admin/reviews/4/receipt' },
    { review: review({ id: 5, status: 'PENDING', content: '별로', updatedAt: '2026-10-02T13:00:00' }), receiptUrl: null },
  ]))
  vi.mocked(approveReview).mockResolvedValue()
  vi.mocked(rejectReview).mockResolvedValue()
  renderRoute('/admin/reviews')

  const first = (await screen.findByText('국물이 진해요')).closest('li')!
  await userEvent.click(within(first).getByRole('button', { name: '승인' }))
  expect(approveReview).toHaveBeenCalledWith(4, '2026-10-02T12:00:00')

  const second = screen.getByText('별로').closest('li')!
  expect(within(second).getByText(/영수증이 지워졌어요/)).toBeInTheDocument()
  await userEvent.click(within(second).getByRole('button', { name: '반려' }))
  const dialog = await screen.findByRole('dialog', { name: '리뷰 반려' })
  await userEvent.type(within(dialog).getByLabelText('반려 사유'), '영수증이 흐려요')
  await userEvent.click(within(dialog).getByRole('button', { name: '반려하기' }))
  expect(rejectReview).toHaveBeenCalledWith(5, '영수증이 흐려요', '2026-10-02T13:00:00')
})

test('메뉴 신청: 뺀 메뉴는 반려 사유와 함께 반려하고 나머지만 승인한다', async () => {
  vi.mocked(menuSubmissionQueue).mockResolvedValue(page([{
    id: 2, restaurantId: 7, restaurantName: '별 국밥', photoUrl: '/uploads/menu/a.jpg', status: 'PENDING', rejectReason: null,
    items: [{ id: 10, name: '순대국밥', price: 9000, status: 'PENDING' }, { id: 11, name: '공깃밥', price: null, status: 'PENDING' }],
    createdAt: '2026-10-02T12:00:00', submitterId: 3, submitterNickname: '파도타기',
  }]))
  vi.mocked(reviewMenuSubmission).mockResolvedValue()
  renderRoute('/admin/menu-submissions')

  await userEvent.click(await screen.findByRole('checkbox', { name: /공깃밥/ }))
  await userEvent.type(screen.getByLabelText('뺀 메뉴의 반려 사유'), '사진에 없어요')
  await userEvent.click(screen.getByRole('button', { name: '처리하기' }))

  expect(reviewMenuSubmission).toHaveBeenCalledWith(2, [10], '사진에 없어요')
})

test('신고: 대상과 신고 사유를 보고 숨김 처리한다', async () => {
  vi.mocked(reportQueue).mockResolvedValue(page([{
    targetType: 'COMMENT', targetId: 9, reportCount: 2, lastReportedAt: '2026-10-03T12:00:00', preview: '거친 댓글', targetHidden: false, targetDeleted: false,
  }]))
  vi.mocked(reportDetail).mockResolvedValue({
    targetType: 'COMMENT', targetId: 9, ownerId: 3, preview: '거친 댓글', hidden: false, deleted: false,
    reports: [{ id: 1, reporter: { id: 4, nickname: '조개', profileImageUrl: null }, reason: 'ABUSE', detail: '욕설이 있어요', createdAt: '2026-10-03T12:00:00' }],
  })
  vi.mocked(resolveReport).mockResolvedValue()
  renderRoute('/admin/reports')

  await userEvent.click(await screen.findByRole('button', { name: /거친 댓글/ }))
  expect(await screen.findByText('욕설이 있어요')).toBeInTheDocument()
  expect(screen.getByText('욕설·비하')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '숨김 처리' }))

  expect(resolveReport).toHaveBeenCalledWith('COMMENT', 9)
})

test('콘텐츠: 종류를 바꿔 보고 숨긴다', async () => {
  vi.mocked(contents).mockResolvedValue(page([{
    id: 6, ownerId: 3, preview: '광고 댓글', open: true, reportable: true, hidden: false, deleted: false, createdAt: '2026-10-03T12:00:00',
  }]))
  vi.mocked(hideContent).mockResolvedValue()
  renderRoute('/admin/contents')

  await userEvent.click(await screen.findByRole('button', { name: '댓글' }))
  expect(contents).toHaveBeenLastCalledWith('COMMENT', 'ALL', 0)
  const row = (await screen.findByText('광고 댓글')).closest('li')!
  await userEvent.click(within(row).getByRole('button', { name: '숨기기' }))

  expect(hideContent).toHaveBeenCalledWith('COMMENT', 6)
})

test('회원: 기간을 정해 정지한다', async () => {
  vi.mocked(searchUsers).mockResolvedValue(page([{
    id: 3, email: 'wave@calledshot.test', nickname: '파도타기', role: 'USER', status: 'ACTIVE', suspendedUntil: null, createdAt: '2026-09-02T12:00:00',
  }]))
  vi.mocked(suspendUser).mockResolvedValue()
  renderRoute('/admin/users')

  await userEvent.click(await screen.findByRole('button', { name: '정지' }))
  const dialog = await screen.findByRole('dialog', { name: '파도타기 정지' })
  await userEvent.selectOptions(within(dialog).getByLabelText('기간'), '7')
  await userEvent.type(within(dialog).getByLabelText('정지 사유'), '도배')
  await userEvent.click(within(dialog).getByRole('button', { name: '정지하기' }))

  expect(suspendUser).toHaveBeenCalledWith(3, 7, '도배')
})

test('음식점: 사유를 적어 숨긴다', async () => {
  vi.mocked(searchAdminRestaurants).mockResolvedValue(page([{
    id: 7, name: '별 국밥', source: 'PUBLIC_DATA', category: '음식 › 한식 › 국/탕/찌개류', roadAddress: '바다로 1', hidden: false, hiddenReason: null,
  }]))
  vi.mocked(hideRestaurant).mockResolvedValue()
  renderRoute('/admin/restaurants')

  await userEvent.click(await screen.findByRole('button', { name: '숨기기' }))
  const dialog = await screen.findByRole('dialog', { name: '별 국밥 숨기기' })
  await userEvent.type(within(dialog).getByLabelText('숨기는 이유'), '폐업')
  await userEvent.click(within(dialog).getByRole('button', { name: '숨기기' }))

  expect(hideRestaurant).toHaveBeenCalledWith(7, '폐업')
})

test('조치 이력: 조치 종류로 거른다', async () => {
  vi.mocked(actionLogs).mockResolvedValue(page([{
    id: 1, admin: { id: 1, nickname: '별지기', profileImageUrl: null }, action: 'SUSPEND', targetType: 'USER', targetId: 3, memo: '도배', createdAt: '2026-10-03T12:00:00',
  }]))
  renderRoute('/admin/logs')

  expect(await screen.findByText('회원 정지')).toBeInTheDocument()
  await userEvent.selectOptions(screen.getByLabelText('조치'), 'HIDE')
  expect(actionLogs).toHaveBeenLastCalledWith({ action: 'HIDE', targetType: undefined, page: 0 })
})

test('음식점: 가게 메뉴의 이름과 가격을 고친다(가격을 비우면 가격 없음)', async () => {
  vi.mocked(searchAdminRestaurants).mockResolvedValue(page([{
    id: 7, name: '별 국밥', source: 'PUBLIC_DATA', category: '음식 › 한식 › 국/탕/찌개류', roadAddress: '바다로 1', hidden: false, hiddenReason: null,
  }]))
  vi.mocked(fetchRestaurant).mockResolvedValue(restaurant())
  vi.mocked(updateMenu).mockResolvedValue()
  renderRoute('/admin/restaurants')

  await userEvent.click(await screen.findByRole('button', { name: '메뉴' }))
  const dialog = await screen.findByRole('dialog', { name: '별 국밥 메뉴' })
  const price = within(dialog).getByLabelText('순대국밥 가격')
  await userEvent.clear(price)
  await userEvent.type(price, '9500')
  await userEvent.click(within(dialog).getByRole('button', { name: '순대국밥 저장' }))
  expect(updateMenu).toHaveBeenCalledWith(3, '순대국밥', 9500)

  await userEvent.clear(within(dialog).getByLabelText('공깃밥 이름'))
  await userEvent.type(within(dialog).getByLabelText('공깃밥 이름'), '흰쌀밥')
  await userEvent.click(within(dialog).getByRole('button', { name: '공깃밥 저장' }))
  expect(updateMenu).toHaveBeenLastCalledWith(4, '흰쌀밥', null)
})

const STORE_REPORT: AdminStoreReport = {
  id: 5, type: 'CLOSURE', status: 'PENDING', userId: 2, nickname: '파도타기', restaurantId: 7, restaurantName: '별 국밥',
  restaurantFoodGroup: 'KOREAN', restaurantAddress: '바다로 1', name: null, foodGroup: null, address: null, lat: null, lng: null,
  description: '간판이 내려갔어요', rejectReason: null, evidenceIds: [11], createdAt: '2026-10-05T12:00:00',
}

test('가게 제보: 폐업 증거를 보고 승인하거나 사유를 적어 반려한다', async () => {
  vi.mocked(storeReportQueue).mockResolvedValue(page([
    STORE_REPORT,
    { ...STORE_REPORT, id: 6, type: 'NEW', restaurantId: null, restaurantName: null, restaurantFoodGroup: null, restaurantAddress: null,
      name: '새 분식', foodGroup: 'SNACK', address: '문래로 1', lat: 37.518, lng: 126.894, description: null, evidenceIds: [] },
  ]))
  vi.mocked(fetchStoreReportEvidence).mockResolvedValue(new Blob(['e'], { type: 'image/png' }))
  vi.mocked(approveStoreReport).mockResolvedValue()
  vi.mocked(rejectStoreReport).mockResolvedValue()
  renderRoute('/admin/store-reports')

  const closure = (await screen.findByText('간판이 내려갔어요')).closest('li')!
  expect(within(closure).getByText('폐업')).toBeInTheDocument()
  await userEvent.click(within(closure).getByRole('button', { name: '증거 보기' }))
  expect(await within(closure).findByRole('img', { name: '증거 사진 1' })).toBeInTheDocument()
  expect(fetchStoreReportEvidence).toHaveBeenCalledWith(5, 11)
  await userEvent.click(within(closure).getByRole('button', { name: '승인' }))
  expect(approveStoreReport).toHaveBeenCalledWith(5)

  const added = screen.getByText('새 분식').closest('li')!
  expect(within(added).getByText(/분식 · 문래로 1/)).toBeInTheDocument()
  await userEvent.click(within(added).getByRole('button', { name: '반려' }))
  const dialog = await screen.findByRole('dialog', { name: '가게 제보 반려' })
  await userEvent.type(within(dialog).getByLabelText('반려 사유'), '이미 있는 가게예요')
  await userEvent.click(within(dialog).getByRole('button', { name: '반려하기' }))
  expect(rejectStoreReport).toHaveBeenCalledWith(6, '이미 있는 가게예요')
})

test('가게 제보: 다른 관리자가 먼저 처리했으면 알려 주고 목록을 다시 불러온다', async () => {
  vi.mocked(storeReportQueue).mockResolvedValue(page([STORE_REPORT]))
  const config = { headers: new AxiosHeaders() }
  const response = { status: 409, data: { code: 'STORE_REPORT_NOT_PENDING', message: '이미 처리된 제보입니다.' }, headers: {}, config, statusText: '' } as AxiosResponse
  vi.mocked(approveStoreReport).mockRejectedValue(new AxiosError('conflict', 'ERR_BAD_REQUEST', config, null, response))
  renderRoute('/admin/store-reports')

  const card = (await screen.findByText('간판이 내려갔어요')).closest('li')!
  await userEvent.click(within(card).getByRole('button', { name: '승인' }))

  expect(await screen.findByText('이미 처리된 제보입니다.')).toBeInTheDocument()
  await waitFor(() => expect(storeReportQueue).toHaveBeenCalledTimes(2))
})

test('음식점: 회원 제보로 생긴 가게에는 표시가 붙는다', async () => {
  vi.mocked(searchAdminRestaurants).mockResolvedValue(page([{
    id: 8, name: '새 분식', source: 'MEMBER', category: '분식', roadAddress: '문래로 1', hidden: false, hiddenReason: null,
  }]))
  renderRoute('/admin/restaurants')

  expect(await screen.findByText('회원 제보')).toBeInTheDocument()
})

const DASHBOARD = {
  days: 7, dailySignups: [{ date: '2026-10-01', count: 2 }], dailyPicks: [{ date: '2026-10-01', count: 9 }],
  topRestaurants: [{ id: 7, name: '별 국밥', pickCount: 12 }],
  topMenus: [{ id: 3, name: '순대국밥', restaurantId: 7, restaurantName: '별 국밥', pickCount: 5 }],
  pendingReviews: 3, pendingReports: 0, publicReviews: 40, posts: 8,
}

test('dashboardUsesPlainWords: 관리자 화면은 쉬운 말로 많이 나온 가게·메뉴와 나온 횟수를 보여 준다', async () => {
  vi.mocked(fetchDashboard).mockResolvedValue(DASHBOARD)
  renderRoute('/admin')

  expect(await screen.findByText(/많이 나온 가게/)).toBeInTheDocument()
  expect(screen.getByText(/많이 나온 메뉴/)).toBeInTheDocument()
  expect(screen.getAllByText(/나온 횟수/).length).toBeGreaterThan(0)
  expect(screen.getByRole('heading', { name: '일별 신규 가입' })).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: '일별 추천 횟수' })).toBeInTheDocument()
  expect(screen.queryByText(/뽑힌/)).not.toBeInTheDocument()
  expect(screen.queryByText(/뽑기 수/)).not.toBeInTheDocument()
})

test('pendingTilesHighlighted: 대기가 있는 칸만 강조 상태가 된다', async () => {
  vi.mocked(fetchDashboard).mockResolvedValue(DASHBOARD)
  renderRoute('/admin')

  const pending = await screen.findByRole('link', { name: /리뷰 승인 대기/ })
  expect(pending).toHaveAttribute('data-highlighted', 'true')
  expect(screen.getByRole('link', { name: /신고 대기/ })).not.toHaveAttribute('data-highlighted')
})
