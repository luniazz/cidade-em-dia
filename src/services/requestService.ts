import type {
  CreateUrbanRequestInput,
  UpdateStatusInput,
  UrbanRequest,
} from "../domain/requests"
import type { RequestAnalytics } from "../domain/requestAnalytics"
import { deriveRequestAnalytics } from "../domain/requestAnalytics"
import { getLocalDateOnly } from "../utils/date"
import { generateId } from "../utils/id"
import { formatProtocol, getNextSequence } from "../utils/protocol"
import { seedRequests } from "../data/seedRequests"
import type { RequestService } from "./requestServiceContract"
import { RequestServiceError, isUrbanRequest } from "./requestServiceContract"
import type { DataSource } from "./dataSource"
import { resolveDataSource } from "./dataSource"
import type { FetchLike } from "./apiClient"
import { createApiClient } from "./apiClient"
import { createHttpRequestService } from "./httpRequestService"

// As telas continuam importando o erro e os tipos daqui.
export { RequestServiceError }
export type {
  RequestService,
  RequestServiceErrorCode,
} from "./requestServiceContract"

/**
 * Camada de persistência local das solicitações (`localStorage`). Os
 * componentes e páginas não devem acessar `localStorage` diretamente: toda a
 * leitura, escrita, validação e geração de protocolo/id passam por aqui.
 *
 * A API pública é assíncrona mesmo o `localStorage` sendo síncrono, para que
 * as telas já tratem loading/sucesso/erro como fariam com uma API real, e
 * para que uma futura troca por IndexedDB ou uma API HTTP não exija
 * reescrever os componentes.
 */

const STORAGE_KEY = "cidade-em-dia:requests:v1"

/** Superfície mínima de armazenamento exigida pelo serviço, injetável em testes. */
export interface StorageLike {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
}

export interface RequestServiceDeps {
  storage: StorageLike
  /** Função de relógio injetável para testes determinísticos. */
  now?: () => Date
  /** Função de geração de id injetável para testes determinísticos. */
  generateId?: () => string
}

/**
 * Cria uma instância do serviço com dependências injetáveis (storage,
 * relógio e gerador de id), permitindo testes determinísticos com um
 * armazenamento fake em memória — sem jsdom e sem mock global de
 * `localStorage`.
 */
