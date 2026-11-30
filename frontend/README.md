# Front-end — Daxo / CTI Insights

Aplicação Vue que oferece cadastro e login, importação e validação de planilhas, dashboards, gráficos, relatórios e histórico de lotes.

**Produção informada nos exemplos da atividade:** [https://daxo-gamma.vercel.app](https://daxo-gamma.vercel.app). O endereço da API Java deve ser configurado na variável de build `VITE_API_URL`; o código usa `http://localhost:8080` como fallback local.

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
