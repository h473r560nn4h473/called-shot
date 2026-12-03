import { render } from '@testing-library/react'
import { expect, test, vi } from 'vitest'
import Pager from '@/components/Pager'

test('보던 쪽이 사라지면 남은 마지막 쪽으로 돌아간다', () => {
  const onChange = vi.fn()

  render(<Pager page={1} totalPages={1} onChange={onChange} />)

  expect(onChange).toHaveBeenCalledWith(0)
})

test('남은 것이 하나도 없어도 첫 쪽으로 돌아간다', () => {
  const onChange = vi.fn()

  render(<Pager page={2} totalPages={0} onChange={onChange} />)

  expect(onChange).toHaveBeenCalledWith(0)
})

test('있는 쪽을 보고 있으면 쪽을 바꾸지 않는다', () => {
  const onChange = vi.fn()

  render(<Pager page={1} totalPages={2} onChange={onChange} />)

  expect(onChange).not.toHaveBeenCalled()
})
