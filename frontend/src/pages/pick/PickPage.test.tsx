import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { fetchMe } from '@/api/me'
import { geocode, pick } from '@/api/pick'
import { tokenStore } from '@/auth/token'
import { BACKGROUND_BALL_Y } from '@/lib/constellations'
import { defaultGroups } from '@/lib/foodGroups'
import { kakaoMapLink } from '@/lib/format'
import { saveLocationConsent } from '@/lib/locationConsent'
import { loadPostcode, type PostcodeApi } from '@/lib/postcode'
import { CAT_CHANCE, rareDeps, RARE_CHANCE } from '@/lib/rareOracle'
import { allowLocation, denyLocation, logIn, ME } from '@/test/fixtures'
import { fakePostcode } from '@/test/postcode'
import { renderRoute } from '@/test/renderRoute'
import type { PickResult } from '@/types/pick'

vi.mock('@/api/pick')
vi.mock('@/api/notification')
vi.mock('@/lib/postcode')
vi.mock('@/api/me', () => ({ fetchMe: vi.fn(() => new Promise(() => {})) }))

const SOUP: PickResult = {
  restaurant: { id: 7, name: '별 국밥', foodGroup: 'KOREAN', category: '음식 › 한식 › 국/탕/찌개류', lat: 37.501, lng: 127.002 },
  menu: { id: 3, name: '순대국밥', price: 9000, isDefault: false },
  distanceM: 320,
}

/** 굴리기 시작부터 문이 다 열릴 때까지 넉넉히(두 바퀴 약 1.5초 + 정면 복귀 0.75초 + 열림 0.8초) */
const ROLL_MS = 6000
/** 닫힘 0.65초 + 쉬는 자세로 돌아가기 0.75초보다 넉넉히 */
const CLOSE_MS = 2000

function apiError(status: number, code: string, message: string) {
  const config = { headers: new AxiosHeaders() }
  const response = { status, data: { code, message }, headers: {}, config, statusText: '' } as AxiosResponse
  return new AxiosError(message, 'ERR_BAD_REQUEST', config, null, response)
}

/** 공 움직임을 가짜 시계로 돌린다. 화면 갱신(requestAnimationFrame)은 16ms 타이머로 바꾼다. */
function fakeClock() {
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval', 'Date', 'performance'] })
  vi.stubGlobal('requestAnimationFrame', (cb: FrameRequestCallback) => setTimeout(() => cb(performance.now()), 16))
  vi.stubGlobal('cancelAnimationFrame', (id: ReturnType<typeof setTimeout>) => clearTimeout(id))
}

/** 시간을 조금씩 흘린다. act 안에서는 화면이 끝에 한 번만 바뀌므로 문 상태가 바뀌는 사이사이 화면을 갱신해 준다. */
async function wait(ms: number) {
  for (let passed = 0; passed < ms; passed += 100) {
    await act(async () => {
      await vi.advanceTimersByTimeAsync(Math.min(100, ms - passed))
    })
  }
}

/** 키보드로 공을 굴리고 문이 다 열릴 때까지 기다린다. */
async function roll() {
  fireEvent.keyDown(screen.getByRole('button', { name: '공 굴리기' }), { key: 'Enter' })
  await wait(ROLL_MS)
}

/** 위치 없이 굴렸을 때 문이 다 열릴 때까지(정면 복귀 0.75초 + 열림 0.8초) */
const QUICK_OPEN_MS = 1700
/** 문이 다 열리고 1.4초 뒤 범위 창이 뜬 다음까지 */
const SHEET_SHOWN_MS = 3300

/** 공을 끌기 시작해 distance(px)만 움직이고 놓는다. 8px 를 넘어야 끌기로 친다. */
function startRolling(distance = 12) {
  const ball = screen.getByRole('button', { name: '공 굴리기' })
  fireEvent.pointerDown(ball, { pointerId: 1, button: 0, clientX: 100, clientY: 100 })
  fireEvent.pointerMove(ball, { pointerId: 1, clientX: 100 + distance, clientY: 100 })
  fireEvent.pointerUp(ball, { pointerId: 1, clientX: 100 + distance, clientY: 100 })
}

function revelation() {
  return screen.getByRole('group', { name: '계시' })
}

function summary() {
  return screen.getByRole('button', { name: /반경 / })
}

/** 화면에 보이는 글자와 화면 낭독기용 이름을 모두 모은다. */
function allWords() {
  const labels = Array.from(document.body.querySelectorAll('[aria-label]')).map((el) => el.getAttribute('aria-label'))
  return [document.body.textContent, ...labels].join(' ')
}

beforeEach(() => {
  localStorage.clear()
  saveLocationConsent()
  allowLocation()
  vi.mocked(pick).mockReset()
  vi.mocked(pick).mockResolvedValue(SOUP)
  // 주소 찾기 창은 따로 정하지 않으면 열리기만 하고 아무것도 고르지 않는다
  vi.mocked(loadPostcode).mockReset()
  vi.mocked(loadPostcode).mockReturnValue(new Promise(() => {}))
  rareDeps.chance = 0
  rareDeps.catChance = 0
})

afterEach(() => {
  rareDeps.chance = RARE_CHANCE
  rareDeps.catChance = CAT_CHANCE
  vi.useRealTimers()
  vi.unstubAllGlobals()
  tokenStore.set(null)
})

test('rollThenShowsRevelation', async () => {
  fakeClock()
  renderRoute('/')
  // 계시가 뜨기 전에는 결과 묶음이 없다
  expect(screen.queryByRole('group', { name: '계시' })).not.toBeInTheDocument()
  await roll()

  expect(pick).toHaveBeenCalledTimes(1)
  expect(pick).toHaveBeenCalledWith({ lat: 37.5, lng: 127.0, radius: 500, groups: defaultGroups() })
  // 구멍 속 글자(화면 낭독기에서는 숨김)
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
  expect(screen.getByText('9,000원')).toBeInTheDocument()
  expect(screen.getByText('별 국밥')).toBeInTheDocument()
  // 결과 묶음은 가게 이름과 메뉴 가격을 쉼표로 이은 숨긴 글자와 두 링크를 갖는다
  const group = revelation()
  expect(group).toHaveTextContent('별 국밥, 순대국밥 9,000원')
  const store = within(group).getByRole('link', { name: '가게 보기' })
  const kakao = within(group).getByRole('link', { name: '카카오맵' })
  // 가게 화면은 같은 탭에서 앱 안으로 열고 카카오맵만 새 탭
  expect(store).toHaveAttribute('href', '/restaurants/7')
  expect(store).not.toHaveAttribute('target')
  expect(kakao).toHaveAttribute('target', '_blank')
  expect(kakao).toHaveAttribute('href', kakaoMapLink('별 국밥', 37.501, 127.002))
  expect(store).not.toHaveAttribute('inert')
  expect(screen.getByTestId('star-field')).toHaveAttribute('data-bright', 'true')
})

