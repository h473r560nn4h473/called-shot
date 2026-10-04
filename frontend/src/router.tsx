import { createBrowserRouter, type RouteObject } from 'react-router'
import RootLayout from '@/layouts/RootLayout'
import BoardPage from '@/pages/BoardPage'
import LoginPage from '@/pages/auth/LoginPage'
import OAuthCallbackPage from '@/pages/auth/OAuthCallbackPage'
import PasswordResetPage from '@/pages/auth/PasswordResetPage'
import SignupPage from '@/pages/auth/SignupPage'
import MePage from '@/pages/me/MePage'
import {
  MenuSubmissionsPage, PasswordChangePage, ProfileEditPage, SocialAccountsPage, WithdrawPage,
} from '@/pages/me/MeSubPages'
import NotFoundPage from '@/pages/NotFoundPage'
import PickPage from '@/pages/pick/PickPage'
import RouteErrorPage from '@/pages/RouteErrorPage'

export const routes: RouteObject[] = [
  {
    path: '/',
    element: <RootLayout />,
    errorElement: <RouteErrorPage />,
    children: [
      { index: true, element: <PickPage /> },
      { path: 'board', element: <BoardPage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'signup', element: <SignupPage /> },
      { path: 'password/reset', element: <PasswordResetPage /> },
      { path: 'oauth/callback', element: <OAuthCallbackPage /> },
      { path: 'me', element: <MePage /> },
      { path: 'me/profile', element: <ProfileEditPage /> },
      { path: 'me/password', element: <PasswordChangePage /> },
      { path: 'me/social', element: <SocialAccountsPage /> },
      { path: 'me/menu-submissions', element: <MenuSubmissionsPage /> },
      { path: 'me/withdraw', element: <WithdrawPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]

export const router = createBrowserRouter(routes)
