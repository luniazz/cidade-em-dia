import { describe, expect, it } from "vitest"
import { createApiClient, type FetchLike } from "./apiClient"
import { AttachmentServiceError } from "./attachmentServiceContract"
import { createHttpAttachmentService } from "./httpAttachmentService"

interface RecordedCall {
  url: string
  init?: RequestInit
}

function setup(...responses: Array<Response | Error>) {
  const calls: RecordedCall[] = []
  const fetch: FetchLike = async (url, init) => {
    calls.push({ url, init })
    const next = responses.shift()
    if (!next) throw new Error("Nenhuma resposta configurada no teste.")
    if (next instanceof Error) throw next
    return next
  }
  const service = createHttpAttachmentService({
    client: createApiClient({ fetch }),
    now: () => new Date("2026-12-04T12:00:00.000Z"),
  })
  return { service, calls }
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  })
}

const PNG_BYTES = new Uint8Array([
  0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
])

function pngFile(name = "foto.png"): File {
  return new File([PNG_BYTES], name, { type: "image/png" })
}

function imageResponse(
  headers: Record<string, string> = {},
  type = "image/png",
): Response {
  return new Response(PNG_BYTES, {
    status: 200,
    headers: {
      "Content-Type": type,
      "Content-Disposition": "inline; filename*=UTF-8''cal%C3%A7ada.png",
      "Last-Modified": "Fri, 04 Dec 2026 11:30:15 GMT",
      ...headers,
    },
  })
}

async function captureError(
  promise: Promise<unknown>,
): Promise<AttachmentServiceError> {
  try {
    await promise
  } catch (error) {
    expect(error).toBeInstanceOf(AttachmentServiceError)
    return error as AttachmentServiceError
  }
  throw new Error("Era esperado um erro.")
}

describe("envio da foto (save)", () => {
  it("envia multipart por PUT na rota do protocolo e devolve o registro", async () => {
    const { service, calls } = setup(
      json({ fileName: "foto.png", contentType: "image/png", size: 8 }, 201),
    )
    const file = pngFile()

    const record = await service.save("HGV-2026-00126", file)

    expect(calls[0].url).toBe("/api/solicitacoes/HGV-2026-00126/anexo")
    expect(calls[0].init?.method).toBe("PUT")
    const body = calls[0].init?.body
    expect(body).toBeInstanceOf(FormData)
    const sent = (body as FormData).get("file")
    expect(sent).toBeInstanceOf(File)
    expect((sent as File).name).toBe("foto.png")
    // O Content-Type (com boundary) fica a cargo do fetch.
    expect(calls[0].init?.headers).not.toHaveProperty("Content-Type")

    expect(record).toEqual({
      requestId: "HGV-2026-00126",
      blob: file,
      fileName: "foto.png",
      createdAt: "2026-12-04T12:00:00.000Z",
    })
  })

  it("arquivo inválido é recusado antes de chamar a API", async () => {
    const { service, calls } = setup()
    const gif = new File([PNG_BYTES], "a.gif", { type: "image/gif" })
    const error = await captureError(service.save("HGV-2026-00126", gif))
    expect(error.code).toBe("invalid-file")
    expect(calls).toHaveLength(0)
  })

  it("400 do servidor vira invalid-file com a mensagem do campo", async () => {
    const { service } = setup(
      json(
        {
          code: "validation-failed",
          message: "Verifique os dados informados.",
          fields: {
            file: "O conteúdo do arquivo não corresponde a uma imagem JPG, PNG ou WebP.",
          },
        },
        400,
      ),
    )
    const error = await captureError(service.save("HGV-2026-00126", pngFile()))
    expect(error.code).toBe("invalid-file")
    expect(error.message).toContain("não corresponde")
  })

  it("413 do servidor vira invalid-file", async () => {
    const { service } = setup(
      json(
        {
          code: "file-too-large",
          message: "A imagem deve ter no máximo 5 MB.",
        },
        413,
      ),
    )
    const error = await captureError(service.save("HGV-2026-00126", pngFile()))
    expect(error.code).toBe("invalid-file")
    expect(error.message).toBe("A imagem deve ter no máximo 5 MB.")
  })

  it("409 (foto já existente) vira http-error com a mensagem da API", async () => {
    const { service } = setup(
      json(
        {
          code: "attachment-already-exists",
          message: "Esta solicitação já possui uma foto.",
        },
        409,
      ),
    )
    const error = await captureError(service.save("HGV-2026-00126", pngFile()))
    expect(error.code).toBe("http-error")
    expect(error.message).toBe("Esta solicitação já possui uma foto.")
  })

  it("solicitação inexistente vira not-found", async () => {
    const { service } = setup(
      json({ code: "not-found", message: "Solicitação não encontrada." }, 404),
    )
    const error = await captureError(service.save("HGV-2026-09999", pngFile()))
    expect(error.code).toBe("not-found")
  })

  it("falha de conexão vira network-error", async () => {
    const { service } = setup(new TypeError("Failed to fetch"))
    const error = await captureError(service.save("HGV-2026-00126", pngFile()))
    expect(error.code).toBe("network-error")
  })

  it("erro 500 vira http-error", async () => {
    const { service } = setup(new Response("", { status: 500 }))
    const error = await captureError(service.save("HGV-2026-00126", pngFile()))
    expect(error.code).toBe("http-error")
    expect(error.message).toContain("HTTP 500")
  })

  it("resposta de envio em formato inesperado vira invalid-response", async () => {
    const { service } = setup(json({ ok: true }, 201))
    const error = await captureError(service.save("HGV-2026-00126", pngFile()))
    expect(error.code).toBe("invalid-response")
  })
})

