import type { AttachmentRecord } from "../domain/attachments"

/**
 * Contrato comum das implementações de `attachmentService`: a local
 * (IndexedDB) e a HTTP (API Spring Boot). As telas e componentes dependem
 * somente deste contrato, nunca de uma implementação específica.
 */

/** Códigos do modo local (IndexedDB). */
type LocalAttachmentErrorCode = "invalid-file" | "storage-unavailable" | "storage-read-failed" | "storage-write-failed"

/** Códigos exclusivos da integração com a API. */
type RemoteAttachmentErrorCode = "not-found" | "network-error" | "http-error" | "invalid-response" | "not-supported"

export type AttachmentServiceErrorCode = LocalAttachmentErrorCode | RemoteAttachmentErrorCode

const REMOTE_ATTACHMENT_ERROR_CODES: readonly AttachmentServiceErrorCode[] = [
  "not-found",
  "network-error",
  "http-error",
  "invalid-response",
  "not-supported",
]

/** `true` para erros que só ocorrem no modo API (falha de rede, HTTP etc.). */
export function isRemoteAttachmentErrorCode(
  code: AttachmentServiceErrorCode,
): boolean {
  return REMOTE_ATTACHMENT_ERROR_CODES.includes(code)
}

/** Erro tipado do serviço. A mensagem já é segura para mostrar ao usuário — nunca expõe DOMException ou detalhes técnicos. */
export class AttachmentServiceError extends Error {
  readonly code: AttachmentServiceErrorCode

  constructor(code: AttachmentServiceErrorCode, message: string) {
    super(message)
    this.name = "AttachmentServiceError"
    this.code = code
  }
}

/**
 * `requestId` é o `UrbanRequest.id` da solicitação: um UUID no modo local e
 * o próprio protocolo no modo API.
 */
export interface AttachmentService {
  initialize(): Promise<void>
  save(requestId: string, file: File): Promise<AttachmentRecord>
  getByRequestId(requestId: string): Promise<AttachmentRecord | null>
  deleteByRequestId(requestId: string): Promise<void>
}