test('slowAnswerShowsWaitingThenAppears', async () => {
  let answer: (value: PickResult) => void = () => {}
  vi.mocked(pick).mockReturnValue(new Promise((resolve) => (answer = resolve)))
  fakeClock()
  renderRoute('/')
  await roll()

  // 문은 열렸지만 아직 답이 없으면 구멍에 기다리는 별빛이 돈다
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
  expect(screen.getByTestId('hole-waiting')).toBeInTheDocument()
  expect(screen.getByTestId('revelation-text')).toHaveTextContent('계시를 받는 중')
  expect(screen.getByTestId('star-field')).toHaveAttribute('data-bright', 'false')

  await act(async () => answer(SOUP))
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
  expect(screen.queryByTestId('hole-waiting')).not.toBeInTheDocument()
  expect(revelation()).toHaveTextContent('별 국밥, 순대국밥 9,000원')
})

test('catSometimesReplacesTheBlackHoleAndHoldsEvenAFastAnswer', async () => {
  rareDeps.catChance = 1
  vi.mocked(pick).mockResolvedValue(SOUP)
  fakeClock()
  renderRoute('/')
  // 굴리기 약 2.25초 + 문 열림 0.8초 뒤. 답은 이미 왔지만 고양이를 보여 준다
  fireEvent.keyDown(screen.getByRole('button', { name: '공 굴리기' }), { key: 'Enter' })
  await wait(3500)
  expect(screen.getByTestId('hole-cat')).toBeInTheDocument()
  expect(screen.queryByTestId('hole-waiting')).not.toBeInTheDocument()
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()

  await wait(2500)
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
  expect(screen.queryByTestId('hole-cat')).not.toBeInTheDocument()
})

test('outsideTapAndEscClose', async () => {
  fakeClock()
  renderRoute('/')
  await roll()

  // 링크와 머리글을 누르면 닫지 않는다
  fireEvent.pointerDown(screen.getByRole('link', { name: '가게 보기' }))
  fireEvent.pointerDown(screen.getByRole('link', { name: '카카오맵' }))
  fireEvent.pointerDown(screen.getByRole('heading', { name: 'Called Shot' }))
  await wait(CLOSE_MS)
  expect(screen.getByText('순대국밥')).toBeInTheDocument()

  // 빈 곳을 누르면 닫힌다
  fireEvent.pointerDown(document.body)
  await wait(CLOSE_MS)
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
  expect(screen.queryByRole('group', { name: '계시' })).not.toBeInTheDocument()
  expect(screen.getByTestId('star-field')).toHaveAttribute('data-bright', 'false')
  expect(screen.getByRole('link', { name: '가게 보기', hidden: true })).toHaveAttribute('inert')

  // 닫힌 뒤 다시 굴릴 수 있고 Esc 로도 닫힌다
  await roll()
  expect(pick).toHaveBeenCalledTimes(2)
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
  fireEvent.keyDown(document.body, { key: 'Escape' })
  await wait(CLOSE_MS)
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
})

test('ballPressWhileOpenClosesOnce', async () => {
  fakeClock()
  renderRoute('/')
  await roll()

  // 열린 공을 누르면 공 자신과 바깥 누르기가 함께 닫기를 부르지만 닫힘은 한 번만 일어난다
  const ball = screen.getByRole('button', { name: '계시 닫기' })
  fireEvent.pointerDown(ball, { pointerId: 1, button: 0, clientX: 100, clientY: 100 })
  await wait(200)
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
  // 닫히는 중에 또 눌러도 다시 닫기를 시작하지 않는다
  fireEvent.pointerDown(ball, { pointerId: 1, button: 0, clientX: 100, clientY: 100 })
  fireEvent.pointerUp(ball, { pointerId: 1, clientX: 100, clientY: 100 })
  // 첫 누르기부터 닫힘 한 번(0.65초)과 쉬는 자세로 돌아가기(0.75초)면 다 닫힌다. 닫기가 다시 시작됐다면 아직 닫히는 중이다.
  await wait(1250)
  expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
  expect(summary()).toBeVisible()

  // 한 번 닫힌 뒤에는 정상으로 다시 굴러 열린다
  await roll()
  expect(pick).toHaveBeenCalledTimes(2)
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
})

test('summaryHidesWhileOpen', async () => {
  fakeClock()
  renderRoute('/')
  const line = summary()
  expect(line).toHaveTextContent('반경 500m 안 · 8개 갈래')
  expect(line).toBeVisible()

  // 굴리기가 끝나 문이 열리기 시작하면 바로 숨는다
  fireEvent.keyDown(screen.getByRole('button', { name: '공 굴리기' }), { key: 'Enter' })
  while (vi.mocked(pick).mock.calls.length === 0) await wait(100)
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
  expect(line).not.toBeVisible()
  await wait(ROLL_MS)
  expect(line).not.toBeVisible()

  // 닫히는 동안에도 숨어 있다가 다 닫히면 돌아온다
  fireEvent.keyDown(document.body, { key: 'Escape' })
  await wait(200)
  expect(line).not.toBeVisible()
  await wait(CLOSE_MS)
  expect(summary()).toBeVisible()
})

test('closeClearsRevelationBeforeBallSettles', async () => {
  fakeClock()
  renderRoute('/')
  const line = summary()
  await roll()
  expect(screen.getByText('순대국밥')).toBeInTheDocument()

  // 닫기를 누르는 순간 구멍 글자·작은곰자리 링크·밝은 별·읽기 글자가 모두 사라진다
  fireEvent.keyDown(document.body, { key: 'Escape' })
  await act(async () => {})
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
  expect(screen.queryByRole('group', { name: '계시' })).not.toBeInTheDocument()
  expect(screen.getByTestId('star-field')).toHaveAttribute('data-bright', 'false')
  expect(screen.getByRole('link', { name: '가게 보기', hidden: true })).toHaveAttribute('inert')
  expect(screen.getByTestId('revelation-text')).toHaveTextContent('')
  expect(line).not.toBeVisible()

  // 문이 다 닫히면(0.65초) 공이 쉬는 자세로 돌아가기(0.75초)를 기다리지 않고 요약 줄이 돌아온다
  await wait(800)
  expect(line).toBeVisible()
  // 쉬는 자세로 돌아가는 동안 공은 아직 굴러가지 않는다
  fireEvent.keyDown(screen.getByRole('button', { name: '공 굴리기' }), { key: 'Enter' })
  await wait(ROLL_MS)
  expect(pick).toHaveBeenCalledTimes(1)
  expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
})

test('reducedMotionFadesRevelationInAndOut', async () => {
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('prefers-reduced-motion'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    fakeClock()
    renderRoute('/')
    const line = summary()
    fireEvent.keyDown(screen.getByRole('button', { name: '공 굴리기' }), { key: 'Enter' })
    while (vi.mocked(pick).mock.calls.length === 0) await wait(100)
    // 문이 흐려지며 열리는 약 0.3초 동안은 답이 와 있어도 구멍 글자가 아직 없다
    await wait(150)
    expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
    await wait(250)
    expect(screen.getByText('순대국밥')).toBeInTheDocument()

    // 닫을 때도 글자는 바로 사라진다. 흐려지며 닫히는 동안 요약 줄은 기다린다
    fireEvent.keyDown(document.body, { key: 'Escape' })
    await act(async () => {})
    expect(screen.queryByText('순대국밥')).not.toBeInTheDocument()
    await wait(200)
    expect(line).not.toBeVisible()
    await wait(200)
    expect(line).toBeVisible()
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
  }
  finally {
    window.matchMedia = original
  }
})

