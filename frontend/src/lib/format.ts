/** "음식 › 한식 › 국/탕/찌개류" → "한식 › 국/탕/찌개류" (맨 앞 대분류는 뗀다) */
export function formatCategory(category: string): string {
  const parts = category.split('›').map((part) => part.trim()).filter(Boolean)
  if ((parts[0] === '음식' || parts[0] === '소매') && parts.length > 1) parts.shift()
  return parts.join(' › ')
}

/** 카카오맵에서 그 자리를 보여 주는 링크. 이름의 쉼표는 구분자와 섞이지 않게 인코딩된다. */
export function kakaoMapLink(name: string, lat: number, lng: number): string {
  return `https://map.kakao.com/link/map/${encodeURIComponent(name)},${lat},${lng}`
}

export function formatDistance(meters: number): string {
  return meters < 1000 ? `${Math.round(meters)}m` : `${(meters / 1000).toFixed(1)}km`
}

export function formatPrice(price: number): string {
  return `${price.toLocaleString('ko-KR')}원`
}

/** 오늘 날짜(이 기기 시간대)를 "2026-10-04" 꼴로 */
export function todayIso(): string {
  const now = new Date()
  const local = new Date(now.getTime() - now.getTimezoneOffset() * 60_000)
  return local.toISOString().slice(0, 10)
}

/** "2026-10-02T12:00:00" → "10월 2일" */
export function formatDay(iso: string): string {
  const [, month, day] = iso.slice(0, 10).split('-').map(Number)
  return `${month}월 ${day}일`
}
