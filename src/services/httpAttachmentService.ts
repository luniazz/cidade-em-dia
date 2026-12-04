import type { AttachmentRecord } from "../domain/attachments"
import {
  ALLOWED_ATTACHMENT_MIME_TYPES,
  validateAttachmentFile,
} from "../domain/attachments"
import type { ApiClient } from "./apiClient"
import { ApiClientError } from "./apiClient"
import type { AttachmentService } from "./attachmentServiceContract"
import { AttachmentServiceError } from "./attachmentServiceContract"

/**
 * Implementação de `AttachmentService` sobre a API Spring Boot (modo `api`).
 *
 * Rotas usadas (`requestId` é o protocolo da solicitação neste modo):
 * - `PUT /api/solicitacoes/{protocolo}/anexo`, em `multipart/form-data`,
 *   com o arquivo na parte `file`;
 * - `GET /api/solicitacoes/{protocolo}/anexo`, que devolve a imagem.
 *
 * O servidor aceita no máximo uma foto por solicitação e não substitui a
 * existente (responde 409). O fluxo da `NovaSolicitacao` envia a foto uma
 * única vez, logo após o cadastro, então esse caso não ocorre no uso normal.
 */

export interface HttpAttachmentServiceDeps {
  client: ApiClient
  /** Relógio injetável para `createdAt` determinístico em teste. */
  now?: () => Date
}

/** Corpo da resposta do envio (`AnexoResponse` no backend). */
interface UploadResponse {
  fileName: string
  contentType: string
  size: number
}

const READ_ERROR_MESSAGE =
  "Não foi possível consultar a foto da solicitação no servidor."
const SAVE_ERROR_MESSAGE =
  "Não foi possível enviar a foto ao servidor. Tente novamente."
const INVALID_RESPONSE_MESSAGE =
  "O servidor retornou a foto em um formato inesperado."

const ACCEPT = ALLOWED_ATTACHMENT_MIME_TYPES.join(", ")

function attachmentPath(requestId: string): string {
  return `/api/solicitacoes/${encodeURIComponent(requestId.trim())}/anexo`
}

function isUploadResponse(value: unknown): value is UploadResponse {
  if (typeof value !== "object" || value === null) return false
  const body = value as Record<string, unknown>
  return (
    typeof body.fileName === "string" &&
    body.fileName.trim().length > 0 &&
    typeof body.contentType === "string" &&
    typeof body.size === "number" &&
    validateAttachmentFile({ type: body.contentType, size: body.size }).valid
  )
}

/**
 * Extrai o nome do arquivo do cabeçalho `Content-Disposition`, preferindo a
 * forma codificada `filename*=UTF-8''...` (nomes com acentos).
 */
function fileNameFromContentDisposition(header: string | null): string | null {
  if (!header) return null
  const encoded = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(header)
  if (encoded) {
    try {
      return decodeURIComponent(encoded[1].trim())
    } catch {
      // Codificação inválida: tenta a forma simples abaixo.
    }
  }
  const quoted = /filename\s*=\s*"((?:\\.|[^"\\])*)"/i.exec(header)
  if (quoted) return quoted[1].replace(/\\(.)/g, "$1")
  const plain = /filename\s*=\s*([^;]+)/i.exec(header)
  return plain ? plain[1].trim() : null
}

function toSaveError(error: unknown): AttachmentServiceError {
  if (!(error instanceof ApiClientError)) {
    return new AttachmentServiceError("http-error", SAVE_ERROR_MESSAGE)
  }
  switch (error.kind) {
    case "network":
      return new AttachmentServiceError("network-error", error.message)
    case "not-found":
      return new AttachmentServiceError("not-found", error.message)
    case "invalid-response":
      return new AttachmentServiceError(
        "invalid-response",
        INVALID_RESPONSE_MESSAGE,
      )
    case "http":
      // 400 (validação) e 413 (acima do limite do multipart): o servidor
      // recusou o arquivo, com uma mensagem já pronta para o usuário.
      if (
        error.code === "validation-failed" ||
        error.code === "file-too-large"
      ) {
        return new AttachmentServiceError(
          "invalid-file",
          error.fields?.file ?? error.message,
        )
      }
      return new AttachmentServiceError("http-error", error.message)
  }
}

function toReadError(error: unknown): AttachmentServiceError {
  if (error instanceof ApiClientError && error.kind === "network") {
    return new AttachmentServiceError("network-error", READ_ERROR_MESSAGE)
  }
  if (error instanceof ApiClientError && error.kind === "invalid-response") {
    return new AttachmentServiceError(
      "invalid-response",
      INVALID_RESPONSE_MESSAGE,
    )
  }
  return new AttachmentServiceError("http-error", READ_ERROR_MESSAGE)
}

export function createHttpAttachmentService(
  deps: HttpAttachmentServiceDeps,
): AttachmentService {
  const { client } = deps
  const now = deps.now ?? (() => new Date())

  async function initialize(): Promise<void> {
    // Nada a preparar: a API já está pronta quando responde.
  }

  async function save(
    requestId: string,
    file: File,
  ): Promise<AttachmentRecord> {
    // Mesma revalidação do modo local; o servidor valida de novo.
    const validation = validateAttachmentFile(file)
    if (!validation.valid) {
      throw new AttachmentServiceError("invalid-file", validation.error.message)
    }

    const form = new FormData()
    form.append("file", file, file.name)

    let body: unknown
    try {
      body = await client.putForm(attachmentPath(requestId), form)
    } catch (error) {
      throw toSaveError(error)
    }

    if (!isUploadResponse(body)) {
      throw new AttachmentServiceError(
        "invalid-response",
        INVALID_RESPONSE_MESSAGE,
      )
    }

    return {
      requestId,
      blob: file,
      fileName: body.fileName,
      createdAt: now().toISOString(),
    }
  }

  async function getByRequestId(
    requestId: string,
  ): Promise<AttachmentRecord | null> {
    let blob: Blob
    let headers: Headers
    try {
      ;({ blob, headers } = await client.getBinary(
        attachmentPath(requestId),
        ACCEPT,
      ))
    } catch (error) {
      // 404 é a ausência normal de foto (ou de solicitação), não um erro.
      if (error instanceof ApiClientError && error.kind === "not-found") {
        return null
      }
      throw toReadError(error)
    }

    // O instante de gravação vem do `Last-Modified` do arquivo no servidor:
    // a tabela ANEXO não tem coluna de data.
    const lastModified = Date.parse(headers.get("Last-Modified") ?? "")
    if (!validateAttachmentFile(blob).valid || Number.isNaN(lastModified)) {
      throw new AttachmentServiceError(
        "invalid-response",
        INVALID_RESPONSE_MESSAGE,
      )
    }

    return {
      requestId,
      blob,
      fileName:
        fileNameFromContentDisposition(
          headers.get("Content-Disposition"),
        )?.trim() || "imagem",
      createdAt: new Date(lastModified).toISOString(),
    }
  }

  async function deleteByRequestId(): Promise<void> {
    // A API não tem rota de remoção nesta etapa (e nenhuma tela remove fotos).
    throw new AttachmentServiceError(
      "not-supported",
      "A remoção de fotos ainda não está disponível no servidor.",
    )
  }

  return { initialize, save, getByRequestId, deleteByRequestId }
}