test('noStoresErrorUsesRevelationWord', async () => {
  vi.mocked(pick).mockRejectedValue(apiError(404, 'NO_RESTAURANT_IN_RADIUS', '반경 안에 음식점이 없습니다.'))
  fakeClock()
  renderRoute('/')
  await roll()
  await wait(CLOSE_MS)

  expect(screen.getByRole('alert')).toHaveTextContent(/^이 범위에는 가게가 없어요\. 범위를 넓혀 보세요\.$/)
  // 결과 없이 공이 다시 닫히고 범위 요약 줄은 그대로 눌러 범위를 넓힐 수 있다
  expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
  expect(screen.getByTestId('star-field')).toHaveAttribute('data-bright', 'false')
  expect(summary()).toBeVisible()

  vi.mocked(pick).mockRejectedValue(new Error('Network Error'))
  await roll()
  await wait(CLOSE_MS)
  expect(screen.getByRole('alert')).toHaveTextContent(/^계시가 닿지 않았어요\. 잠시 뒤 다시 굴려 주세요\.$/)
  expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()

  // 다시 굴려 답이 오면 오류는 사라진다
  vi.mocked(pick).mockResolvedValue(SOUP)
  await roll()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
})

test('noStoresWithinWidestRangeAsksForAnotherPlace', async () => {
  localStorage.setItem('called-shot:pick-options', JSON.stringify({ radius: 2000, groups: ['SNACK'] }))
  vi.mocked(pick).mockRejectedValue(apiError(404, 'NO_RESTAURANT_IN_RADIUS', '반경 안에 음식점이 없습니다.'))
  fakeClock()
  renderRoute('/')
  await roll()
  await wait(CLOSE_MS)

  expect(screen.getByRole('alert')).toHaveTextContent('2km 안에 가게가 없어요. 다른 곳을 기준으로 굴려 보세요.')
})

test('priceRulesUnchanged', async () => {
  vi.mocked(pick)
    .mockResolvedValueOnce({
      ...SOUP,
      restaurant: { ...SOUP.restaurant, name: '별빛 편의점', foodGroup: 'CONVENIENCE', category: '소매 › 종합 소매 › 편의점' },
      menu: { id: null, name: '삼각김밥', price: null, isDefault: true },
    })
    .mockResolvedValueOnce({ ...SOUP, menu: null })
    .mockResolvedValueOnce({ ...SOUP, menu: { id: 4, name: '공깃밥', price: null, isDefault: false } })
  fakeClock()
  renderRoute('/')

  await roll()
  expect(screen.getByText('삼각김밥')).toBeInTheDocument()
  expect(screen.getByText('-')).toBeInTheDocument()
  fireEvent.keyDown(document.body, { key: 'Escape' })
  await wait(CLOSE_MS)

  await roll()
  // 메뉴가 없는 가게: 가게 이름을 크게 띄우고 별자리에 품목 제보 단추가 더해진다
  expect(screen.getByText('품목 미등록')).toBeInTheDocument()
  expect(revelation()).toHaveTextContent('별 국밥, 품목 미등록')
  expect(screen.getByRole('link', { name: '품목 제보' })).toHaveAttribute('href', `/restaurants/${SOUP.restaurant.id}/menu-submission`)
  fireEvent.keyDown(document.body, { key: 'Escape' })
  await wait(CLOSE_MS)

  await roll()
  expect(screen.getByText('공깃밥')).toBeInTheDocument()
  expect(screen.getByText('가격 모름')).toBeInTheDocument()
})

test('noLegacyWords', async () => {
  const legacy = /뽑기|\uC18C\uB77C|묻기|주문|전표|보물/
  fakeClock()
  renderRoute('/')
  expect(allWords()).not.toMatch(legacy)

  fireEvent.click(summary())
  expect(screen.getByRole('dialog', { name: '거리·분류' })).toBeInTheDocument()
  expect(allWords()).not.toMatch(legacy)
  fireEvent.click(screen.getByRole('button', { name: '닫기' }))

  await roll()
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
  expect(allWords()).not.toMatch(legacy)
})

test('종류 칩 12개 중 술집·카페·편의점·구내식당만 꺼져 있다', async () => {
  renderRoute('/')
  await userEvent.click(summary())
  const kinds = within(screen.getByRole('group', { name: '분류' })).getAllByRole('button')

  expect(kinds).toHaveLength(12)
  expect(kinds.filter((chip) => chip.getAttribute('aria-pressed') === 'true')).toHaveLength(8)
  expect(screen.getByRole('button', { name: '술집' })).toHaveAttribute('aria-pressed', 'false')
})

test('고른 반경과 종류가 요약 줄과 요청에 실리고 다음에도 기억된다', async () => {
  const { unmount } = renderRoute('/')
  await userEvent.click(summary())
  await userEvent.click(screen.getByRole('button', { name: '1km' }))
  await userEvent.click(screen.getByRole('button', { name: '한식' }))
  await userEvent.click(screen.getByRole('button', { name: '술집' }))
  expect(screen.getByRole('button', { name: '한식' })).toHaveAttribute('aria-pressed', 'false')
  await userEvent.click(screen.getByRole('button', { name: '닫기' }))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(summary()).toHaveTextContent('반경 1km 안 · 8개 갈래')

  fakeClock()
  await roll()
  expect(pick).toHaveBeenCalledWith({
    lat: 37.5, lng: 127.0, radius: 1000, groups: ['CHINESE', 'JAPANESE', 'WESTERN', 'WORLD', 'FAST_FOOD', 'SNACK', 'ETC', 'BAR'],
  })

  unmount()
  vi.useRealTimers()
  renderRoute('/')
  await userEvent.click(summary())
  expect(screen.getByRole('button', { name: '1km' })).toHaveAttribute('aria-pressed', 'true')
  expect(screen.getByRole('button', { name: '한식' })).toHaveAttribute('aria-pressed', 'false')
  expect(screen.getByRole('button', { name: '술집' })).toHaveAttribute('aria-pressed', 'true')
})

test('마지막 남은 종류는 끌 수 없다', async () => {
  localStorage.setItem('called-shot:pick-options', JSON.stringify({ radius: 500, groups: ['SNACK'] }))
  renderRoute('/')
  expect(summary()).toHaveTextContent('반경 500m 안 · 1개 갈래')
  await userEvent.click(summary())

  await userEvent.click(screen.getByRole('button', { name: '분식' }))

  expect(screen.getByRole('button', { name: '분식' })).toHaveAttribute('aria-pressed', 'true')
  expect(screen.getByText('하나는 골라 주세요.')).toBeInTheDocument()
})

test('저장된 설정이 잘못됐으면 기본값을 쓴다', async () => {
  localStorage.setItem('called-shot:pick-options', JSON.stringify({ radius: 750, groups: ['PIZZA'] }))
  renderRoute('/')
  await userEvent.click(summary())

  expect(screen.getByRole('button', { name: '500m' })).toHaveAttribute('aria-pressed', 'true')
  expect(screen.getByRole('button', { name: '한식' })).toHaveAttribute('aria-pressed', 'true')
  expect(screen.getByRole('button', { name: '술집' })).toHaveAttribute('aria-pressed', 'false')
})

