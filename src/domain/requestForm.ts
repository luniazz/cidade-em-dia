import type { RequestCategoryId } from "./requests"

/** Estado tipado do formulário de nova solicitação. */
export interface RequestFormValues {
  categoryId: RequestCategoryId | ""
  address: string
  reference: string
  description: string
  name: string
  email: string
  privacyAccepted: boolean
}

export type RequestFormErrors = Partial<Record<keyof RequestFormValues, string>>

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

const ADDRESS_MIN_LENGTH = 5
const DESCRIPTION_MIN_LENGTH = 10

// Limites máximos: mesmos do backend, derivados das colunas do modelo físico.
export const ADDRESS_MAX_LENGTH = 200
export const REFERENCE_MAX_LENGTH = 200
export const NAME_MAX_LENGTH = 100
export const EMAIL_MAX_LENGTH = 150

export function createEmptyRequestFormValues(): RequestFormValues {
  return {
    categoryId: "",
    address: "",
    reference: "",
    description: "",
    name: "",
    email: "",
    privacyAccepted: false,
  }
}

/**
 * Validação pura do formulário. Categoria, endereço e descrição são
 * obrigatórios (endereço com pelo menos 5 caracteres após trim, descrição com
 * pelo menos 10); nome e e-mail são opcionais (o e-mail só é validado quando
 * preenchido). Endereço, referência, nome e e-mail têm limites máximos, os
 * mesmos validados pelo backend.
 */
export function validateRequestForm(
  values: RequestFormValues,
): RequestFormErrors {
  const errors: RequestFormErrors = {}

  if (!values.categoryId) {
    errors.categoryId = "Selecione uma categoria."
  }
  const address = values.address.trim()
  if (!address) {
    errors.address = "Informe o endereço."
  } else if (address.length < ADDRESS_MIN_LENGTH) {
    errors.address = `Informe um endereço com pelo menos ${ADDRESS_MIN_LENGTH} caracteres.`
  } else if (address.length > ADDRESS_MAX_LENGTH) {
    errors.address = `Informe um endereço com no máximo ${ADDRESS_MAX_LENGTH} caracteres.`
  }

  const description = values.description.trim()
  if (!description) {
    errors.description = "Descreva o problema."
  } else if (description.length < DESCRIPTION_MIN_LENGTH) {
    errors.description = `Descreva o problema com pelo menos ${DESCRIPTION_MIN_LENGTH} caracteres.`
  }
  if (values.reference.trim().length > REFERENCE_MAX_LENGTH) {
    errors.reference = `Informe um ponto de referência com no máximo ${REFERENCE_MAX_LENGTH} caracteres.`
  }
  if (values.name.trim().length > NAME_MAX_LENGTH) {
    errors.name = `Informe um nome com no máximo ${NAME_MAX_LENGTH} caracteres.`
  }
  const email = values.email.trim()
  if (email && !EMAIL_PATTERN.test(email)) {
    errors.email = "E-mail inválido."
  } else if (email.length > EMAIL_MAX_LENGTH) {
    errors.email = `Informe um e-mail com no máximo ${EMAIL_MAX_LENGTH} caracteres.`
  }
  if (!values.privacyAccepted) {
    errors.privacyAccepted = "Aceite os termos para continuar."
  }

  return errors
}
