import { afterEach, describe, expect, it, vi } from "vitest"
import { ApiClientError, createApiClient, type FetchLike } from "./apiClient"

interface RecordedCall {
  url: string
  init?: RequestInit
}

function fakeFetch(...responses: Array<Response | Error>) {
  const calls: RecordedCall[] = []
  const fetch: FetchLike = async (url, init) => {
    calls.push({ url, init })
    const next = responses.shift()
    if (!next) throw new Error("Nenhuma resposta configurada no teste.")
    if (next instanceof Error) throw next
    return next
  }
  return { fetch, calls }
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  })
}

async function captureError(
  promise: Promise<unknown>,
): Promise<ApiClientError> {
  try {
    await promise
  } catch (error) {
    expect(error).toBeInstanceOf(ApiClientError)
    return error as ApiClientError
  }
  throw new Error("Era esperado um erro.")
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe("createApiClient — sucesso", () => {
  it("GET monta a URL, pede JSON e devolve o corpo interpretado", async () => {
    const { fetch, calls } = fakeFetch(json({ ok: true }))
    const client = createApiClient({ fetch, baseUrl: "http://api.teste" })

    await expect(client.get("/api/indicadores")).resolves.toEqual({ ok: true })
    expect(calls[0].url).toBe("http://api.teste/api/indicadores")
    expect(calls[0].init?.method).toBe("GET")
    expect(calls[0].init?.headers).toMatchObject({ Accept: "application/json" })
  })

  it("POST envia JSON e omite campos indefinidos em vez de enviar null", async () => {
    const { fetch, calls } = fakeFetch(json({ criado: true }, 201))
    const client = createApiClient({ fetch })

    await client.post("/api/solicitacoes", {
      address: "Rua A, 1",
      reference: undefined,
    })

    expect(calls[0].url).toBe("/api/solicitacoes")
    expect(calls[0].init?.method).toBe("POST")
    expect(calls[0].init?.headers).toMatchObject({
      "Content-Type": "application/json",
    })
    expect(calls[0].init?.body).toBe('{"address":"Rua A, 1"}')
  })

  it("resposta 2xx sem corpo resulta em undefined", async () => {
    const { fetch } = fakeFetch(new Response(null, { status: 204 }))
    await expect(createApiClient({ fetch }).get("/x")).resolves.toBeUndefined()
  })

  it("usa o fetch global somente no momento da chamada", async () => {
    const globalFetch = vi.fn(async () => json([]))
    const client = createApiClient()
    vi.stubGlobal("fetch", globalFetch)

    await client.get("/api/admin/solicitacoes")
    expect(globalFetch).toHaveBeenCalledOnce()
  })
})

describe("createApiClient — falhas", () => {
  it("404 vira not-found com o código e a mensagem da API", async () => {
    const { fetch } = fakeFetch(
      json(
        { code: "not-found", message: "Solicitação não foi encontrada." },
        404,
      ),
    )
    const error = await captureError(createApiClient({ fetch }).get("/x"))

    expect(error.kind).toBe("not-found")
    expect(error.status).toBe(404)
    expect(error.code).toBe("not-found")
    expect(error.message).toBe("Solicitação não foi encontrada.")
  })

  it("400 com erros por campo vira http e preserva os campos", async () => {
    const { fetch } = fakeFetch(
      json(
        {
          code: "validation-failed",
          message: "Verifique os dados informados.",
          fields: { address: "Informe o endereço." },
        },
        400,
      ),
    )
    const error = await captureError(createApiClient({ fetch }).post("/x", {}))

    expect(error.kind).toBe("http")
    expect(error.status).toBe(400)
    expect(error.code).toBe("validation-failed")
    expect(error.fields).toEqual({ address: "Informe o endereço." })
  })

  it("erro HTTP sem corpo JSON usa mensagem padrão em pt-BR", async () => {
    const { fetch } = fakeFetch(
      new Response("<html>Bad Gateway</html>", { status: 502 }),
    )
    const error = await captureError(createApiClient({ fetch }).get("/x"))

    expect(error.kind).toBe("http")
    expect(error.status).toBe(502)
    expect(error.code).toBeUndefined()
    expect(error.message).toContain("indisponível")
    expect(error.message).toContain("HTTP 502")
  })

  it("falha de conexão vira network, sem status", async () => {
    const { fetch } = fakeFetch(new TypeError("Failed to fetch"))
    const error = await captureError(createApiClient({ fetch }).get("/x"))

    expect(error.kind).toBe("network")
    expect(error.status).toBeUndefined()
    expect(error.message).toContain("Não foi possível conectar")
  })

  it("resposta 2xx com corpo que não é JSON vira invalid-response", async () => {
    const { fetch } = fakeFetch(new Response("não é json", { status: 200 }))
    const error = await captureError(createApiClient({ fetch }).get("/x"))

    expect(error.kind).toBe("invalid-response")
  })
})

describe("createApiClient — multipart e binário", () => {
  it("putForm envia o FormData sem definir Content-Type e interpreta o JSON", async () => {
    const { fetch, calls } = fakeFetch(json({ fileName: "a.png" }, 201))
    const form = new FormData()
    form.append("file", new Blob(["x"], { type: "image/png" }), "a.png")

    await expect(
      createApiClient({ fetch }).putForm("/api/x/anexo", form),
    ).resolves.toEqual({ fileName: "a.png" })
    expect(calls[0].init?.method).toBe("PUT")
    expect(calls[0].init?.body).toBe(form)
    expect(calls[0].init?.headers).toEqual({ Accept: "application/json" })
  })

  it("getBinary devolve o Blob e os cabeçalhos da resposta", async () => {
    const { fetch, calls } = fakeFetch(
      new Response(new Uint8Array([1, 2, 3]), {
        status: 200,
        headers: { "Content-Type": "image/png", "Last-Modified": "agora" },
      }),
    )
    const result = await createApiClient({ fetch }).getBinary(
      "/api/x/anexo",
      "image/png",
    )

    expect(calls[0].init?.headers).toEqual({
      Accept: "image/png, application/json",
    })
    expect(result.blob.type).toBe("image/png")
    expect(result.blob.size).toBe(3)
    expect(result.headers.get("Last-Modified")).toBe("agora")
  })

  it("getBinary interpreta o corpo JSON dos erros", async () => {
    const { fetch } = fakeFetch(
      json({ code: "attachment-not-found", message: "Sem foto." }, 404),
    )
    const error = await captureError(
      createApiClient({ fetch }).getBinary("/x", "image/png"),
    )
    expect(error.kind).toBe("not-found")
    expect(error.code).toBe("attachment-not-found")
  })
})
