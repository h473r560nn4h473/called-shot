import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router'
import { getErrorMessage } from '@/api/client'
import { searchRestaurants } from '@/api/restaurant'
import { useAuth } from '@/auth/useAuth'
import LocationConsentDialog from '@/components/LocationConsentDialog'
import PageHeader from '@/components/PageHeader'
import PlaceForm from '@/components/PlaceForm'
import { Alert, Card, Spinner } from '@/components/ui'
import { formatCategory, formatDistance } from '@/lib/format'
import { usePlace } from '@/lib/usePlace'
import { LoginPrompt } from '@/pages/me/MePage'

/** 성좌에서 들어가는 가게 검색. 이름으로 찾아 가까운 순으로 보여 준다. */
export default function StoreSearchPage() {
  const { isLoggedIn } = useAuth()
  const [params] = useSearchParams()
  if (!isLoggedIn) return <LoginPrompt next="/me/stores" title="가게 검색" />
  return (
    <>
      <PageHeader title="가게 검색" back><SearchBox key={params.get('q')} /></PageHeader>
      <div className="narrow px-3.5 pb-6"><SearchResults /></div>
    </>
  )
}

/** 예전 가게 목록 주소로 들어오면 검색 화면(로그인하지 않았으면 성좌)으로 보낸다. */
export function StoreSearchRedirect() {
  const { isLoggedIn } = useAuth()
  const { search } = useLocation()
  return <Navigate to={isLoggedIn ? `/me/stores${search}` : '/me'} replace />
}

/** 검색어가 바뀌면(뒤로 가기 등) 새로 그려 입력칸을 맞춘다. */
function SearchBox() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const [query, setQuery] = useState(params.get('q') ?? '')

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const trimmed = query.trim()
    if (trimmed) navigate(`/me/stores?q=${encodeURIComponent(trimmed)}`)
  }

  return (
    <form onSubmit={submit} className="mt-3 flex gap-2" role="search">
      <label htmlFor="restaurant-query" className="sr-only">가게 이름</label>
      <input
        id="restaurant-query"
        value={query}
        maxLength={50}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="가게 이름"
        className="min-w-0 flex-1 rounded-md border border-line bg-white/5 px-3.5 py-2.5 text-[15px] text-text outline-none focus:border-[#8f7cf0]"
      />
      <button type="submit" className="rounded-md bg-[linear-gradient(180deg,var(--color-violet),var(--color-violet-dark))] px-4 text-[15px] font-bold text-white shadow-[0_0_14px_rgba(130,100,255,.35)]">찾기</button>
    </form>
  )
}

function SearchResults() {
  const [params] = useSearchParams()
  const q = params.get('q')?.trim() ?? ''
  const { state: place, choose, locateHere, agreeLocation, declineLocation } = usePlace()
  // 회원 정보를 받는 중에는 동의한 회원일 수 있어 동의 창을 띄우지 않는다
  const { loading: authLoading } = useAuth()
  const [editingPlace, setEditingPlace] = useState(false)
  const ready = place.status === 'ready' ? place.place : undefined

  const results = useQuery({
    queryKey: ['restaurants', 'search', q, ready?.lat, ready?.lng],
    queryFn: () => searchRestaurants({ query: q, lat: ready!.lat, lng: ready!.lng }),
    enabled: q !== '' && ready !== undefined,
  })

  return (
    <div className="space-y-3">
      {place.status === 'needConsent' && !authLoading && <LocationConsentDialog onAgree={agreeLocation} onDecline={declineLocation} />}
      {place.status === 'needAddress' || editingPlace ? (
        <PlaceForm
          denied={place.status === 'needAddress'}
          canCancel={place.status === 'ready'}
          onFound={(found) => {
            choose(found)
            setEditingPlace(false)
          }}
          onHere={() => {
            locateHere()
            setEditingPlace(false)
          }}
          onCancel={() => setEditingPlace(false)}
        />
      ) : (
        <p className="px-1 text-xs text-muted">
          <span aria-hidden="true">📍 </span>
          {ready ? `${ready.label}에서 가까운 순` : '위치 확인 중…'}
          {' · '}
          <button type="button" onClick={() => setEditingPlace(true)} className="text-sky underline underline-offset-2">위치 변경</button>
        </p>
      )}

      {q === '' && <Card className="p-6 text-center text-sm text-muted">가게 이름으로 찾아보세요.</Card>}
      {results.isFetching && <Spinner label="가게를 찾는 중" />}
      {results.isError && <Alert>{getErrorMessage(results.error, '가게를 찾지 못했어요.')}</Alert>}
      {results.isSuccess && results.data.length === 0 && (
        <Card className="p-6 text-center text-sm text-muted">
          찾는 가게가 없어요.
          <NewStoreLink />
        </Card>
      )}
      {results.isSuccess && results.data.length > 0 && (
        <Card className="overflow-hidden">
          <ul>
            {results.data.map((r) => (
              <li key={r.id} className="border-t border-line first:border-t-0">
                <Link
                  to={`/restaurants/${r.id}`}
                  className="flex items-start gap-2.5 px-4 py-3"
                >
                  <span aria-hidden="true" className="mt-0.5 text-gold">✦</span>
                  <span className="min-w-0 flex-1">
                    <b className="block text-[15px]">{r.name}</b>
                    <span className="block text-xs text-muted">{formatCategory(r.category)} · {formatDistance(r.distanceM)}</span>
                    {r.address && <span className="block truncate text-xs text-muted/80">{r.address}</span>}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {results.isSuccess && results.data.length > 0 && <p className="text-center text-xs text-muted"><NewStoreLink /></p>}
    </div>
  )
}

function NewStoreLink() {
  const { isAdmin } = useAuth()
  if (isAdmin) return null
  return (
    <Link to="/store-reports/new" className="mt-2 block text-sky underline underline-offset-2">
      찾는 가게가 없나요? 새 가게 제보
    </Link>
  )
}
