import { render } from '@testing-library/react'
import { expect, test } from 'vitest'
import favicon from '../../public/favicon.svg?raw'
import MiniBall from '@/components/MiniBall'
import { faviconSvg } from '@/lib/logoBall'

test('faviconMatchesLogoDrawing: 사이트 아이콘 파일은 앱 안 로고와 같은 그림이다', () => {
  expect(favicon.replace(/\r\n/g, '\n')).toBe(faviconSvg())
})

test('miniBallsKeepTheirOwnGradients: 공이 여러 개여도 그라데이션 이름이 겹치지 않는다', () => {
  const { container } = render(<><MiniBall size={28} /><MiniBall size={56} /></>)
  const ids = Array.from(container.querySelectorAll('radialGradient')).map((g) => g.id)
  expect(ids).toHaveLength(4)
  expect(new Set(ids).size).toBe(4)
  container.querySelectorAll('svg').forEach((svg, i) => expect(svg).toHaveAttribute('width', String([28, 56][i])))
})
