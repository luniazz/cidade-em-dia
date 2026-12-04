/**
 * Cliente HTTP mínimo da API do Cidade em Dia. É o único módulo do frontend
 * que chama `fetch`; telas e componentes nunca o usam diretamente — passam
 * pelos serviços.
 *
 * Responsabilidades: montar a requisição JSON, interpretar o status HTTP e
 * transformar qualquer falha em um `ApiClientError` com um `kind` explícito.
 * Não conhece o domínio: devolve o JSON como `unknown`, e quem chama valida.
 */

/** Superfície de `fetch` usada pelo cliente, injetável em testes. */
export type FetchLike = (input: string, init?: RequestInit) => Promise<Response>

/**
 * - `network`: a requisição não chegou a ter resposta (servidor fora do ar,
 *   sem conexão, CORS);
 * - `not-found`: HTTP 404;
 * - `http`: qualquer outra resposta fora da faixa 2xx;
 * - `invalid-response`: resposta 2xx cujo corpo não pôde ser lido (ex.: não é
 *   JSON quando JSON era esperado).
 */
export type ApiClientErrorKind = "network" | "not-found" | "http" | "invalid-response"

export class ApiClientError extends Error {
  readonly kind: ApiClientErrorKind
  /** Status HTTP, quando houve resposta. */
  readonly status?: number
  /** Código do corpo de erro da API (ex.: `validation-failed`), quando enviado. */
  readonly code?: string
  /** Erros por campo do corpo de erro da API, quando enviados. */
  readonly fields?: Readonly<Record<string, string>>

  constructor(
    kind: ApiClientErrorKind,
    message: string,
    details: {
      status?: number
      code?: string
      fields?: Record<string, string>
    } = {},
  ) {
    super(message)
    this.name = "ApiClientError"
    this.kind = kind
    this.status = details.status
    this.code = details.code
    this.fields = details.fields
  }
}

/** Resposta binária (ex.: a foto de uma solicitação), com os cabeçalhos HTTP. */
export interface BinaryResponse {
  blob: Blob
  headers: Headers
}

export interface ApiClient {
  get(path: string): Promise<unknown>
  post(path: string, body: unknown): Promise<unknown>
  /**
   * PUT em `multipart/form-data`. O `Content-Type` não é definido aqui: o
   * próprio `fetch` o preenche com o `boundary` correto a partir do FormData.
   */
  putForm(path: string, form: FormData): Promise<unknown>
  /** GET de conteúdo binário; erros continuam vindo como JSON (`ApiError`). */
  getBinary(path: string, accept: string): Promise<BinaryResponse>
}

export interface ApiClientDeps {
  /** Por padrão, o `fetch` global — resolvido só no momento da chamada. */
  fetch?: FetchLike
  /** Prefixo das URLs. Vazio usa a mesma origem (proxy `/api` do Vite). */
  baseUrl?: string
}

/** Corpo de erro padrão da API (`ApiError` no backend). */
interface ApiErrorBody {
  code: string
  message: string
  fields?: Record<string, string>
}

function isStringRecord(value: unknown): value is Record<string, string> {
  return (
    typeof value === "object" &&
    value !== null &&
    !Array.isArray(value) &&
    Object.values(value).every((item) => typeof item === "string")
  )
}

function isApiErrorBody(value: unknown): value is ApiErrorBody {
  if (typeof value !== "object" || value === null) return false
  const body = value as Record<string, unknown>
  return (
    typeof body.code === "string" &&
    typeof body.message === "string" &&
    (body.fields === undefined || isStringRecord(body.fields))
  )
}

async function readJson(response: Response): Promise<unknown> {
  const text = await response.text()
  return text.length === 0 ? undefined : JSON.parse(text)
}

export function createApiClient(deps: ApiClientDeps = {}): ApiClient {
  const baseUrl = deps.baseUrl ?? ""
  const doFetch: FetchLike = (input, init) =>
    (deps.fetch ?? globalThis.fetch)(input, init)

  async function request<T>(
    path: string,
    init: RequestInit,
    readBody: (response: Response) => Promise<T>,
  ): Promise<T> {
    let response: Response
    try {
      response = await doFetch(baseUrl + path, init)
    } catch {
      throw new ApiClientError(
        "network",
        "Não foi possível conectar ao servidor do Cidade em Dia. Verifique sua conexão e tente novamente.",
      )
    }

    if (!response.ok) {
      let body: unknown
      try {
        body = await readJson(response)
      } catch {
        body = undefined
      }
      const apiError = isApiErrorBody(body) ? body : null
      const kind: ApiClientErrorKind =
        response.status === 404 ? "not-found" : "http"
      throw new ApiClientError(
        kind,
        apiError?.message ?? defaultHttpMessage(response.status),
        {
          status: response.status,
          code: apiError?.code,
          fields: apiError?.fields,
        },
      )
    }

    try {
      return await readBody(response)
    } catch {
      throw new ApiClientError(
        "invalid-response",
        "O servidor retornou uma resposta em formato inesperado.",
        { status: response.status },
      )
    }
  }

  return {
    get(path) {
      return request(
        path,
        {
          method: "GET",
          headers: { Accept: "application/json" },
        },
        readJson,
      )
    },
    post(path, body) {
      return request(
        path,
        {
          method: "POST",
          headers: {
            Accept: "application/json",
            "Content-Type": "application/json",
          },
          // JSON.stringify omite propriedades `undefined`: campos opcionais
          // ausentes nunca são enviados como `null`.
          body: JSON.stringify(body),
        },
        readJson,
      )
    },
    putForm(path, form) {
      return request(
        path,
        {
          method: "PUT",
          headers: { Accept: "application/json" },
          body: form,
        },
        readJson,
      )
    },
    getBinary(path, accept) {
      return request(
        path,
        {
          method: "GET",
          // `application/json` continua aceito para o corpo dos erros.
          headers: { Accept: `${accept}, application/json` },
        },
        async (response) => ({
          blob: await response.blob(),
          headers: response.headers,
        }),
      )
    },
  }
}

function defaultHttpMessage(status: number): string {
  if (status === 404) return "O recurso solicitado não foi encontrado."
  if (status >= 500) {
    return `O servidor do Cidade em Dia está indisponível no momento (HTTP ${status}). Tente novamente mais tarde.`
  }
  return `O servidor recusou a requisição (HTTP ${status}).`
}
