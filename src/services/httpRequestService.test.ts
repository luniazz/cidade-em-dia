import { describe, expect, it } from "vitest"
import { createApiClient, type FetchLike } from "./apiClient"
import { createHttpRequestService } from "./httpRequestService"
import { RequestServiceError } from "./requestServiceContract"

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
  const service = createHttpRequestService({
    client: createApiClient({ fetch }),
  })
  return { service, calls }
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  })
}

/** Formato exato do DTO público do backend: sem name/email, sem campos null. */
const publicRequest = {
  id: "HGV-2026-00126",
  protocol: "HGV-2026-00126",
  categoryId: "sinalizacao",
  address: "Rua Teste, 10",
  description: "Placa caída na esquina.",
  date: "2026-12-02",
  status: "recebida",
  timeline: [{ status: "recebida", occurredAt: "2026-12-02T22:47:18.760Z" }],
}

const adminRequest = { ...publicRequest, name: "Ana", email: "ana@example.com" }

const analytics = {
  kpis: {
    aguardandoAtendimento: 19,
    emAtendimento: 60,
    resolvidasNoMes: 3,
    totalSolicitacoes: 100,
  },
  categoryData: [
    { name: "Buracos em vias", value: 32 },
    { name: "Iluminação pública", value: 27 },
    { name: "Descarte irregular de resíduos", value: 18 },
    { name: "Poda de árvores", value: 13 },
    { name: "Sinalização", value: 10 },
  ],
  weeklySeries: ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"].map(
    (day) => ({
      day,
      registradas: 1,
      resolvidas: 0,
    }),
  ),
}

async function captureError(
  promise: Promise<unknown>,
): Promise<RequestServiceError> {
  try {
    await promise
  } catch (error) {
    expect(error).toBeInstanceOf(RequestServiceError)
    return error as RequestServiceError
  }
  throw new Error("Era esperado um erro.")
}

describe("rotas e respostas de sucesso", () => {
  it("initialize não chama a API", async () => {
    const { service, calls } = setup()
    await service.initialize()
    expect(calls).toHaveLength(0)
  })

  it("getAll usa a rota administrativa e devolve a lista validada", async () => {
    const { service, calls } = setup(json([adminRequest]))
    await expect(service.getAll()).resolves.toEqual([adminRequest])
    expect(calls[0].url).toBe("/api/admin/solicitacoes")
  })

  it("getByProtocol usa a rota pública e funciona sem nome e e-mail", async () => {
    const { service, calls } = setup(json(publicRequest))
    const found = await service.getByProtocol("  HGV-2026-00126 ")

    expect(calls[0].url).toBe("/api/solicitacoes/HGV-2026-00126")
    expect(found).toEqual(publicRequest)
    expect(found?.name).toBeUndefined()
    expect(found?.email).toBeUndefined()
  })

  it("getByProtocol codifica a entrada do usuário na URL", async () => {
    const { service, calls } = setup(json({}, 404))
    await service.getByProtocol("HGV/2026?x")
    expect(calls[0].url).toBe("/api/solicitacoes/HGV%2F2026%3Fx")
  })

  it("getAdminByProtocol usa a rota administrativa e inclui contato", async () => {
    const { service, calls } = setup(json(adminRequest))
    const found = await service.getAdminByProtocol("HGV-2026-00126")

    expect(calls[0].url).toBe("/api/admin/solicitacoes/HGV-2026-00126")
    expect(found?.name).toBe("Ana")
  })

  it("create envia o payload do formulário sem campos ausentes", async () => {
    const { service, calls } = setup(json(publicRequest, 201))
    const created = await service.create({
      categoryId: "sinalizacao",
      address: "Rua Teste, 10",
      description: "Placa caída na esquina.",
      reference: undefined,
      name: undefined,
      email: undefined,
    })

    expect(calls[0].url).toBe("/api/solicitacoes")
    expect(calls[0].init?.method).toBe("POST")
    expect(JSON.parse(calls[0].init?.body as string)).toEqual({
      categoryId: "sinalizacao",
      address: "Rua Teste, 10",
      description: "Placa caída na esquina.",
    })
    expect(created.protocol).toBe("HGV-2026-00126")
    expect(created.id).toBe("HGV-2026-00126")
  })

  it("updateStatus registra o evento na rota administrativa", async () => {
    const updated = {
      ...adminRequest,
      status: "analise",
      timeline: [
        ...adminRequest.timeline,
        {
          status: "analise",
          occurredAt: "2026-12-03T10:00:00.000Z",
          note: "Vistoria.",
        },
      ],
    }
    const { service, calls } = setup(json(updated))

    const result = await service.updateStatus("HGV-2026-00126", {
      status: "analise",
      note: "Vistoria.",
    })

    expect(calls[0].url).toBe(
      "/api/admin/solicitacoes/HGV-2026-00126/historico",
    )
    expect(JSON.parse(calls[0].init?.body as string)).toEqual({
      status: "analise",
      note: "Vistoria.",
    })
    expect(result.timeline).toHaveLength(2)
    expect(result.status).toBe("analise")
  })

  it("getAnalytics usa o endpoint público de indicadores", async () => {
    const { service, calls } = setup(json(analytics))
    await expect(service.getAnalytics()).resolves.toEqual(analytics)
    expect(calls[0].url).toBe("/api/indicadores")
  })
})

