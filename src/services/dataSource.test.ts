import { describe, expect, it, vi } from "vitest"
import { resolveDataSource } from "./dataSource"
import {
  createRequestServiceForSource,
  type StorageLike,
} from "./requestService"
import type { FetchLike } from "./apiClient"

function createFakeStorage(): StorageLike & { reads: number } {
  const store = new Map<string, string>()
  const storage = {
    reads: 0,
    getItem(key: string) {
      storage.reads += 1
      return store.get(key) ?? null
    },
    setItem(key: string, value: string) {
      store.set(key, value)
    },
  }
  return storage
}

describe("resolveDataSource", () => {
  it("usa local por padrão quando a variável está ausente ou vazia", () => {
    expect(resolveDataSource(undefined)).toBe("local")
    expect(resolveDataSource("")).toBe("local")
    expect(resolveDataSource("local")).toBe("local")
  })

  it("reconhece api, ignorando espaços e maiúsculas", () => {
    expect(resolveDataSource("api")).toBe("api")
    expect(resolveDataSource(" API ")).toBe("api")
  })

  it("valor desconhecido nunca troca a origem dos dados", () => {
    expect(resolveDataSource("apii")).toBe("local")
    expect(resolveDataSource("remote")).toBe("local")
    expect(resolveDataSource(true)).toBe("local")
  })
})

describe("createRequestServiceForSource", () => {
  it("modo local usa o armazenamento do navegador e não chama a API", async () => {
    const storage = createFakeStorage()
    const fetch = vi.fn<FetchLike>()
    const service = createRequestServiceForSource("local", { storage, fetch })

    const all = await service.getAll()

    expect(all).toHaveLength(100)
    expect(storage.reads).toBeGreaterThan(0)
    expect(fetch).not.toHaveBeenCalled()
  })

  it("modo api usa a API e não toca o armazenamento do navegador", async () => {
    const storage = createFakeStorage()
    const fetch = vi.fn<FetchLike>(
      async () => new Response("[]", { status: 200 }),
    )
    const service = createRequestServiceForSource("api", { storage, fetch })

    await service.initialize()
    const all = await service.getAll()

    expect(all).toEqual([])
    expect(fetch).toHaveBeenCalledWith(
      "/api/admin/solicitacoes",
      expect.anything(),
    )
    expect(storage.reads).toBe(0)
  })
})
