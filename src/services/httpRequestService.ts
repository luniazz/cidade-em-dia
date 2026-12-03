import type {
  CreateUrbanRequestInput,
  UpdateStatusInput,
  UrbanRequest,
} from "../domain/requests"
import type {
  CategoryChartEntry,
  DailySeriesEntry,
  RequestAnalytics,
} from "../domain/requestAnalytics"
import type { ApiClient } from "./apiClient"
import { ApiClientError } from "./apiClient"
import type { RequestService } from "./requestServiceContract"
import { RequestServiceError, isUrbanRequest } from "./requestServiceContract"

/**
 * Implementação de `RequestService` sobre a API Spring Boot.
 *
 * Rotas usadas:
 * - públicas: `POST /api/solicitacoes`, `GET /api/solicitacoes/{protocolo}`,
 *   `GET /api/indicadores`;
 * - administrativas: `GET /api/admin/solicitacoes`,
 *   `GET /api/admin/solicitacoes/{protocolo}`,
 *   `POST /api/admin/solicitacoes/{protocolo}/historico`.
 *
 * Toda resposta é validada antes de chegar à tela, com as mesmas regras
 * aplicadas aos dados do `localStorage`. Falhas viram `RequestServiceError`
 * com códigos distintos para rede, HTTP, validação e resposta inválida.
 */

export interface HttpRequestServiceDeps {
  client: ApiClient
}

const INVALID_RESPONSE_MESSAGE =
  "O servidor retornou dados de solicitação em um formato inesperado."

function protocolPath(protocol: string): string {
  return encodeURIComponent(protocol.trim())
}

function toServiceError(error: unknown): RequestServiceError {
  if (error instanceof RequestServiceError) return error
  if (!(error instanceof ApiClientError)) {
    return new RequestServiceError(
      "http-error",
      "Não foi possível concluir a operação agora. Tente novamente.",
    )
  }
  switch (error.kind) {
    case "network":
      return new RequestServiceError("network-error", error.message)
    case "not-found":
      return new RequestServiceError("not-found", error.message)
    case "invalid-response":
      return new RequestServiceError("invalid-response", error.message)
    case "http":
      if (error.code === "validation-failed") {
        const fieldMessages = error.fields ? Object.values(error.fields) : []
        return new RequestServiceError(
          "validation-failed",
          fieldMessages.length > 0 ? fieldMessages.join(" ") : error.message,
        )
      }
      if (error.code === "protocol-exhausted") {
        return new RequestServiceError("protocol-exhausted", error.message)
      }
      return new RequestServiceError("http-error", error.message)
  }
}

function toUrbanRequest(value: unknown): UrbanRequest {
  if (!isUrbanRequest(value)) {
    throw new RequestServiceError("invalid-response", INVALID_RESPONSE_MESSAGE)
  }
  return value
}

function isNonNegativeInteger(value: unknown): value is number {
  return typeof value === "number" && Number.isInteger(value) && value >= 0
}

function isCategoryChartEntry(value: unknown): value is CategoryChartEntry {
  if (typeof value !== "object" || value === null) return false
  const entry = value as Record<string, unknown>
  return typeof entry.name === "string" && isNonNegativeInteger(entry.value)
}

function isDailySeriesEntry(value: unknown): value is DailySeriesEntry {
  if (typeof value !== "object" || value === null) return false
  const entry = value as Record<string, unknown>
  return (
    typeof entry.day === "string" &&
    isNonNegativeInteger(entry.registradas) &&
    isNonNegativeInteger(entry.resolvidas)
  )
}

/** Guarda estrutural da resposta de `GET /api/indicadores`. */
export function isRequestAnalytics(value: unknown): value is RequestAnalytics {
  if (typeof value !== "object" || value === null) return false
  const analytics = value as Record<string, unknown>
  const kpis = analytics.kpis as Record<string, unknown> | null | undefined
  if (typeof kpis !== "object" || kpis === null) return false
  if (
    !isNonNegativeInteger(kpis.aguardandoAtendimento) ||
    !isNonNegativeInteger(kpis.emAtendimento) ||
    !isNonNegativeInteger(kpis.resolvidasNoMes) ||
    !isNonNegativeInteger(kpis.totalSolicitacoes)
  ) {
    return false
  }
  return (
    Array.isArray(analytics.categoryData) &&
    analytics.categoryData.every(isCategoryChartEntry) &&
    Array.isArray(analytics.weeklySeries) &&
    analytics.weeklySeries.length === 7 &&
    analytics.weeklySeries.every(isDailySeriesEntry)
  )
}

export function createHttpRequestService(
  deps: HttpRequestServiceDeps,
): RequestService {
  const { client } = deps

  /** GET que trata 404 como ausência (`null`), não como erro. */
  async function getOrNull(path: string): Promise<UrbanRequest | null> {
    try {
      return toUrbanRequest(await client.get(path))
    } catch (error) {
      if (error instanceof ApiClientError && error.kind === "not-found") {
        return null
      }
      throw toServiceError(error)
    }
  }

  return {
    // Não há armazenamento local a preparar. A disponibilidade da API é
    // verificada por cada tela, para que um servidor fora do ar não impeça
    // a aplicação de abrir.
    async initialize() {},

    async getAll() {
      let body: unknown
      try {
        body = await client.get("/api/admin/solicitacoes")
      } catch (error) {
        throw toServiceError(error)
      }
      if (!Array.isArray(body)) {
        throw new RequestServiceError(
          "invalid-response",
          INVALID_RESPONSE_MESSAGE,
        )
      }
      return body.map(toUrbanRequest)
    },

    async getByProtocol(protocol) {
      if (!protocol.trim()) return null
      return getOrNull(`/api/solicitacoes/${protocolPath(protocol)}`)
    },

    async getAdminByProtocol(protocol) {
      if (!protocol.trim()) return null
      return getOrNull(`/api/admin/solicitacoes/${protocolPath(protocol)}`)
    },

    async create(input: CreateUrbanRequestInput) {
      try {
        return toUrbanRequest(await client.post("/api/solicitacoes", input))
      } catch (error) {
        throw toServiceError(error)
      }
    },

    async updateStatus(protocol: string, input: UpdateStatusInput) {
      try {
        return toUrbanRequest(
          await client.post(
            `/api/admin/solicitacoes/${protocolPath(protocol)}/historico`,
            { status: input.status, note: input.note },
          ),
        )
      } catch (error) {
        throw toServiceError(error)
      }
    },

    async getAnalytics() {
      let body: unknown
      try {
        body = await client.get("/api/indicadores")
      } catch (error) {
        throw toServiceError(error)
      }
      if (!isRequestAnalytics(body)) {
        throw new RequestServiceError(
          "invalid-response",
          "O servidor retornou os indicadores em um formato inesperado.",
        )
      }
      return body
    },
  }
}
