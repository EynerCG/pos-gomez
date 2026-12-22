import { render, screen } from '@testing-library/react'
import { expect, it } from 'vitest'
import { Field, Input } from './kit'

it('marks the input as wrong, not what wraps it', () => {
  render(
    <Field label="Valor" error="Escribe un valor.">
      <div>
        $ <Input />
      </div>
    </Field>,
  )
  const input = screen.getByRole('textbox')
  expect(input.getAttribute('aria-invalid')).toBe('true')
  expect(document.getElementById(input.getAttribute('aria-describedby')!)?.textContent).toBe('Escribe un valor.')
  expect(input.parentElement?.hasAttribute('aria-invalid')).toBe(false)
})