export function createRequestService(deps: RequestServiceDeps): RequestService {
  const { storage } = deps
  const now = deps.now ?? (() => new Date())
  const idFactory = deps.generateId ?? generateId

  let initPromise: Promise<void> | null = null

  function readRaw(): string | null {
    try {
      return storage.getItem(STORAGE_KEY)
    } catch {
      throw new RequestServiceError(
        "storage-unavailable",
        "Não foi possível acessar o armazenamento local do navegador.",
      )
    }
  }

  function parseStoredList(raw: string): UrbanRequest[] {
    let parsed: unknown
    try {
      parsed = JSON.parse(raw)
    } catch {
      throw new RequestServiceError(
        "storage-corrupted",
        "Os dados salvos localmente estão corrompidos (formato JSON inválido).",
      )
    }

    if (!Array.isArray(parsed) || !parsed.every(isUrbanRequest)) {
      throw new RequestServiceError(
        "storage-corrupted",
        "Os dados salvos localmente têm um formato inesperado.",
      )
    }

    return parsed
  }

  function readAll(): UrbanRequest[] {
    const raw = readRaw()
    if (raw === null) return []
    return parseStoredList(raw)
  }

  function persistAll(requests: UrbanRequest[]): void {
    try {
      storage.setItem(STORAGE_KEY, JSON.stringify(requests))
    } catch {
      throw new RequestServiceError(
        "storage-write-failed",
        "Não foi possível salvar os dados no armazenamento local.",
      )
    }
  }

  async function doInitialize(): Promise<void> {
    const raw = readRaw()
    if (raw === null) {
      // Chave ausente: primeira vez que a aplicação roda neste navegador.
      persistAll([...seedRequests])
      return
    }
    // Uma lista persistida vazia ("[]") já representa armazenamento
    // existente e não deve receber a seed novamente. Valida o conteúdo já
    // aqui para que uma corrupção seja detectada no boot da aplicação, e não
    // apenas na primeira leitura feita pela UI.
    parseStoredList(raw)
  }

  // `initialize` é idempotente: chamadas concorrentes compartilham a mesma
  // promise, e uma falha permite nova tentativa na próxima chamada (não fica
  // presa em um estado de erro permanente). Os demais métodos chamam esta
  // mesma função internamente, então são seguros mesmo se usados antes do
  // boot explícito do App.
  function ensureInitialized(): Promise<void> {
    if (!initPromise) {
      initPromise = doInitialize().catch((error: unknown) => {
        initPromise = null
        throw error
      })
    }
    return initPromise
  }

  function findIndexByProtocol(
    requests: UrbanRequest[],
    protocol: string,
  ): number {
    const normalized = protocol.trim().toUpperCase()
    return requests.findIndex((r) => r.protocol.toUpperCase() === normalized)
  }

  async function initialize(): Promise<void> {
    await ensureInitialized()
  }

  async function getAll(): Promise<UrbanRequest[]> {
    await ensureInitialized()
    return readAll()
  }

  async function getByProtocol(protocol: string): Promise<UrbanRequest | null> {
    await ensureInitialized()
    const all = readAll()
    const index = findIndexByProtocol(all, protocol)
    return index === -1 ? null : all[index]
  }

  async function create(input: CreateUrbanRequestInput): Promise<UrbanRequest> {
    await ensureInitialized()
    const all = readAll()

    const currentDate = now()
    const year = currentDate.getFullYear()

    let protocol: string
    try {
      // Não há resolução de concorrência entre abas/usuários nesta etapa:
      // a sequência é calculada a partir da última leitura do storage, o
      // que pode colidir em uma escrita simultânea de duas abas. Um cenário
      // aceitável para o escopo atual (frontend-only, um único operador).
      const sequence = getNextSequence(
        all.map((r) => r.protocol),
        year,
      )
      protocol = formatProtocol(year, sequence)
    } catch {
      throw new RequestServiceError(
        "protocol-exhausted",
        `Não foi possível gerar um novo protocolo para o ano ${year}: limite de solicitações para o ano foi atingido.`,
      )
    }

    let id: string
    try {
      id = idFactory()
    } catch {
      throw new RequestServiceError(
        "id-generation-failed",
        "Não foi possível gerar um identificador seguro para a solicitação.",
      )
    }

    const occurredAt = currentDate.toISOString()
    const request: UrbanRequest = {
      id,
      protocol,
      categoryId: input.categoryId,
      address: input.address,
      description: input.description,
      reference: input.reference,
      name: input.name,
      email: input.email,
      date: getLocalDateOnly(currentDate),
      status: "recebida",
      timeline: [{ status: "recebida", occurredAt }],
    }

    persistAll([...all, request])
    return request
  }

  async function updateStatus(
    protocol: string,
    input: UpdateStatusInput,
  ): Promise<UrbanRequest> {
    await ensureInitialized()
    const all = readAll()
    const index = findIndexByProtocol(all, protocol)

    if (index === -1) {
      throw new RequestServiceError(
        "not-found",
        `Solicitação com protocolo "${protocol}" não foi encontrada.`,
      )
    }

    const current = all[index]
    const note = input.note?.trim() || undefined
    const isSameStatus = input.status === current.status

    if (isSameStatus && !note) {
      // Mesmo status sem observação nova: nada muda. Não cria evento vazio
      // nem persiste, e devolve o registro atual para que a UI não simule
      // uma confirmação de alteração que não ocorreu.
      return current
    }

    const occurredAt = now().toISOString()
    // A timeline é histórico, não um espelho do status atual: eventos
    // anteriores nunca são removidos ou reconstruídos, o novo evento é
    // sempre acrescentado ao final, e o mesmo status pode se repetir (ex.:
    // uma regressão para uma etapa anterior seguida de novo avanço).
    const updated: UrbanRequest = {
      ...current,
      status: input.status,
      timeline: [
        ...current.timeline,
        { status: input.status, occurredAt, note },
      ],
    }

    const updatedAll = [...all]
    updatedAll[index] = updated
    persistAll(updatedAll)
    return updated
  }

  async function getAnalytics(): Promise<RequestAnalytics> {
    return deriveRequestAnalytics(await getAll(), now())
  }

  return {
    initialize,
    getAll,
    getByProtocol,
    // No modo local não há separação entre visão pública e administrativa:
    // os dados estão todos no próprio navegador.
    getAdminByProtocol: getByProtocol,
    create,
    updateStatus,
    getAnalytics,
  }
}

const localStorageAdapter: StorageLike = {
  getItem(key: string): string | null {
    return window.localStorage.getItem(key)
  },
  setItem(key: string, value: string): void {
    window.localStorage.setItem(key, value)
  },
}

export interface RequestServiceSourceDeps {
  storage: StorageLike
  /** `fetch` injetável em testes; por padrão, o `fetch` global. */
  fetch?: FetchLike
}

/**
 * Cria a implementação correspondente à origem de dados: `local` usa o
 * `localStorage` (comportamento original) e `api` usa a API Spring Boot.
 */
export function createRequestServiceForSource(
  source: DataSource,
  deps: RequestServiceSourceDeps,
): RequestService {
  if (source === "api") {
    return createHttpRequestService({
      client: createApiClient({ fetch: deps.fetch }),
    })
  }
  return createRequestService({ storage: deps.storage })
}

/**
 * Instância usada pela aplicação real, escolhida por `VITE_DATA_SOURCE`
 * (padrão: `local`). Não toca `window` nem `fetch` na importação do módulo —
 * apenas quando um método é efetivamente chamado — para que o arquivo possa
 * ser importado com segurança em ambiente Node (ex.: Vitest).
 */
export const requestService: RequestService = createRequestServiceForSource(
  resolveDataSource(import.meta.env.VITE_DATA_SOURCE),
  { storage: localStorageAdapter },
)
