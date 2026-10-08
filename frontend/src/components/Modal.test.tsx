import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { expect, test } from 'vitest'
import Modal from '@/components/Modal'

function Opener() {
  const [open, setOpen] = useState(false)
  return (
    <>
      <button type="button" onClick={() => setOpen(true)}>신고</button>
      {open && (
        <Modal title="신고하기" onClose={() => setOpen(false)}>
          <button type="button">첫 단추</button>
          <button type="button" onClick={() => setOpen(false)}>닫기</button>
        </Modal>
      )}
    </>
  )
}

test('창 안에서 Tab 을 누르면 창 밖으로 나가지 않고 돈다', async () => {
  render(<Opener />)
  await userEvent.click(screen.getByRole('button', { name: '신고' }))

  await userEvent.tab()
  expect(screen.getByRole('button', { name: '첫 단추' })).toHaveFocus()
  await userEvent.tab()
  expect(screen.getByRole('button', { name: '닫기' })).toHaveFocus()
  await userEvent.tab()
  expect(screen.getByRole('button', { name: '첫 단추' })).toHaveFocus()
  await userEvent.tab({ shift: true })
  expect(screen.getByRole('button', { name: '닫기' })).toHaveFocus()
})

test('창을 닫으면 창을 연 단추로 포커스가 돌아간다', async () => {
  render(<Opener />)
  await userEvent.click(screen.getByRole('button', { name: '신고' }))
  await userEvent.keyboard('{Escape}')

  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: '신고' })).toHaveFocus()
})