describe("recuperação da foto (getByRequestId)", () => {
  it("devolve o Blob com tipo, tamanho, nome e instante de gravação", async () => {
    const { service, calls } = setup(imageResponse())

    const record = await service.getByRequestId("HGV-2026-00126")

    expect(calls[0].url).toBe("/api/solicitacoes/HGV-2026-00126/anexo")
    expect(calls[0].init?.method).toBe("GET")
    expect(calls[0].init?.headers).toMatchObject({
      Accept: "image/jpeg, image/png, image/webp, application/json",
    })
    expect(record?.requestId).toBe("HGV-2026-00126")
    expect(record?.blob.type).toBe("image/png")
    expect(record?.blob.size).toBe(PNG_BYTES.length)
    expect(new Uint8Array(await record!.blob.arrayBuffer())).toEqual(PNG_BYTES)
    expect(record?.fileName).toBe("calçada.png")
    expect(record?.createdAt).toBe("2026-12-04T11:30:15.000Z")
  })

  it("aceita o nome na forma simples entre aspas", async () => {
    const { service } = setup(
      imageResponse({ "Content-Disposition": 'inline; filename="foto.png"' }),
    )
    const record = await service.getByRequestId("HGV-2026-00126")
    expect(record?.fileName).toBe("foto.png")
  })

  it("404 significa solicitação sem foto: devolve null", async () => {
    const { service } = setup(
      json(
        {
          code: "attachment-not-found",
          message: "Esta solicitação não possui foto.",
        },
        404,
      ),
    )
    await expect(service.getByRequestId("HGV-2026-00126")).resolves.toBeNull()
  })

  it("falha de conexão vira network-error, sem ser confundida com ausência", async () => {
    const { service } = setup(new TypeError("Failed to fetch"))
    const error = await captureError(service.getByRequestId("HGV-2026-00126"))
    expect(error.code).toBe("network-error")
    expect(error.message).toBe(
      "Não foi possível consultar a foto da solicitação no servidor.",
    )
  })

  it("erro HTTP vira http-error", async () => {
    const { service } = setup(
      json({ code: "internal-error", message: "Falha." }, 500),
    )
    const error = await captureError(service.getByRequestId("HGV-2026-00126"))
    expect(error.code).toBe("http-error")
  })

  it("conteúdo com tipo não permitido ou sem Last-Modified é invalid-response", async () => {
    const { service } = setup(
      imageResponse({}, "text/html"),
      imageResponse({ "Last-Modified": "" }),
    )
    expect(
      (await captureError(service.getByRequestId("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
    expect(
      (await captureError(service.getByRequestId("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
  })
})

describe("operações sem rota na API", () => {
  it("initialize não chama a API", async () => {
    const { service, calls } = setup()
    await service.initialize()
    expect(calls).toHaveLength(0)
  })

  it("deleteByRequestId não é suportado no modo API", async () => {
    const { service, calls } = setup()
    const error = await captureError(
      service.deleteByRequestId("HGV-2026-00126"),
    )
    expect(error.code).toBe("not-supported")
    expect(calls).toHaveLength(0)
  })
})
