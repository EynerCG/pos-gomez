import { afterEach, describe, expect, it } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { useState } from 'react'
import { ConfirmDialog, Drawer } from './Drawer'

afterEach(cleanup)

function Harness() {
  const [panel, setPanel] = useState(false)
  const [confirm, setConfirm] = useState(false)
  return (
    <>
      <button onClick={() => setPanel(true)}>Ver precios</button>
      <Drawer open={panel} onClose={() => setPanel(false)} title="Precios de la base" footer={<button onClick={() => setConfirm(true)}>Aplicar</button>}>
        <input aria-label="Buscar" data-autofocus />
      </Drawer>
      <ConfirmDialog open={confirm} onClose={() => setConfirm(false)} title="¿Aplicar?" actions={<button data-autofocus>Volver</button>}>
        Texto
      </ConfirmDialog>
    </>
  )
}

describe('Drawer', () => {
  it('moves the focus in, closes with Escape and gives the focus back', () => {
    render(<Harness />)
    const opener = screen.getByText('Ver precios')
    opener.focus()
    fireEvent.click(opener)
    expect(screen.getByRole('dialog', { name: 'Precios de la base' })).toBeTruthy()
    expect(document.activeElement).toBe(screen.getByLabelText('Buscar'))
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByRole('dialog')).toBeNull()
    expect(document.activeElement).toBe(opener)
  })

  it('keeps Tab inside the panel', () => {
    render(<Harness />)
    fireEvent.click(screen.getByText('Ver precios'))
    const last = screen.getByText('Aplicar')
    last.focus()
    fireEvent.keyDown(document, { key: 'Tab' })
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Cerrar' }))
    fireEvent.keyDown(document, { key: 'Tab', shiftKey: true })
    expect(document.activeElement).toBe(last)
  })

  it('closes only the confirmation on top with Escape', () => {
    render(<Harness />)
    fireEvent.click(screen.getByText('Ver precios'))
    screen.getByText('Aplicar').focus()
    fireEvent.click(screen.getByText('Aplicar'))
    expect(document.activeElement).toBe(screen.getByText('Volver'))
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(screen.getByRole('dialog')).toBeTruthy()
    expect(document.activeElement).toBe(screen.getByText('Aplicar'))
  })
})