test('위치를 받을 수 없으면 주소로 찾은 곳을 기준으로 굴린다', async () => {
  denyLocation()
  vi.mocked(geocode).mockResolvedValue({ lat: 37.55, lng: 126.97, label: '통일로 1' })
  fakePostcode({ roadAddress: '통일로 1', buildingName: '서울역' })
  fakeClock()
  renderRoute('/')
  await wait(100)
  // 위치를 받지 못해도 범위 창이 저절로 뜨지 않는다. 굴리면 빈 구멍 뒤에 주소 찾기가 열린다.
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(summary()).toHaveTextContent(/^반경 500m 안 · 8개 갈래 ▾$/)
  startRolling()
  await wait(SHEET_SHOWN_MS)

  expect(geocode).toHaveBeenCalledWith('통일로 1')
  expect(within(rangeSheet()).getByTestId('place-row')).toHaveTextContent('서울역')
  fireEvent.click(screenCloseButton())
  await wait(CLOSE_MS)
  expect(summary()).toHaveTextContent(/^반경 500m 안 · 8개 갈래 ▾$/)

  await roll()
  expect(pick).toHaveBeenCalledWith({ lat: 37.55, lng: 126.97, radius: 500, groups: defaultGroups() })
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
})

/** 구멍 속 해독 실패 세 줄 */
function scrambleLines() {
  return Array.from(document.querySelectorAll('[data-scramble]')).map((el) => el.textContent ?? '')
}

test('rareShowsScrambleWithoutServer', async () => {
  rareDeps.chance = 1
  fakeClock()
  renderRoute('/')
  await roll()

  expect(pick).not.toHaveBeenCalled()
  expect(scrambleLines().map((line) => [...line].length)).toEqual([4, 4, 5])
  expect(scrambleLines().join('')).not.toMatch(/[가-힣]/)
  const group = revelation()
  expect(group).toHaveTextContent('알 수 없는 계시')
  expect(within(group).queryByRole('link', { hidden: true, name: '가게 보기' })).toHaveAttribute('inert')
  expect(screen.getByTestId('star-field')).toHaveAttribute('data-bright', 'false')

  // 글자는 계속 바뀐다
  const before = scrambleLines().join('|')
  await wait(500)
  expect(scrambleLines().join('|')).not.toBe(before)

  // 닫기는 같다
  fireEvent.pointerDown(document.body)
  await wait(CLOSE_MS)
  expect(scrambleLines()).toHaveLength(0)
  expect(screen.queryByRole('group', { name: '계시' })).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
  expect(summary()).toBeVisible()
})

test('rareOracleSkipsServerEvenWithoutStores', async () => {
  vi.mocked(pick).mockRejectedValue(apiError(404, 'NO_RESTAURANT_IN_RADIUS', '반경 안에 음식점이 없습니다.'))
  rareDeps.chance = 1
  fakeClock()
  renderRoute('/')
  await roll()

  expect(pick).not.toHaveBeenCalled()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(scrambleLines()).toHaveLength(3)
  expect(revelation()).toHaveTextContent('알 수 없는 계시')
})

test('rareFrozenWithReducedMotion', async () => {
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('prefers-reduced-motion'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    rareDeps.chance = 1
    fakeClock()
    renderRoute('/')
    await roll()
    const before = scrambleLines().join('|')
    expect(scrambleLines()).toHaveLength(3)
    await wait(1000)
    expect(scrambleLines().join('|')).toBe(before)
  }
  finally {
    window.matchMedia = original
  }
})

/** 드문 계시에서 꺼지는 것들: 머리글·아래 탭(넓은 화면은 위쪽 줄)·배경 별·성운·작은곰자리 */
function blackoutParts() {
  return {
    header: screen.getByRole('heading', { name: 'Called Shot', hidden: true }).closest('header') as HTMLElement,
    nav: screen.getByRole('navigation', { name: '주요 메뉴', hidden: true }),
    sky: screen.getByTestId('night-sky'),
    dipper: screen.getByTestId('result-constellation').parentElement as HTMLElement,
  }
}

test('rareBlacksOutEverythingButTheBall', async () => {
  rareDeps.chance = 1
  fakeClock()
  renderRoute('/')
  const parts = blackoutParts()
  Object.values(parts).forEach((el) => expect(el).toHaveAttribute('data-signal', 'off'))
  expect(screen.getByTestId('star-field').parentElement).toBe(parts.sky)
  expect(screen.queryByTestId('signal-loss')).not.toBeInTheDocument()

  await roll()
  Object.values(parts).forEach((el) => expect(el).toHaveAttribute('data-signal', 'out'))
  // 꺼진 머리글·메뉴는 초점이 가지 않는다
  expect(parts.header).toHaveAttribute('inert')
  expect(parts.nav).toHaveAttribute('inert')
  const overlay = screen.getByTestId('signal-loss')
  expect(overlay).toHaveAttribute('aria-hidden', 'true')
  expect(overlay.textContent).toBe('')
  // 공·구멍 속 글자·화면 낭독기 글자는 남는다
  expect(screen.getByRole('button', { name: '계시 닫기' }).closest('[inert]')).toBeNull()
  expect(scrambleLines()).toHaveLength(3)
  expect(revelation()).toHaveTextContent('알 수 없는 계시')

  // 꺼진 머리글 자리를 눌러도 닫힌다
  fireEvent.pointerDown(screen.getByRole('heading', { name: 'Called Shot', hidden: true }))
  await wait(CLOSE_MS)
  expect(screen.queryByTestId('signal-loss')).not.toBeInTheDocument()
  Object.values(parts).forEach((el) => expect(el).toHaveAttribute('data-signal', 'back'))
  expect(parts.header).not.toHaveAttribute('inert')
  expect(parts.nav).not.toHaveAttribute('inert')
  expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
})

test('ordinaryRevelationKeepsTheScreenOn', async () => {
  fakeClock()
  renderRoute('/')
  await roll()
  expect(screen.getByText('순대국밥')).toBeInTheDocument()
  expect(screen.queryByTestId('signal-loss')).not.toBeInTheDocument()
  Object.values(blackoutParts()).forEach((el) => {
    expect(el).toHaveAttribute('data-signal', 'off')
    expect(el).not.toHaveAttribute('inert')
  })
})

test('rareMovesFocusFromDarkMenuToBall', async () => {
  rareDeps.chance = 1
  fakeClock()
  renderRoute('/')
  const tab = within(screen.getByRole('navigation', { name: '주요 메뉴' })).getByRole('link', { name: /교신/ })
  tab.focus()
  expect(tab).toHaveFocus()
  await roll()
  expect(screen.getByRole('button', { name: '계시 닫기' })).toHaveFocus()
  fireEvent.keyDown(document.body, { key: 'Escape' })
  await wait(CLOSE_MS)
  expect(screen.getByRole('button', { name: '공 굴리기' })).toHaveFocus()
})

