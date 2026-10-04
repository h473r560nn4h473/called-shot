import { screen, within } from '@testing-library/react'
import { expect, test } from 'vitest'
import { renderRoute } from '@/test/renderRoute'

test('labelsAreRevelationShopBoardMe', () => {
  renderRoute('/board')

  const nav = screen.getByRole('navigation', { name: '주요 메뉴' })
  const names = within(nav).getAllByRole('link').map((a) => a.textContent?.replace(/[∞☰◔]/g, '').trim())
  expect(names.filter((name) => name !== 'Called Shot')).toEqual(['계시', '교신', '성좌'])
  expect(nav).not.toHaveTextContent('뽑기')
})
