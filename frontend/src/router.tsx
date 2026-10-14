import type { ComponentType } from 'react'
import { createBrowserRouter, type RouteObject } from 'react-router'
import RootLayout from '@/layouts/RootLayout'
import AgreePage from '@/pages/auth/AgreePage'
import BoardPage from '@/pages/board/BoardPage'
import PostDetailPage from '@/pages/board/PostDetailPage'
import PostFormPage from '@/pages/board/PostFormPage'
import LoginPage from '@/pages/auth/LoginPage'
import OAuthCallbackPage from '@/pages/auth/OAuthCallbackPage'
import PasswordResetPage from '@/pages/auth/PasswordResetPage'
import SignupPage from '@/pages/auth/SignupPage'
import MePage from '@/pages/me/MePage'
import {
  MenuSubmissionsPage, PasswordChangePage, ProfileEditPage, SocialAccountsPage, StoreReportsPage, WithdrawPage,
} from '@/pages/me/MeSubPages'
import StoreSearchPage, { StoreSearchRedirect } from '@/pages/me/StoreSearchPage'
import CreditsPage from '@/pages/legal/CreditsPage'
import LocationTermsPage from '@/pages/legal/LocationTermsPage'
import PrivacyPage from '@/pages/legal/PrivacyPage'
import TermsPage from '@/pages/legal/TermsPage'
import NotFoundPage from '@/pages/NotFoundPage'
import NotificationsPage from '@/pages/NotificationsPage'
import PickPage from '@/pages/pick/PickPage'
import MenuSubmissionPage from '@/pages/restaurant/MenuSubmissionPage'
import RestaurantDetailPage from '@/pages/restaurant/RestaurantDetailPage'
import ReviewFormPage from '@/pages/restaurant/ReviewFormPage'
import RouteErrorPage from '@/pages/RouteErrorPage'
import StoreReportPage from '@/pages/storereport/StoreReportPage'

/** 관리자 화면은 관리자만 쓰므로 열 때 따로 불러온다(첫 화면 파일을 가볍게). */
const page = (load: () => Promise<{ default: ComponentType }>) => async () => ({ Component: (await load()).default })

export const routes: RouteObject[] = [
  {
    path: '/',
    element: <RootLayout />,
    errorElement: <RouteErrorPage />,
    children: [
      { index: true, element: <PickPage /> },
      { path: 'restaurants', element: <StoreSearchRedirect /> },
      { path: 'restaurants/:id', element: <RestaurantDetailPage /> },
      { path: 'restaurants/:id/reviews/new', element: <ReviewFormPage /> },
      { path: 'restaurants/:id/menu-submission', element: <MenuSubmissionPage /> },
      { path: 'restaurants/:id/report', element: <StoreReportPage /> },
      { path: 'store-reports/new', element: <StoreReportPage /> },
      { path: 'reviews/:reviewId/edit', element: <ReviewFormPage /> },
      { path: 'board', element: <BoardPage /> },
      { path: 'board/new', element: <PostFormPage /> },
      { path: 'board/:id', element: <PostDetailPage /> },
      { path: 'board/:id/edit', element: <PostFormPage /> },
      { path: 'notifications', element: <NotificationsPage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'signup', element: <SignupPage /> },
      { path: 'password/reset', element: <PasswordResetPage /> },
      { path: 'oauth/callback', element: <OAuthCallbackPage /> },
      { path: 'agree', element: <AgreePage /> },
      { path: 'terms', element: <TermsPage /> },
      { path: 'privacy', element: <PrivacyPage /> },
      { path: 'location-terms', element: <LocationTermsPage /> },
      { path: 'credits', element: <CreditsPage /> },
      { path: 'me', element: <MePage /> },
      { path: 'me/profile', element: <ProfileEditPage /> },
      { path: 'me/password', element: <PasswordChangePage /> },
      { path: 'me/stores', element: <StoreSearchPage /> },
      { path: 'me/social', element: <SocialAccountsPage /> },
      { path: 'me/menu-submissions', element: <MenuSubmissionsPage /> },
      { path: 'me/store-reports', element: <StoreReportsPage /> },
      { path: 'me/withdraw', element: <WithdrawPage /> },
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
