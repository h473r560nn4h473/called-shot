import { createBrowserRouter, type RouteObject } from 'react-router'
import RootLayout from '@/layouts/RootLayout'
import BoardPage from '@/pages/BoardPage'
import MePage from '@/pages/MePage'
import NotFoundPage from '@/pages/NotFoundPage'
import PickPage from '@/pages/PickPage'
import RouteErrorPage from '@/pages/RouteErrorPage'

export const routes: RouteObject[] = [
  {
    path: '/',
    element: <RootLayout />,
    errorElement: <RouteErrorPage />,
    children: [
      { index: true, element: <PickPage /> },
      { path: 'board', element: <BoardPage /> },
      { path: 'me', element: <MePage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]

export const router = createBrowserRouter(routes)
