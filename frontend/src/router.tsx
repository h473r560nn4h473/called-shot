import { createBrowserRouter, type RouteObject } from 'react-router'
import RootLayout from '@/layouts/RootLayout'
import AdminContentsPage from '@/pages/admin/AdminContentsPage'
import AdminDashboardPage from '@/pages/admin/AdminDashboardPage'
import AdminLayout from '@/pages/admin/AdminLayout'
import AdminLogsPage from '@/pages/admin/AdminLogsPage'
import AdminMenuSubmissionsPage from '@/pages/admin/AdminMenuSubmissionsPage'
import AdminReportsPage from '@/pages/admin/AdminReportsPage'
import AdminRestaurantsPage from '@/pages/admin/AdminRestaurantsPage'
import AdminReviewsPage from '@/pages/admin/AdminReviewsPage'
import AdminStoreReportsPage from '@/pages/admin/AdminStoreReportsPage'
import AdminUsersPage from '@/pages/admin/AdminUsersPage'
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
import NotFoundPage from '@/pages/NotFoundPage'
import NotificationsPage from '@/pages/NotificationsPage'
import PickPage from '@/pages/pick/PickPage'
import MenuSubmissionPage from '@/pages/restaurant/MenuSubmissionPage'
import RestaurantDetailPage from '@/pages/restaurant/RestaurantDetailPage'
import ReviewFormPage from '@/pages/restaurant/ReviewFormPage'
import RouteErrorPage from '@/pages/RouteErrorPage'
import StoreReportPage from '@/pages/storereport/StoreReportPage'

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
        element: <AdminLayout />,
        children: [
          { index: true, element: <AdminDashboardPage /> },
          { path: 'reviews', element: <AdminReviewsPage /> },
          { path: 'menu-submissions', element: <AdminMenuSubmissionsPage /> },
          { path: 'store-reports', element: <AdminStoreReportsPage /> },
          { path: 'reports', element: <AdminReportsPage /> },
          { path: 'contents', element: <AdminContentsPage /> },
          { path: 'users', element: <AdminUsersPage /> },
          { path: 'restaurants', element: <AdminRestaurantsPage /> },
          { path: 'logs', element: <AdminLogsPage /> },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]

export const router = createBrowserRouter(routes)
