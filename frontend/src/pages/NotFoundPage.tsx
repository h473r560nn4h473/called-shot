import { Link } from 'react-router'
import MiniBall from '@/components/MiniBall'
import PageHeader from '@/components/PageHeader'

export default function NotFoundPage() {
  return (
    <>
      <PageHeader title="Called Shot" />
      <div className="px-6 py-16 text-center">
        <MiniBall size={56} className="mx-auto mb-5" />
        <p className="font-logo text-4xl font-bold text-gold">404</p>
        <p className="mt-3 text-xl font-bold text-text">페이지를 찾을 수 없어요</p>
        <Link to="/" className="mt-6 inline-block rounded-md bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] px-5 py-2.5 text-sm font-bold text-white shadow-[0_0_14px_rgba(130,100,255,.35)]">
          홈으로
        </Link>
      </div>
    </>
  )
}