test('rareWithReducedMotionOnlyDims', async () => {
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('prefers-reduced-motion'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    rareDeps.chance = 1
    fakeClock()
    renderRoute('/')
    await roll()
    expect(screen.queryByTestId('signal-loss')).not.toBeInTheDocument()
    Object.values(blackoutParts()).forEach((el) => expect(el).toHaveAttribute('data-signal', 'out'))
    fireEvent.pointerDown(document.body)
    await wait(CLOSE_MS)
    Object.values(blackoutParts()).forEach((el) => expect(el).toHaveAttribute('data-signal', 'back'))
  }
  finally {
    window.matchMedia = original
  }
})

test('wideRareDarkensTopBarAndBellPressCloses', async () => {
  logIn()
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('min-width'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    rareDeps.chance = 1
    fakeClock()
    renderRoute('/')
    await roll()
    const nav = screen.getByRole('navigation', { name: '주요 메뉴', hidden: true })
    expect(nav).toHaveAttribute('data-signal', 'out')
    expect(nav).toHaveAttribute('inert')
    // 꺼진 종 자리는 계시를 붙잡지 않는다
    fireEvent.pointerDown(within(nav).getByRole('link', { name: /알림/, hidden: true }))
    await wait(CLOSE_MS)
    expect(screen.queryByTestId('signal-loss')).not.toBeInTheDocument()
    expect(nav).not.toHaveAttribute('inert')
  }
  finally {
    window.matchMedia = original
  }
})

test('leavingPageWhileRareBringsMenuBack', async () => {
  rareDeps.chance = 1
  fakeClock()
  const view = renderRoute('/')
  await roll()
  expect(screen.getByRole('navigation', { name: '주요 메뉴', hidden: true })).toHaveAttribute('inert')
  view.unmount()
  // 다른 화면에서 탭 막대가 꺼진 채로 남지 않는다
  vi.useRealTimers()
  renderRoute('/board')
  const nav = screen.getByRole('navigation', { name: '주요 메뉴' })
  expect(nav).toHaveAttribute('data-signal', 'off')
  expect(nav).not.toHaveAttribute('inert')
})

test('wideBallIs340', () => {
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('min-width'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    renderRoute('/')
    const box = screen.getByRole('button', { name: '공 굴리기' }).parentElement as HTMLElement
    expect(box.style.width).toBe('340px')
    expect(box.style.height).toBe('340px')
    // 배경 별도 커진 공 둘레로 옮겨 간다(첫 별의 별 좌표는 x 14·y 94). 공 중심은 위쪽 메뉴 줄 60 + 머리글 위 여백 16 + 공 자리 490 의 절반.
    const star = screen.getByTestId('star-field').querySelector<HTMLElement>('[data-star]')!
    expect(parseFloat(star.style.left)).toBeLessThan(14)
    expect(parseFloat(star.style.top)).toBeCloseTo(321 + (94 - BACKGROUND_BALL_Y) * (340 / 238), 3)
  }
  finally {
    window.matchMedia = original
  }
})

test('phoneBallIs238', () => {
  renderRoute('/')
  expect(screen.getByRole('button', { name: '공 굴리기' }).parentElement?.style.width).toBe('238px')
  // 배경 별은 공 중심(머리글 49 + 공 자리 340 의 절반)을 기준으로 놓인다
  const star = screen.getByTestId('star-field').querySelector<HTMLElement>('[data-star]')!
  expect(star.style.left).toBe('14px')
  expect(parseFloat(star.style.top)).toBeCloseTo(219 + (94 - BACKGROUND_BALL_Y), 3)
})

test('wideBellLivesInTopBar', () => {
  logIn()
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('min-width'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    renderRoute('/')
    const nav = screen.getByRole('navigation', { name: '주요 메뉴' })
    expect(within(nav).getByRole('link', { name: /알림/ })).toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: /알림/ })).toHaveLength(1)
    expect(screen.queryByRole('button', { name: /소리/ })).not.toBeInTheDocument()
  }
  finally {
    window.matchMedia = original
  }
})

test('phoneHeaderHasBellButNoSoundButton', () => {
  logIn()
  renderRoute('/')
  expect(screen.getAllByRole('link', { name: /알림/ })).toHaveLength(1)
  expect(screen.queryByRole('button', { name: /소리/ })).not.toBeInTheDocument()
})

test('escOnDipperLinkMovesFocusToBall', async () => {
  fakeClock()
  renderRoute('/')
  await roll()
  const store = screen.getByRole('link', { name: '가게 보기' })
  store.focus()
  expect(store).toHaveFocus()

  fireEvent.keyDown(store, { key: 'Escape' })
  // 링크가 막히기 전에 초점이 공으로 옮겨 간다
  expect(document.activeElement).toHaveClass('oracle-ball')
  await wait(CLOSE_MS)
  expect(screen.getByRole('button', { name: '공 굴리기' })).toHaveFocus()
  expect(screen.getByRole('link', { name: '가게 보기', hidden: true })).toHaveAttribute('inert')
})

test('revelationTextIsPoliteLiveRegion', async () => {
  fakeClock()
  renderRoute('/')
  // 굴리기 전부터 비어 있는 알림 자리가 있어야 화면 낭독기가 바뀐 글자를 읽는다
  const live = screen.getByTestId('revelation-text')
  expect(live).toHaveAttribute('aria-live', 'polite')
  expect(live).toHaveTextContent(/^$/)

  await roll()
  expect(screen.getByTestId('revelation-text')).toBe(live)
  expect(live).toHaveTextContent('별 국밥, 순대국밥 9,000원')
  fireEvent.keyDown(document.body, { key: 'Escape' })
  await wait(CLOSE_MS)
  expect(live).toHaveTextContent(/^$/)

  rareDeps.chance = 1
  await roll()
  expect(live).toHaveTextContent('알 수 없는 계시')
})

/** 넓은 화면(min-width 질의가 맞는 화면)에서 fn 을 돌린다. */
async function asWide(fn: () => Promise<void>) {
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('min-width'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    await fn()
  }
  finally {
    window.matchMedia = original
  }
}

const SCREENS = [['phone', (fn: () => Promise<void>) => fn()], ['wide', asWide]] as const

function savePlace(label = '세종시청') {
  localStorage.setItem('called-shot:place', JSON.stringify({ lat: 36.48, lng: 127.29, label }))
}

/** 위치를 물어도 답이 오지 않는 브라우저 */
function locateForever() {
  Object.defineProperty(navigator, 'geolocation', { configurable: true, value: { getCurrentPosition() {} } })
}

function rangeSheet() {
  return screen.getByRole('dialog', { name: '거리·분류' })
}

function picker() {
  return within(rangeSheet()).queryByRole('group', { name: '주소 찾기' })
}

/** 범위 창 아래쪽의 창 닫기 단추(주소 찾기의 닫기와 다르다) */
function screenCloseButton() {
  return within(rangeSheet()).getByRole('button', { name: '닫기' })
}

/** 끼워 넣으면 iframe 하나만 두고 아무것도 고르지 않는 주소 찾기 창 */
function framePostcode() {
  const Fake = function () {
    return { embed: (box: HTMLElement) => box.append(document.createElement('iframe')) }
  }
  vi.mocked(loadPostcode).mockResolvedValue(Fake as unknown as PostcodeApi)
}

