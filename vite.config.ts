import { defineConfig } from "vite"
import react from "@vitejs/plugin-react"
import tailwindcss from "@tailwindcss/vite"

// Em desenvolvimento, chamadas a /api são encaminhadas ao backend Spring Boot.
// O navegador continua falando só com a origem do Vite (sem CORS), inclusive
// quando a aplicação é acessada pela rede local.
const apiProxy = {
  "/api": "http://localhost:8080",
}

// Vite config — https://vitejs.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    host: true,
    port: 8443,
    strictPort: true,
    proxy: apiProxy,
  },
  preview: {
    host: true,
    port: 8443,
    strictPort: true,
    proxy: apiProxy,
  },
})
