/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Origem dos dados de solicitações: `local` (padrão) ou `api`. */
  readonly VITE_DATA_SOURCE?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
