import { usePrefetchInfiniteQuery, useQuery } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { fetchRestaurant } from '@/api/restaurant'
import { useAuth } from '@/auth/useAuth'
import DarkMap from '@/components/DarkMap'
import PageHeader from '@/components/PageHeader'
import NotFoundPage from '@/pages/NotFoundPage'
import { Alert, Card, Spinner } from '@/components/ui'
import { CONVENIENCE_MENUS } from '@/lib/foodGroups'
import { formatCategory, formatDistance, kakaoMapLink } from '@/lib/format'
import { distanceMeters } from '@/lib/geo'
import { reviewListOptions } from '@/lib/listQueries'
import { useMediaQuery, WIDE_SCREEN } from '@/lib/useMediaQuery'
import { usePlace } from '@/lib/usePlace'
import ReviewSection from '@/pages/restaurant/ReviewSection'
import type { RestaurantDetail } from '@/types/content'
import type { Place } from '@/types/pick'

/** 가게 상세: 가게 정보·메뉴판·공개 리뷰. 넓은 화면에서는 가운데 한 칸의 카드로 보여 준다. */
export default function RestaurantDetailPage() {
  const id = Number(useParams().id)
  const wide = useMediaQuery(WIDE_SCREEN)
  const notice = (useLocation().state as { notice?: string } | null)?.notice
  const { isAdmin } = useAuth()
  const { state: place } = usePlace()
  const from = place.status === 'ready' ? place.place : undefined
  const detail = useQuery({ queryKey: ['restaurant', id], queryFn: () => fetchRestaurant(id), enabled: Number.isFinite(id) })
  // 후기는 가게 정보를 받은 뒤에 그려지지만 기다리지 않도록 함께 받기 시작한다
  usePrefetchInfiniteQuery(reviewListOptions(id, 'latest'))

  // 번호가 아닌 주소는 물어볼 것이 없어 끝없이 기다리게 된다
  if (!Number.isFinite(id)) return <NotFoundPage />
  if (detail.isPending) return wide ? <Column><Card><Spinner /></Card></Column> : <><PageHeader back /><Spinner /></>
  if (detail.isError) {
    const message = <div className="p-4"><Alert>{getErrorMessage(detail.error, '가게를 찾을 수 없어요.')}</Alert></div>
    return wide ? <Column title="가게"><Card>{message}</Card></Column> : <><PageHeader title="가게" back />{message}</>
  }

  const r = detail.data
  const distance = from ? Math.round(distanceMeters(from, r)) : undefined
  const meta = (
    <p className="text-[13px] opacity-80">
      {formatCategory(r.category)}
      {distance !== undefined && ` · ${formatDistance(distance)}`}
      {r.rating.count > 0 && (
        <> · <span className="text-gold">★</span> {r.rating.average?.toFixed(1)} ({r.rating.count})</>
      )}
    </p>
  )

  const body = (
    <>
      {notice && <Alert tone="info">{notice}</Alert>}
      <div className="grid gap-3.5 lg:grid-cols-2 lg:gap-5">
        <PlaceCard r={r} from={from ?? null} />
        <div>
          <MenuBoard r={r} />
          {/* 편의점은 상품이 너무 많아 메뉴를 받지 않는다. 관리자는 제보하지 않는다 */}
          {r.foodGroup !== 'CONVENIENCE' && !isAdmin && (
            <Link to={`/restaurants/${r.id}/menu-submission`}
                  className="mt-2.5 block rounded-md border-[1.5px] border-dashed border-[rgba(190,170,255,.45)] py-2.5 text-center text-[13px] font-bold text-sky">
              + 품목 등록 신청 (차림표 사진 첨부)
            </Link>
          )}
        </div>
      </div>
      <ReviewSection restaurantId={r.id} count={r.rating.count} />
    </>
  )

  if (wide) {
    return (
      <Column>
        <Card className="space-y-4 p-5">
          <div className="text-text">
            <h1 className="text-[26px] font-bold">{r.name}</h1>
            <div className="text-muted">{meta}</div>
          </div>
          {body}
        </Card>
      </Column>
    )
  }
  return (
    <>
      <PageHeader back>
        <h1 className="mt-3 text-[23px] font-black">{r.name}</h1>
        <div className="mt-0.5">{meta}</div>
      </PageHeader>
      <div className="space-y-3.5 px-3.5 pb-6">{body}</div>
    </>
  )
}