describe.each(SCREENS)('place inside the range sheet (%s)', (_, onScreen) => {
  test('noPlaceLineAndPillShowsOnlyRange', () => onScreen(async () => {
    savePlace()
    renderRoute('/')
    expect(screen.queryByTestId('place-line')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: '위치 변경' })).not.toBeInTheDocument()
    expect(screen.queryByText(/기준$/)).not.toBeInTheDocument()
    // 범위 창을 닫아 둔 동안에는 위치를 보이지 않는다
    expect(summary()).toHaveTextContent(/^반경 500m 안 · 8개 갈래 ▾$/)
    expect(summary()).toHaveAccessibleName('반경 500m 안 · 8개 갈래')
    expect(screen.queryByText(/세종시청/)).not.toBeInTheDocument()
  }))

  test('locatingShowsOnlyInSheetRow', () => onScreen(async () => {
    locateForever()
    renderRoute('/')
    expect(summary()).toHaveTextContent(/^반경 500m 안 · 8개 갈래 ▾$/)
    await userEvent.click(summary())
    expect(within(rangeSheet()).getByTestId('place-row')).toHaveTextContent('위치 확인 중…')
  }))

  test('sheetShowsPlaceRow', () => onScreen(async () => {
    savePlace()
    renderRoute('/')
    await userEvent.click(summary())
    // 기준 위치도 거리·분류와 같은 모양의 칸: 같은 제목 옆에 위치 이름이 있고 그 아래 칩 모양 단추 둘
    const sheet = rangeSheet()
    const headings = within(sheet).getAllByRole('heading', { level: 2 })
    expect(headings.map((h) => h.textContent)).toEqual(['기준 위치', '거리', '분류'])
    headings.forEach((h) => expect(h).toHaveClass('text-sm', 'font-bold', 'text-muted'))
    const label = within(sheet).getByTestId('place-row')
    expect(label).toHaveTextContent(/^세종시청$/)
    expect(label.tagName).not.toBe('BUTTON')
    expect(headings[0].parentElement).toContainElement(label)
    expect(sheet).not.toHaveTextContent('📍')
    const here = within(sheet).getByRole('button', { name: '현재 위치' })
    const change = within(sheet).getByRole('button', { name: '위치 변경' })
    expect(change).toHaveAttribute('aria-expanded', 'false')
    expect(here.className).toBe(within(sheet).getByRole('button', { name: '1km' }).className)
    expect(picker()).not.toBeInTheDocument()
  }))

  test('changePlaceExpandsPickerInsideSheet', () => onScreen(async () => {
    savePlace()
    renderRoute('/')
    await userEvent.click(summary())
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))

    const box = picker()!
    expect(rangeSheet()).toContainElement(box)
    expect(screen.getByRole('button', { name: '위치 변경' })).toHaveAttribute('aria-expanded', 'true')
    // 현재 위치는 위쪽 칩으로만 쓴다
    expect(within(box).queryByRole('button', { name: /현재 위치/ })).not.toBeInTheDocument()
    // 초점이 펼친 주소 찾기 안으로 옮겨 간다
    expect(box.contains(document.activeElement)).toBe(true)
  }))

  test('pickingAddressUpdatesPlaceAndKeepsSheetOpen', () => onScreen(async () => {
    savePlace()
    vi.mocked(geocode).mockReset()
    vi.mocked(geocode).mockResolvedValue({ lat: 37.5663, lng: 126.9779, label: '세종대로 110' })
    renderRoute('/')
    await userEvent.click(summary())
    fakePostcode({ roadAddress: '세종대로 110', buildingName: '서울특별시청' })
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))

    await waitFor(() => expect(picker()).not.toBeInTheDocument())
    expect(geocode).toHaveBeenCalledWith('세종대로 110')
    expect(rangeSheet()).toBeInTheDocument()
    expect(within(rangeSheet()).getByTestId('place-row')).toHaveTextContent('서울특별시청')
    expect(JSON.parse(localStorage.getItem('called-shot:place')!)).toEqual({ lat: 37.5663, lng: 126.9779, label: '서울특별시청' })
    // 접히면 초점은 위치 변경으로 돌아온다
    expect(screen.getByRole('button', { name: '위치 변경' })).toHaveFocus()

    // 범위 창은 자기 닫기로만 닫힌다
    await userEvent.click(screenCloseButton())
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  }))

  test('geocodeFailureKeepsPickerOpenWithError', () => onScreen(async () => {
    savePlace()
    vi.mocked(geocode).mockReset()
    vi.mocked(geocode).mockRejectedValue(new Error('x'))
    renderRoute('/')
    await userEvent.click(summary())
    fakePostcode({ roadAddress: '없는길 1', buildingName: '' })
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))

    expect(await within(picker()!).findByText('그곳을 찾지 못했어요.')).toBeInTheDocument()
    expect(within(rangeSheet()).getByTestId('place-row')).toHaveTextContent('세종시청')
  }))

  test('postcodeScriptFailureShowsErrorInSheet', () => onScreen(async () => {
    savePlace()
    vi.mocked(loadPostcode).mockRejectedValue(new Error('blocked'))
    renderRoute('/')
    await userEvent.click(summary())
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))

    expect(await within(picker()!).findByText('주소 찾기 창을 열지 못했어요. 잠시 뒤 다시 해 주세요.')).toBeInTheDocument()
    expect(rangeSheet()).toBeInTheDocument()
  }))

  test('pickerCloseKeepsSheetOpen', () => onScreen(async () => {
    savePlace()
    renderRoute('/')
    await userEvent.click(summary())
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))
    await userEvent.click(within(picker()!).getByRole('button', { name: /닫기/ }))

    expect(picker()).not.toBeInTheDocument()
    expect(rangeSheet()).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '위치 변경' })).toHaveFocus()
  }))

  test('hereKeepsSheetOpen', () => onScreen(async () => {
    savePlace()
    renderRoute('/')
    await userEvent.click(summary())
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))
    await userEvent.click(within(rangeSheet()).getByRole('button', { name: '현재 위치' }))

    expect(picker()).not.toBeInTheDocument()
    expect(rangeSheet()).toBeInTheDocument()
    expect(within(rangeSheet()).getByTestId('place-row')).toHaveTextContent('현재 위치')
    expect(localStorage.getItem('called-shot:place')).toBeNull()
  }))

  test('escFoldsPickerBeforeClosingSheet', () => onScreen(async () => {
    savePlace()
    renderRoute('/')
    await userEvent.click(summary())
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))

    await userEvent.keyboard('{Escape}')
    expect(picker()).not.toBeInTheDocument()
    expect(rangeSheet()).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '위치 변경' })).toHaveFocus()

    await userEvent.keyboard('{Escape}')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  }))

  test('pressInsidePickerIsNotOutside', () => onScreen(async () => {
    savePlace()
    framePostcode()
    renderRoute('/')
    await userEvent.click(summary())
    await userEvent.click(screen.getByRole('button', { name: '위치 변경' }))
    const frame = await waitFor(() => {
      const found = picker()!.querySelector('iframe')
      expect(found).not.toBeNull()
      return found!
    })

    await userEvent.click(frame)
    await userEvent.click(frame.parentElement!)
    expect(picker()).toBeInTheDocument()
    expect(rangeSheet()).toBeInTheDocument()

    // 창 안에서 누르기 시작해 바깥에서 뗀 것도 바깥 누르기가 아니다
    const backdrop = rangeSheet().parentElement!
    fireEvent.pointerDown(frame.parentElement!)
    fireEvent.click(backdrop)
    expect(rangeSheet()).toBeInTheDocument()

    // 창 바깥을 누르면 닫힌다
    await userEvent.click(backdrop)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  }))
})

