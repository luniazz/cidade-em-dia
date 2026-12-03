import type {
  CreateUrbanRequestInput,
  RequestTimelineEvent,
  UpdateStatusInput,
  UrbanRequest,
} from "../domain/requests"
import { isRequestCategoryId, isRequestStatus } from "../domain/requests"
import type { RequestAnalytics } from "../domain/requestAnalytics"
import { formatDateOnlyPtBR, isIsoInstant } from "../utils/date"
import { isValidProtocol } from "../utils/protocol"

/**
 * Contrato comum das implementações de `requestService`: a local
 * (`localStorage`) e a HTTP (API Spring Boot). As telas dependem somente
 * deste contrato, nunca de uma implementação específica.
 */

/** Códigos do modo local; o modo API acrescenta os de `ApiOnlyErrorCode`. */
type LocalErrorCode = "storage-unavailable" | "storage-write-failed" | "storage-corrupted" | "not-found" | "protocol-exhausted" | "id-generation-failed"

/** Códigos exclusivos da integração com a API. */
type ApiOnlyErrorCode = "network-error" | "http-error" | "validation-failed" | "invalid-response"

export type RequestServiceErrorCode = LocalErrorCode | ApiOnlyErrorCode

/** Erro tipado do serviço. Não é um sistema global de erros — apenas um envelope com código + mensagem em pt-BR. */
export class RequestServiceError extends Error {
  readonly code: RequestServiceErrorCode

  constructor(code: RequestServiceErrorCode, message: string) {
    super(message)
    this.name = "RequestServiceError"
    this.code = code
  }
}

export interface RequestService {
  initialize(): Promise<void>
  /** Todas as solicitações, com dados de contato. Uso administrativo. */
  getAll(): Promise<UrbanRequest[]>
  /** Consulta pública por protocolo. Na API, não inclui nome nem e-mail. */
  getByProtocol(protocol: string): Promise<UrbanRequest | null>
  /** Consulta administrativa por protocolo, com dados de contato. */
  getAdminByProtocol(protocol: string): Promise<UrbanRequest | null>
  create(input: CreateUrbanRequestInput): Promise<UrbanRequest>
  updateStatus(
    protocol: string,
    input: UpdateStatusInput,
  ): Promise<UrbanRequest>
  /** Indicadores agregados públicos (KPIs, categorias e últimos sete dias). */
  getAnalytics(): Promise<RequestAnalytics>
}

function isRequestTimelineEvent(value: unknown): value is RequestTimelineEvent {
  if (typeof value !== "object" || value === null) return false
  const event = value as Record<string, unknown>

  if (typeof event.status !== "string" || !isRequestStatus(event.status)) {
    return false
  }
  if (typeof event.occurredAt !== "string" || !isIsoInstant(event.occurredAt)) {
    return false
  }
  if (event.note !== undefined && typeof event.note !== "string") {
    return false
  }

  return true
}

/**
 * Guarda estrutural de um `UrbanRequest` vindo de fora do código (JSON do
 * `localStorage` ou resposta da API) — nunca um `as UrbanRequest` direto.
 * Campos opcionais precisam estar ausentes ou ser string: `null` é rejeitado.
 */
export function isUrbanRequest(value: unknown): value is UrbanRequest {
  if (typeof value !== "object" || value === null) return false
  const request = value as Record<string, unknown>

  if (typeof request.id !== "string" || request.id.length === 0) return false
  if (
    typeof request.protocol !== "string" ||
    !isValidProtocol(request.protocol)
  ) {
    return false
  }
  if (
    typeof request.categoryId !== "string" ||
    !isRequestCategoryId(request.categoryId)
  ) {
    return false
  }
  if (typeof request.address !== "string" || request.address.length === 0) {
    return false
  }
  if (
    typeof request.description !== "string" ||
    request.description.length === 0
  ) {
    return false
  }
  if (
    request.reference !== undefined &&
    typeof request.reference !== "string"
  ) {
    return false
  }
  if (request.name !== undefined && typeof request.name !== "string") {
    return false
  }
  if (request.email !== undefined && typeof request.email !== "string") {
    return false
  }
  if (
    typeof request.date !== "string" ||
    formatDateOnlyPtBR(request.date) === null
  ) {
    return false
  }
  if (typeof request.status !== "string" || !isRequestStatus(request.status)) {
    return false
  }
  if (request.photo !== undefined && typeof request.photo !== "string") {
    return false
  }
  if (
    request.adminNote !== undefined &&
    typeof request.adminNote !== "string"
  ) {
    return false
  }
  if (
    !Array.isArray(request.timeline) ||
    request.timeline.length === 0 ||
    !request.timeline.every(isRequestTimelineEvent)
  ) {
    return false
  }
  const timeline = request.timeline as RequestTimelineEvent[]
  if (timeline[timeline.length - 1].status !== request.status) return false
  for (let index = 1; index < timeline.length; index += 1) {
    const previousTime = Date.parse(timeline[index - 1].occurredAt)
    const currentTime = Date.parse(timeline[index].occurredAt)
    if (currentTime < previousTime) return false
  }

  return true
}
