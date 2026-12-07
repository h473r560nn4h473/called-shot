import { createBrowserRouter, type RouteObject } from 'react-router'
import RootLayout from '@/layouts/RootLayout'
import { lazyPage as page } from '@/lib/lazyPage'
import NotFoundPage from '@/pages/NotFoundPage'
import PickPage from '@/pages/pick/PickPage'
import RouteErrorPage from '@/pages/RouteErrorPage'

/** 첫 화면(계시)만 처음에 받고 나머지 화면은 열 때 따로 받는다(첫 화면 파일을 가볍게). */
const me = () => import('@/pages/me/MeSubPages')
const storeSearch = () => import('@/pages/me/StoreSearchPage')
const storeReport = () => import('@/pages/storereport/StoreReportPage')
const reviewForm = () => import('@/pages/restaurant/ReviewFormPage')
const postForm = () => import('@/pages/board/PostFormPage')

export const routes: RouteObject[] = [
  {
    path: '/',
    element: <RootLayout />,
    errorElement: <RouteErrorPage />,
    children: [
      { index: true, element: <PickPage /> },
      { path: 'restaurants', lazy: page(storeSearch, 'StoreSearchRedirect') },
      { path: 'restaurants/:id', lazy: page(() => import('@/pages/restaurant/RestaurantDetailPage')) },
      { path: 'restaurants/:id/reviews/new', lazy: page(reviewForm) },
      { path: 'restaurants/:id/menu-submission', lazy: page(() => import('@/pages/restaurant/MenuSubmissionPage')) },
      { path: 'restaurants/:id/report', lazy: page(storeReport) },
      { path: 'store-reports/new', lazy: page(storeReport) },
      { path: 'reviews/:reviewId/edit', lazy: page(reviewForm) },
      { path: 'board', lazy: page(() => import('@/pages/board/BoardPage')) },
      { path: 'board/new', lazy: page(postForm) },
      { path: 'board/:id', lazy: page(() => import('@/pages/board/PostDetailPage')) },
      { path: 'board/:id/edit', lazy: page(postForm) },
      { path: 'notifications', lazy: page(() => import('@/pages/NotificationsPage')) },
      { path: 'login', lazy: page(() => import('@/pages/auth/LoginPage')) },
      { path: 'signup', lazy: page(() => import('@/pages/auth/SignupPage')) },
      { path: 'password/reset', lazy: page(() => import('@/pages/auth/PasswordResetPage')) },
      { path: 'oauth/callback', lazy: page(() => import('@/pages/auth/OAuthCallbackPage')) },
      { path: 'agree', lazy: page(() => import('@/pages/auth/AgreePage')) },
      { path: 'terms', lazy: page(() => import('@/pages/legal/TermsPage')) },
      { path: 'privacy', lazy: page(() => import('@/pages/legal/PrivacyPage')) },
      { path: 'location-terms', lazy: page(() => import('@/pages/legal/LocationTermsPage')) },
      { path: 'credits', lazy: page(() => import('@/pages/legal/CreditsPage')) },
      { path: 'me', lazy: page(() => import('@/pages/me/MePage')) },
      { path: 'me/profile', lazy: page(me, 'ProfileEditPage') },
      { path: 'me/password', lazy: page(me, 'PasswordChangePage') },
      { path: 'me/stores', lazy: page(storeSearch) },
      { path: 'me/social', lazy: page(me, 'SocialAccountsPage') },
      { path: 'me/menu-submissions', lazy: page(me, 'MenuSubmissionsPage') },
      { path: 'me/store-reports', lazy: page(me, 'StoreReportsPage') },
      { path: 'me/withdraw', lazy: page(me, 'WithdrawPage') },
      {
        path: 'admin',
        lazy: page(() => import('@/pages/admin/AdminLayout')),
        children: [
          { index: true, lazy: page(() => import('@/pages/admin/AdminDashboardPage')) },
          { path: 'reviews', lazy: page(() => import('@/pages/admin/AdminReviewsPage')) },
          { path: 'menu-submissions', lazy: page(() => import('@/pages/admin/AdminMenuSubmissionsPage')) },
          { path: 'store-reports', lazy: page(() => import('@/pages/admin/AdminStoreReportsPage')) },
          { path: 'reports', lazy: page(() => import('@/pages/admin/AdminReportsPage')) },
          { path: 'contents', lazy: page(() => import('@/pages/admin/AdminContentsPage')) },
          { path: 'users', lazy: page(() => import('@/pages/admin/AdminUsersPage')) },
          { path: 'restaurants', lazy: page(() => import('@/pages/admin/AdminRestaurantsPage')) },
          { path: 'logs', lazy: page(() => import('@/pages/admin/AdminLogsPage')) },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]

export const router = createBrowserRouter(routes)