/** 줄인 움직임 설정에서 fn 을 돌린다. */
async function withReducedMotion(fn: () => Promise<void>) {
  const original = window.matchMedia
  window.matchMedia = vi.fn((query: string) => ({
    matches: query.includes('prefers-reduced-motion'), addEventListener() {}, removeEventListener() {},
  })) as unknown as typeof window.matchMedia
  try {
    await fn()
  }
  finally {
    window.matchMedia = original
  }
}

function glitch() {
  return screen.queryByTestId('hole-glitch')
}

function progressRing() {
  return document.querySelector<SVGSVGElement>('svg[viewBox="0 0 300 300"]')!
}

describe.each(SCREENS)('rolling without a place (%s)', (_, onScreen) => {
  test('firstTurnOpensEmptyHoleWithoutServer', () => onScreen(async () => {
    locateForever()
    rareDeps.chance = 1
    const rareRandom = vi.spyOn(rareDeps, 'random')
    try {
      fakeClock()
      renderRoute('/')
      startRolling()
      await wait(100)
      // 두 바퀴를 기다리지 않고 바로 멈춘다. 진행 고리는 보이지 않는다.
      expect(progressRing().style.opacity).toBe('0')
      await wait(QUICK_OPEN_MS)

      expect(screen.getByRole('button', { name: '계시 닫기' })).toBeInTheDocument()
      expect(pick).not.toHaveBeenCalled()
      expect(rareRandom).not.toHaveBeenCalled()
      expect(document.querySelector('[data-scramble]')).toBeNull()
      // 구멍은 글자 없이 오류 효과만
      expect(glitch()).toBeInTheDocument()
      expect(glitch()!.closest('button')!.textContent).toBe('')
      expect(revelation()).toHaveTextContent('위치를 정하면 계시가 보여요')
      expect(screen.getByTestId('revelation-text')).toHaveTextContent('위치를 정하면 계시가 보여요')
      // 작은곰자리 단추는 나오지 않고 별도 밝아지지 않는다
      expect(screen.getByRole('link', { name: '가게 보기', hidden: true })).toHaveAttribute('inert')
      expect(screen.getByRole('link', { name: '카카오맵', hidden: true })).toHaveAttribute('inert')
      expect(screen.getByTestId('star-field')).toHaveAttribute('data-bright', 'false')
    }
    finally {
      rareRandom.mockRestore()
    }
  }))

  test('tapOfEightPxOnlyNudges', () => onScreen(async () => {
    locateForever()
    fakeClock()
    renderRoute('/')
    startRolling(8)
    expect(screen.getByRole('button', { name: '공 굴리기' })).toHaveClass('nudge')
    await wait(QUICK_OPEN_MS + 2000)
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
    expect(glitch()).not.toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    startRolling(9)
    await wait(QUICK_OPEN_MS)
    expect(screen.getByRole('button', { name: '계시 닫기' })).toBeInTheDocument()
  }))

  test('placeArrivingWhileHoleIsOpenClosesItInsteadOfAsking', () => onScreen(async () => {
    let located: PositionCallback = () => {}
    Object.defineProperty(navigator, 'geolocation', { configurable: true, value: { getCurrentPosition(ok: PositionCallback) { located = ok } } })
    fakeClock()
    renderRoute('/')
    startRolling()
    await wait(QUICK_OPEN_MS)
    expect(glitch()).toBeInTheDocument()

    // 빈 구멍이 열린 뒤 늦게 위치를 받으면 주소를 묻지 않고 공을 닫는다
    await act(async () => located({ coords: { latitude: 37.4, longitude: 127.1 } } as GeolocationPosition))
    await wait(1600)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    await wait(CLOSE_MS)
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    // 다음 굴리기는 평소 계시
    await roll()
    expect(pick).toHaveBeenCalledWith({ lat: 37.4, lng: 127.1, radius: 500, groups: defaultGroups() })
    expect(screen.getByText('순대국밥')).toBeInTheDocument()
  }))

  test('keyboardRollAlsoOpensAtOnce', () => onScreen(async () => {
    locateForever()
    fakeClock()
    renderRoute('/')
    fireEvent.keyDown(screen.getByRole('button', { name: '공 굴리기' }), { key: 'Enter' })
    await wait(QUICK_OPEN_MS)
    expect(screen.getByRole('button', { name: '계시 닫기' })).toBeInTheDocument()
    expect(progressRing().style.opacity).toBe('0')
    expect(pick).not.toHaveBeenCalled()
  }))

  test('sheetOpensAfterDelayWithPickerFocused', () => onScreen(async () => {
    locateForever()
    fakeClock()
    renderRoute('/')
    startRolling()
    await wait(QUICK_OPEN_MS)
    await wait(1200)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    await wait(400)

    const box = picker()!
    expect(rangeSheet()).toContainElement(box)
    expect(screen.getByRole('button', { name: '위치 변경' })).toHaveAttribute('aria-expanded', 'true')
    expect(box.contains(document.activeElement)).toBe(true)
    // 범위 창이 떠 있는 동안 공은 열린 채로 오류 효과를 보인다
    expect(screen.getByRole('button', { name: '계시 닫기', hidden: true })).toBeInTheDocument()
    expect(glitch()).toBeInTheDocument()
  }))

  test('choosingAddressFoldsPickerAndKeepsSheetOpen', () => onScreen(async () => {
    locateForever()
    vi.mocked(geocode).mockReset()
    vi.mocked(geocode).mockResolvedValue({ lat: 37.5663, lng: 126.9779, label: '세종대로 110' })
    fakePostcode({ roadAddress: '세종대로 110', buildingName: '서울특별시청' })
    fakeClock()
    renderRoute('/')
    startRolling()
    await wait(SHEET_SHOWN_MS)

    expect(picker()).not.toBeInTheDocument()
    expect(rangeSheet()).toBeInTheDocument()
    expect(within(rangeSheet()).getByTestId('place-row')).toHaveTextContent('서울특별시청')
    expect(screen.getByRole('button', { name: '계시 닫기', hidden: true })).toBeInTheDocument()
    // 범위 창 안을 눌러도 공은 닫히지 않는다
    fireEvent.pointerDown(within(rangeSheet()).getByRole('button', { name: '1km' }))
    await wait(CLOSE_MS)
    expect(rangeSheet()).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '계시 닫기', hidden: true })).toBeInTheDocument()
  }))

  test('closingSheetClosesBallAndSheetStaysClosed', () => onScreen(async () => {
    locateForever()
    fakeClock()
    renderRoute('/')
    startRolling()
    await wait(SHEET_SHOWN_MS)
    fireEvent.click(screenCloseButton())
    await act(async () => {})

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(glitch()).not.toBeInTheDocument()
    expect(screen.getByTestId('revelation-text')).toHaveTextContent(/^$/)
    await wait(CLOSE_MS)
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
    // 위치가 아직 없어도 범위 창은 저절로 다시 뜨지 않는다
    await wait(4000)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  }))

  test('escFoldsPickerThenClosesSheetAndBall', () => onScreen(async () => {
    locateForever()
    fakeClock()
    renderRoute('/')
    startRolling()
    await wait(SHEET_SHOWN_MS)

    fireEvent.keyDown(document.activeElement ?? document.body, { key: 'Escape' })
    await act(async () => {})
    expect(picker()).not.toBeInTheDocument()
    expect(rangeSheet()).toBeInTheDocument()
    expect(glitch()).toBeInTheDocument()

    fireEvent.keyDown(document.activeElement ?? document.body, { key: 'Escape' })
    await wait(CLOSE_MS)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
  }))

  test('closingBeforeSheetCancelsIt', () => onScreen(async () => {
    locateForever()
    fakeClock()
    renderRoute('/')
    startRolling()
    await wait(QUICK_OPEN_MS)
    fireEvent.keyDown(document.body, { key: 'Escape' })
    await act(async () => {})
    expect(glitch()).not.toBeInTheDocument()
    await wait(4000)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()

    // 공 밖을 눌러 닫아도 같다
    startRolling()
    await wait(QUICK_OPEN_MS)
    expect(glitch()).toBeInTheDocument()
    fireEvent.pointerDown(document.body)
    await wait(4000)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
  }))

  test('rollsNormallyOncePlaceIsSet', () => onScreen(async () => {
    locateForever()
    vi.mocked(geocode).mockReset()
    vi.mocked(geocode).mockResolvedValue({ lat: 37.5663, lng: 126.9779, label: '세종대로 110' })
    fakePostcode({ roadAddress: '세종대로 110', buildingName: '서울특별시청' })
    fakeClock()
    renderRoute('/')
    startRolling()
    await wait(SHEET_SHOWN_MS)
    fireEvent.click(screenCloseButton())
    await wait(CLOSE_MS)

    // 위치가 생기면 조금 굴려서는 열리지 않고 두 바퀴를 채워야 한다
    startRolling()
    await wait(QUICK_OPEN_MS + 1000)
    expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
    await roll()
    expect(pick).toHaveBeenCalledWith({ lat: 37.5663, lng: 126.9779, radius: 500, groups: defaultGroups() })
    expect(screen.getByText('순대국밥')).toBeInTheDocument()
    expect(glitch()).not.toBeInTheDocument()
  }))

  test('pillOpensPickerAndSheetNeverOpensByItself', () => onScreen(async () => {
    denyLocation()
    renderRoute('/')
    expect(summary()).toHaveTextContent(/^반경 500m 안 · 8개 갈래 ▾$/)
    await act(async () => {})
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    await userEvent.click(summary())
    expect(within(rangeSheet()).getByTestId('place-row')).toHaveTextContent('아직 정하지 않았어요')
    expect(picker()).toBeInTheDocument()
    await userEvent.click(screenCloseButton())
    await act(async () => {})
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  }))
})

