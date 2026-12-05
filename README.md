# Cidade em Dia

## Sobre o projeto

O Cidade em Dia é uma aplicação web para registrar e acompanhar problemas de zeladoria urbana, como buracos em vias, postes apagados, descarte irregular de lixo, poda de árvores e sinalização.

O cidadão relata o problema, recebe um protocolo e acompanha o andamento da solicitação. A equipe de atendimento conta com uma área própria para consultar as solicitações, atualizar o status e acompanhar os indicadores.

> Este é um projeto acadêmico e não representa o portal oficial de nenhuma prefeitura.

## Principais funcionalidades

**Para o cidadão**

- Registro de solicitações, com foto opcional e possibilidade de registro anônimo
- Protocolo gerado automaticamente para acompanhar a solicitação
- Consulta do status e do histórico de atualizações
- Indicadores públicos na página inicial
- Modo claro e modo escuro

**Para a equipe de atendimento**

- Área administrativa com indicadores e gráficos
- Lista de solicitações com filtros por categoria e status
- Detalhes completos de cada solicitação
- Atualização de status com observações

## Tecnologias utilizadas

- **Frontend:** React, TypeScript, Vite, Tailwind CSS e React Router
- **Backend:** Java 21, Spring Boot e banco de dados H2
- **Testes e qualidade:** Vitest, Oxlint e JUnit

## Estrutura resumida do projeto

```text
src/       Aplicação web (telas, componentes e serviços)
backend/   API em Spring Boot
java/      Demonstração do fluxo principal em Java, executada no terminal
```

## Pré-requisitos e instalação

Você vai precisar de:

- Git
- Node.js 24 (o npm já vem junto)
- Java 21 (JDK), apenas para executar com a API

Clone o repositório e instale as dependências:

```bash
git clone https://github.com/luniazz/cidade-em-dia.git
cd cidade-em-dia
npm ci
```

## Execução no modo local

Neste modo, a aplicação funciona sozinha, sem backend. Os dados ficam salvos no próprio navegador.

```bash
npm run dev
```

Acesse `http://localhost:8443`.

## Execução integrada com a API

Neste modo, os dados ficam salvos no backend. Abra dois terminais na pasta do projeto.

**1. Inicie a API** (terminal 1)

Windows (PowerShell):

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Linux:

```bash
cd backend
./mvnw spring-boot:run
```

Na primeira execução, as dependências são baixadas automaticamente. A API fica disponível em `http://localhost:8080` quando aparece a mensagem `Started CidadeEmDiaApiApplication`.

**2. Inicie a aplicação web** (terminal 2)

Windows (PowerShell):

```powershell
$env:VITE_DATA_SOURCE = "api"
npm run dev
```

Linux:

```bash
VITE_DATA_SOURCE=api npm run dev
```

Acesse `http://localhost:8443`.

## Credenciais de demonstração

O login é opcional para registrar e acompanhar solicitações. Ele só é necessário para acessar o perfil e a área de atendimento.

| Perfil | E-mail | Senha |
| --- | --- | --- |
| Cidadão | `cidadao@cidadeemdia.com.br` | `cidadao123` |
| Atendente | `admin@cidadeemdia.gov.br` | `admin123` |

## Armazenamento dos dados

Nos dois modos, a aplicação já começa com 100 solicitações de exemplo.

- **Modo local:** as solicitações e as fotos ficam salvas no navegador. Os dados valem apenas para aquele navegador.
- **Modo com API:** as solicitações são armazenadas no banco de dados H2 e as fotos são armazenadas no servidor, na pasta `backend/data/anexos/`. Os dados ficam na pasta `backend/data/` e continuam disponíveis depois que o backend é reiniciado.

As fotos são opcionais, com uma por solicitação, nos formatos JPEG, PNG ou WebP e com até 5 MiB.

## Execução dos testes

Aplicação web:

```bash
npm test
```

API, no Windows (PowerShell):

```powershell
cd backend
.\mvnw.cmd test
```

API, no Linux:

```bash
cd backend
./mvnw test
```

## Limitações atuais

- O login usa contas de demonstração e é verificado no próprio navegador, inclusive no modo com API.
- A API ainda não exige autenticação.
- No modo local, os dados não são compartilhados entre navegadores ou dispositivos.