/** 넓은 화면의 가운데 한 칸 */
function Column({ title, children }: { title?: string; children: ReactNode }) {
  return (
    <>
      <PageHeader title={title} back />
      <div className="wide px-6 pb-8">{children}</div>
    </>
  )
}

function PlaceCard({ r, from }: { r: RestaurantDetail; from: Place | null }) {
  return (
    <Card className="p-3.5">
      <DarkMap from={from} to={{ lat: r.lat, lng: r.lng, name: r.name }} />
      <div className="mt-2.5 text-[13px] leading-relaxed text-muted">
        {(r.roadAddress ?? r.address) && <p>{r.roadAddress ?? r.address}</p>}
        <div className="mt-1.5 flex flex-wrap items-center justify-between gap-2">
          <a href={kakaoMapLink(r.name, r.lat, r.lng)} target="_blank" rel="noreferrer"
             className="inline-block rounded-md border border-[rgba(200,190,255,.4)] px-2.5 py-1.5 text-xs font-bold text-[#e3dfff]">
            카카오맵에서 길찾기
          </a>
          <Link to={`/restaurants/${r.id}/report`} className="text-xs text-sky underline underline-offset-2">
            정보가 다른가요? 제보하기
          </Link>
        </div>
        <p className="mt-2 text-[11px] text-muted">가게 정보: 소상공인시장진흥공단 상가정보</p>
      </div>
    </Card>
  )
}

/** 메뉴판. 가격은 점선으로 잇는다. 편의점은 흔한 상품 종류만 적는다. */
function MenuBoard({ r }: { r: RestaurantDetail }) {
  return (
    <section aria-label="차림표">
      <h2 className="mb-2 ml-0.5 flex items-baseline gap-1.5 text-sm font-bold">
        차림표 <span aria-hidden="true" className="font-logo text-[11px] tracking-[1.5px] text-muted">MENU</span>
      </h2>
      <div className="rounded-md border border-line bg-glass px-3.5 py-2">
        {r.foodGroup === 'CONVENIENCE' ? (
          <ul className="flex flex-wrap gap-1.5 py-1">
            {CONVENIENCE_MENUS.map((name) => (
              <li key={name} className="rounded-md border border-line px-2.5 py-1 text-[13px] text-text">{name}</li>
            ))}
          </ul>
        ) : r.menus.length === 0 ? (
          <p className="py-2 text-center text-sm text-muted">아직 등록된 품목이 없어요.</p>
        ) : (
          <ul>
            {r.menus.map((m, i) => (
              <li key={m.id} className="flex items-baseline gap-1.5 border-t border-dashed border-[rgba(170,150,255,.14)] py-1.5 text-sm first:border-t-0">
                {/* 첫 메뉴가 대표 메뉴라 별이 밝다 */}
                <span aria-hidden="true" className={`text-[10px] ${i === 0 ? 'text-gold' : 'text-[#8c84c4]'}`}>✦</span>
                <span>{m.name}</span>
                <span aria-hidden="true" className="flex-1 -translate-y-1 border-b-2 border-dotted border-[rgba(196,176,255,.3)]" />
                <span className="font-medium text-gold">{m.price === null ? '-' : m.price.toLocaleString('ko-KR')}</span>
              </li>
            ))}
          </ul>
        )}
        {r.menuBoardPhotoUrl && (
          <div className="mt-1.5 flex justify-end border-t border-dashed border-line pt-2 text-xs">
            <a href={r.menuBoardPhotoUrl} target="_blank" rel="noreferrer" className="font-bold text-sky">차림표 사진 보기 ›</a>
          </div>
        )}
      </div>
    </section>
  )
}
