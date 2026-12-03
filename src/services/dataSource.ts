/**
 * Origem dos dados de solicitações:
 * - `local`: `localStorage` do navegador (comportamento original, padrão);
 * - `api`: API Spring Boot, acessada por `/api`.
 *
 * Definida pela variável de ambiente `VITE_DATA_SOURCE` no momento do
 * `npm run dev` ou do build.
 */
export type DataSource = "local" | "api"

/**
 * Interpreta o valor configurado. Ausente, vazio ou desconhecido resulta em
 * `local`, para que um erro de digitação nunca troque a origem dos dados.
 */
export function resolveDataSource(value: unknown): DataSource {
  return typeof value === "string" && value.trim().toLowerCase() === "api"
    ? "api"
    : "local"
}