test('noPlaceWithReducedMotionShowsPlainDarkHole', () => withReducedMotion(async () => {
  locateForever()
  fakeClock()
  renderRoute('/')
  startRolling()
  // 정면 복귀 없이 약 0.3초 동안 흐려지며 열린다
  await wait(500)
  expect(screen.getByRole('button', { name: '계시 닫기' })).toBeInTheDocument()
  expect(glitch()).not.toBeInTheDocument()
  expect(revelation()).toHaveTextContent('위치를 정하면 계시가 보여요')
  await wait(1200)
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  await wait(400)
  expect(picker()).toBeInTheDocument()

  fireEvent.click(screenCloseButton())
  await wait(500)
  expect(screen.getByRole('button', { name: '공 굴리기' })).toBeInTheDocument()
}))

describe('위치 이용 동의', () => {
  let asked: number
  beforeEach(() => {
    localStorage.clear()
    asked = 0
    Object.defineProperty(navigator, 'geolocation', {
      configurable: true,
      value: { getCurrentPosition: (ok: PositionCallback) => { asked++; ok({ coords: { latitude: 37.5, longitude: 127 } } as GeolocationPosition) } },
    })
  })

  test('동의하지 않은 비회원에게는 브라우저 위치를 묻기 전에 동의 창부터 보여 준다', async () => {
    renderRoute('/')

    expect(await screen.findByRole('dialog', { name: '현재 위치 쓰기' })).toBeInTheDocument()
    expect(asked).toBe(0)
  })

  test('동의하면 기억하고 현재 위치를 묻는다', async () => {
    renderRoute('/')

    expect(await screen.findByRole('region', { name: '위치기반서비스 이용약관 본문' })).toBeInTheDocument()
    expect(screen.queryByRole('checkbox', { name: /14세/ })).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('checkbox', { name: '위치기반서비스 이용약관에 동의합니다' }))
    await userEvent.click(screen.getByRole('button', { name: '동의하고 현재 위치 쓰기' }))

    expect(asked).toBe(1)
    expect(localStorage.getItem('called-shot:location-consent')).toBe('true')
    expect(screen.queryByRole('dialog', { name: '현재 위치 쓰기' })).not.toBeInTheDocument()
  })

  test('주소로 찾기를 고르면 위치를 묻지 않는다', async () => {
    renderRoute('/')

    await userEvent.click(await screen.findByRole('button', { name: '주소로 찾기' }))

    expect(screen.queryByRole('dialog', { name: '현재 위치 쓰기' })).not.toBeInTheDocument()
    expect(asked).toBe(0)
  })

  test('한 번 동의한 기기는 묻지 않고 바로 위치를 쓴다', async () => {
    localStorage.setItem('called-shot:location-consent', 'true')
    renderRoute('/')

    await waitFor(() => expect(asked).toBe(1))
    expect(screen.queryByRole('dialog', { name: '현재 위치 쓰기' })).not.toBeInTheDocument()
  })
})

test('약관에 동의한 회원에게는 위치 동의 창이 잠깐도 뜨지 않는다', async () => {
  localStorage.clear()
  let asked = 0
  Object.defineProperty(navigator, 'geolocation', {
    configurable: true,
    value: { getCurrentPosition: (ok: PositionCallback) => { asked++; ok({ coords: { latitude: 37.5, longitude: 127 } } as GeolocationPosition) } },
  })
  let resolveMe: (me: typeof ME) => void = () => {}
  tokenStore.set('token')
  vi.mocked(fetchMe).mockReturnValue(new Promise((resolve) => { resolveMe = resolve }))
  renderRoute('/')

  await act(async () => { await new Promise((r) => setTimeout(r, 50)) })
  expect(screen.queryByRole('dialog', { name: '현재 위치 쓰기' })).not.toBeInTheDocument()
  await act(async () => resolveMe({ ...ME, termsAgreed: true }))

  await waitFor(() => expect(asked).toBe(1))
  expect(screen.queryByRole('dialog', { name: '현재 위치 쓰기' })).not.toBeInTheDocument()
  tokenStore.set(null)
})

test('계시 화면은 바닥글을 화면 안에 하나만 둔다', async () => {
  renderRoute('/')

  expect(await screen.findAllByRole('navigation', { name: '약관과 방침' })).toHaveLength(1)
})
