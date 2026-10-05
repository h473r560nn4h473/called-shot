import { useEffect, useRef, type ReactNode } from 'react'
import { Button, Chip } from '@/components/ui'
import { chipClass } from '@/lib/chip'
import { FOOD_GROUPS } from '@/lib/foodGroups'
import { RADII } from '@/pages/pick/pickOptions'
import type { FoodGroup, PickRadius } from '@/types/pick'

type Props = {
  placeLabel: string
  /** 주소 찾기가 펼쳐져 있는지 */
  picking: boolean
  onPicking: (open: boolean) => void
  /** 펼쳤을 때 보일 주소 찾기 */
  picker: ReactNode
  /** 브라우저 위치를 기준 위치로 쓴다 */
  onHere: () => void
  radius: PickRadius
  groups: FoodGroup[]
  needOneGroup: boolean
  onRadius: (radius: PickRadius) => void
  onToggleGroup: (group: FoodGroup) => void
  onClose: () => void
}

/**
 * 범위 요약 줄을 누르면 아래에서 올라오는 기준 위치·거리·분류 선택 창.
 * 위치 변경을 누르면 창 안에 주소 찾기가 펼쳐진다. 위치를 고르거나 현재 위치를 쓰거나 접어도 창은 열려 있다.
 * 바깥을 누르거나 Esc 로 닫는다. 주소 찾기가 펼쳐져 있으면 Esc 는 먼저 그것만 접는다.
 */
export default function RangeSheet({ placeLabel, picking, onPicking, picker, onHere, radius, groups, needOneGroup, onRadius, onToggleGroup, onClose }: Props) {
  const box = useRef<HTMLDivElement>(null)
  const changeButton = useRef<HTMLButtonElement>(null)
  const pickerBox = useRef<HTMLDivElement>(null)
  const close = useRef(() => (picking ? onPicking(false) : onClose()))
  useEffect(() => {
    close.current = () => (picking ? onPicking(false) : onClose())
  })

  useEffect(() => {
    box.current?.focus()
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && close.current()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])

  // 펼치면 초점을 주소 찾기 안으로 옮기고 접으면 위치 변경으로 옮긴다. 창이 처음부터 펼친 채로 열려도 주소 찾기로 간다.
  const wasPicking = useRef(false)
  useEffect(() => {
    if (picking) pickerBox.current?.focus()
    else if (wasPicking.current) changeButton.current?.focus()
    wasPicking.current = picking
  }, [picking])

  // 창 안에서 누르기 시작해 바깥에서 뗀 것은 바깥 누르기로 치지 않는다.
  // 주소 찾기 창(iframe) 안을 누르면 이 문서에는 누르기가 아예 오지 않으므로 그것도 닫지 않는다.
  const pressedOutside = useRef(false)

  return (
    <div
      className="fixed inset-0 z-40 flex items-end justify-center bg-[rgba(4,3,12,.6)] lg:items-start lg:pt-[10dvh]"
      onPointerDown={(e) => {
        pressedOutside.current = e.target === e.currentTarget
      }}
      onClick={(e) => {
        if (e.target === e.currentTarget && pressedOutside.current) onClose()
        pressedOutside.current = false
      }}
    >
      <div
        ref={box}
        role="dialog"
        aria-modal="true"
        aria-label="거리·분류"
        tabIndex={-1}
        className="max-h-[90dvh] w-full max-w-[480px] lg:max-h-[84dvh] overflow-y-auto overscroll-contain rounded-t-md border border-line bg-[rgba(16,12,38,.97)] p-5 text-text outline-none lg:rounded-md"
      >
        {/* 기준 위치: 제목 옆에 지금 위치 이름이 있고 그 아래 거리·분류 칩과 같은 모양의 단추 둘 */}
        <div className="mb-2 flex min-w-0 items-baseline gap-2">
          <h2 className="shrink-0 text-sm font-bold text-muted">기준 위치</h2>
          <span data-testid="place-row" className="min-w-0 truncate text-sm text-text">{placeLabel}</span>
        </div>
        <div className="flex flex-wrap gap-2">
          {'geolocation' in navigator && (
            <button type="button" onClick={onHere} className={chipClass()}>현재 위치</button>
          )}
          <button
            ref={changeButton}
            type="button"
            aria-expanded={picking}
            aria-controls="range-sheet-picker"
            onClick={() => onPicking(!picking)}
            className={chipClass(picking)}
          >
            위치 변경
          </button>
        </div>
        {picking && (
          <div ref={pickerBox} id="range-sheet-picker" role="group" aria-label="주소 찾기" tabIndex={-1} className="mt-3 outline-none">
            {picker}
          </div>
        )}
        <h2 className="mt-4 mb-2 text-sm font-bold text-muted">거리</h2>
        <div className="flex flex-wrap gap-2">
          {RADII.map(({ value, label }) => (
            <Chip key={value} selected={radius === value} onClick={() => onRadius(value)}>{label}</Chip>
          ))}
        </div>
        <h2 className="mt-4 mb-2 text-sm font-bold text-muted">분류</h2>
        <div role="group" aria-label="분류" className="flex flex-wrap gap-1.5">
          {FOOD_GROUPS.map(({ value, label }) => (
            <Chip key={value} selected={groups.includes(value)} onClick={() => onToggleGroup(value)}>{label}</Chip>
          ))}
        </div>
        {needOneGroup && <p className="mt-2 text-sm text-gold">하나는 골라 주세요.</p>}
        <Button variant="sub" className="mt-5 w-full" onClick={onClose}>닫기</Button>
      </div>
    </div>
  )
}
