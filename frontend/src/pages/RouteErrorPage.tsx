import { Link, useRouteError } from 'react-router'
import MiniBall from '@/components/MiniBall'
import PageHeader from '@/components/PageHeader'

/** 화면을 그리다 예상하지 못한 오류가 났을 때. */
export default function RouteErrorPage() {
  const error = useRouteError()
  if (import.meta.env.DEV) {
    console.error(error)
  }
  return (
    <div className="mx-auto min-h-dvh max-w-[480px] bg-night">
      <PageHeader title="Called Shot" />
      <div className="px-6 py-16 text-center">
        <MiniBall size={56} className="mx-auto mb-5" />
        <p className="text-xl font-bold text-text">문제가 생겼어요</p>
        <p className="mt-2 text-sm text-muted">잠시 뒤 다시 시도해 주세요.</p>
        <Link to="/" className="mt-6 inline-block rounded-md bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] px-5 py-2.5 text-sm font-bold text-white shadow-[0_0_14px_rgba(130,100,255,.35)]">
          홈으로
        </Link>
      </div>
    </div>
  )
}