describe("recurso não encontrado (404)", () => {
  it("consultas por protocolo devolvem null", async () => {
    const notFound = () =>
      json(
        { code: "not-found", message: "Solicitação não foi encontrada." },
        404,
      )
    const { service } = setup(notFound(), notFound())

    await expect(service.getByProtocol("HGV-2026-00999")).resolves.toBeNull()
    await expect(
      service.getAdminByProtocol("HGV-2026-00999"),
    ).resolves.toBeNull()
  })

  it("protocolo vazio devolve null sem chamar a API", async () => {
    const { service, calls } = setup()
    await expect(service.getByProtocol("   ")).resolves.toBeNull()
    expect(calls).toHaveLength(0)
  })

  it("atualizar uma solicitação inexistente é erro not-found", async () => {
    const { service } = setup(
      json(
        { code: "not-found", message: "Solicitação não foi encontrada." },
        404,
      ),
    )
    const error = await captureError(
      service.updateStatus("HGV-2026-00999", { status: "analise" }),
    )
    expect(error.code).toBe("not-found")
    expect(error.message).toBe("Solicitação não foi encontrada.")
  })
})

describe("erros HTTP e de rede", () => {
  it("falha de conexão vira network-error", async () => {
    const { service } = setup(new TypeError("Failed to fetch"))
    const error = await captureError(service.getAll())
    expect(error.code).toBe("network-error")
    expect(error.message).toContain("Não foi possível conectar")
  })

  it("falha de conexão na consulta pública não é confundida com 404", async () => {
    const { service } = setup(new TypeError("Failed to fetch"))
    const error = await captureError(service.getByProtocol("HGV-2026-00001"))
    expect(error.code).toBe("network-error")
  })

  it("erro 500 vira http-error com a mensagem da API", async () => {
    const { service } = setup(
      json(
        {
          code: "internal-error",
          message: "Não foi possível concluir a operação agora.",
        },
        500,
      ),
    )
    const error = await captureError(service.getAnalytics())
    expect(error.code).toBe("http-error")
    expect(error.message).toBe("Não foi possível concluir a operação agora.")
  })

  it("servidor indisponível sem corpo JSON vira http-error com mensagem padrão", async () => {
    const { service } = setup(new Response("", { status: 503 }))
    const error = await captureError(service.getAll())
    expect(error.code).toBe("http-error")
    expect(error.message).toContain("HTTP 503")
  })

  it("400 de validação junta as mensagens dos campos", async () => {
    const { service } = setup(
      json(
        {
          code: "validation-failed",
          message: "Verifique os dados informados.",
          fields: {
            address: "Informe o endereço.",
            description: "Descreva o problema.",
          },
        },
        400,
      ),
    )
    const error = await captureError(
      service.create({
        categoryId: "sinalizacao",
        address: "",
        description: "",
      }),
    )
    expect(error.code).toBe("validation-failed")
    expect(error.message).toBe("Informe o endereço. Descreva o problema.")
  })

  it("409 de sequência esgotada preserva o código protocol-exhausted", async () => {
    const { service } = setup(
      json({ code: "protocol-exhausted", message: "Limite atingido." }, 409),
    )
    const error = await captureError(
      service.create({
        categoryId: "sinalizacao",
        address: "Rua A, 1",
        description: "Descrição válida.",
      }),
    )
    expect(error.code).toBe("protocol-exhausted")
  })
})

describe("validação do payload retornado", () => {
  it("rejeita campo opcional enviado como null", async () => {
    const { service } = setup(json({ ...publicRequest, reference: null }))
    const error = await captureError(service.getByProtocol("HGV-2026-00126"))
    expect(error.code).toBe("invalid-response")
  })

  it("rejeita categoria ou status fora do catálogo", async () => {
    const { service } = setup(
      json({ ...publicRequest, categoryId: "calcada-danificada" }),
      json({
        ...publicRequest,
        status: "cancelada",
        timeline: [
          { status: "cancelada", occurredAt: "2026-12-02T22:47:18.760Z" },
        ],
      }),
    )
    expect(
      (await captureError(service.getByProtocol("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
    expect(
      (await captureError(service.getByProtocol("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
  })

  it("rejeita timeline fora de ordem ou que não termina no status atual", async () => {
    const { service } = setup(
      json({
        ...publicRequest,
        status: "analise",
        timeline: [
          { status: "recebida", occurredAt: "2026-12-03T00:00:00.000Z" },
          { status: "analise", occurredAt: "2026-12-02T00:00:00.000Z" },
        ],
      }),
      json({ ...publicRequest, status: "analise" }),
    )
    expect(
      (await captureError(service.getByProtocol("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
    expect(
      (await captureError(service.getByProtocol("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
  })

  it("rejeita instante com mais de três casas decimais e protocolo malformado", async () => {
    const { service } = setup(
      json({
        ...publicRequest,
        timeline: [
          { status: "recebida", occurredAt: "2026-12-02T22:47:18.760123Z" },
        ],
      }),
      json({ ...publicRequest, protocol: "HGV-26-1" }),
    )
    expect(
      (await captureError(service.getByProtocol("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
    expect(
      (await captureError(service.getByProtocol("HGV-2026-00126"))).code,
    ).toBe("invalid-response")
  })

  it("rejeita lista administrativa que não é um array ou contém item inválido", async () => {
    const { service } = setup(
      json({ items: [] }),
      json([adminRequest, { ...adminRequest, timeline: [] }]),
    )
    expect((await captureError(service.getAll())).code).toBe("invalid-response")
    expect((await captureError(service.getAll())).code).toBe("invalid-response")
  })

  it("rejeita indicadores incompletos", async () => {
    const { service } = setup(
      json({ ...analytics, weeklySeries: analytics.weeklySeries.slice(1) }),
      json({
        ...analytics,
        kpis: { ...analytics.kpis, totalSolicitacoes: "100" },
      }),
    )
    expect((await captureError(service.getAnalytics())).code).toBe(
      "invalid-response",
    )
    expect((await captureError(service.getAnalytics())).code).toBe(
      "invalid-response",
    )
  })
})
