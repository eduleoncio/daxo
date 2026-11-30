# Front-end — Daxo / CTI Insights

Aplicação Vue que oferece cadastro e login, importação e validação de planilhas, dashboards, gráficos, relatórios e histórico de lotes.

**Produção (Vercel):** [https://daxo-gamma.vercel.app](https://daxo-gamma.vercel.app). O endereço da API Java deve ser configurado na variável de build `VITE_API_URL`; o código usa `http://localhost:8080` como fallback local.

## Stack encontrada no projeto

Vue 3 com Composition API (`<script setup>`), Vite, Pinia, Vue Router, Axios, Tailwind CSS 4, Chart.js e SheetJS (`xlsx`) para ler planilhas no navegador. A versão exata das dependências está em `package.json` e `package-lock.json`.

## Responsabilidades e limites

- Cadastro, login, logout e recuperação/verificação da sessão usando token JWT.
- Leitura de `.xlsx`, `.xls` e `.csv`; reconhecimento de aliases dos cabeçalhos, validação de campos e exibição de erros por linha.
- Envio das linhas sem erros locais para a API Java, que revalida e encaminha o processamento ao Python.
- Dashboards, gráficos, relatórios e seleção do histórico de lotes.
- Gestão de contas administrativa exposta pela API Java; a interface atual não implementa uma tela dedicada de gestão.

O front-end não acessa o banco diretamente. Ele conversa com o back-end via HTTP/Axios. Validar no navegador permite feedback imediato e evita envios evidentemente inválidos, mas não é uma barreira de segurança: clientes podem alterar o JavaScript ou chamar a API diretamente. O servidor precisa validar tudo de novo (*never trust the client*).

## Executar

Requer Node.js 22.12 ou superior e npm. Execute os comandos dentro de `frontend/`.

```bash
npm install
npm run dev
```

Build de produção: `npm run build`; pré-visualização: `npm run preview`. Configure `VITE_API_URL` para a URL base da API Java antes do build. A configuração Vercel em `vercel.json` redireciona rotas do SPA para `index.html`.

## Arquitetura

```mermaid
flowchart LR
  View[Views e componentes] --> Store[Pinia stores]
  Store --> Service[services/api.js / Axios]
  Service --> API[API Spring Boot]
  API --> Python[FastAPI]
```

As views cuidam da apresentação e interação; stores concentram estado e ações reutilizáveis; `services/api.js` configura o transporte HTTP, token Bearer e tratamento de sessão expirada. Componentes compartilhados evitam duplicar elementos visuais. O banco é responsabilidade exclusiva dos serviços de servidor.

## Estrutura de `src/`

```text
src/
├── assets/       imagens e recursos visuais
├── components/   AppHeader, AppLayout, Sidebar, BaseChart, PdfReportButton
├── router/       rotas públicas e protegidas
├── services/     cliente Axios e geração/ impressão de relatório PDF
├── stores/       authStore (sessão) e uploadStore (planilha, lote e indicadores)
├── views/        Home, Login, Register, Upload, Dashboard, Gráficos e Relatórios
├── App.vue       raiz da aplicação
├── main.js       inicialização de Vue, Pinia, router e estilos
└── style.css     estilos globais e utilitários
```

### Mapa de arquivos por domínio

| Domínio | Arquivos principais |
| --- | --- |
| Inicialização e navegação | `src/main.js`, `src/App.vue`, `src/router/index.js` |
| Autenticação | `src/views/LoginView.vue`, `src/views/RegisterView.vue`, `src/stores/authStore.js` |
| Planilhas e validação | `src/views/UploadView.vue`, `src/stores/uploadStore.js` |
| Indicadores e gráficos | `src/views/DashboardView.vue`, `src/views/GraficosView.vue`, `src/components/BaseChart.vue` |
| Relatórios | `src/views/RelatoriosView.vue`, `src/components/PdfReportButton.vue`, `src/services/pdfReport.js` |
| HTTP | `src/services/api.js` |
| Navegação visual | `src/components/AppLayout.vue`, `AppHeader.vue`, `Sidebar.vue` |

O `uploadStore` contém regras da validação de arquivo, normalização e duplicidade; alterações no formato dos dados devem ser compatibilizadas com os DTOs do back-end.

### Configurar a API

Para desenvolvimento, o fallback já aponta para `http://localhost:8080`. Para outro ambiente, crie `frontend/.env.local` (não versionado) com:

```dotenv
VITE_API_URL=https://cti-api-daxo-dwhmakcac8a0eggd.canadacentral-01.azurewebsites.net
```

Reinicie o Vite após alterar o ambiente. Na Vercel, configure `VITE_API_URL` nas variáveis do projeto e faça um novo deploy: o Vite incorpora esse valor no build. A API Java precisa permitir a origem do front-end em `CORS_ORIGIN`.

### Contrato da planilha e sessão

Colunas obrigatórias: `codigo_cliente`, `nome_cliente`, `consultor`, `segmento`, `nivel_cliente`, `faturamento_anual`, `servicos_contratados`, `data_contratacao`. `cidade` e `uf` são opcionais. A store também reconhece aliases dos cabeçalhos. Serviços são separados por `;`, datas são convertidas para ISO antes do envio e faturamento deve ser positivo. A primeira aba é lida; linhas com erros locais ficam de fora do envio.

A validação verifica campos vazios, tamanhos, padrão do código, nível A/B/C, faturamento, datas, UF e duplicidades. A coluna opcional `email` é validada no navegador, mas não faz parte do DTO analítico enviado. O estado da sessão fica no Pinia e em `localStorage` (`cti_token`, `cti_usuario`). O router protege a navegação e a API valida o token em cada requisição. Um retorno 401 limpa a sessão salva.

Gestão administrativa de contas: a API oferece CRUD em `/consultores` para `ADMIN`; não há view ou rota administrativa nessa versão. Não há aprovação/bloqueio de cadastros implementado. O cadastro comum cria perfil `USER`.
