# Daxo (CTI Insights)

Aplicação web para importar planilhas de clientes comerciais, validar os registros, calcular indicadores e consultar os resultados por lote. O repositório reúne três serviços: interface Vue, API Java e serviço analítico Python.

## Camadas

| Pasta | Responsabilidade |
| --- | --- |
| [`frontend/`](frontend/README.md) | Interface, autenticação do usuário, leitura e validação inicial de planilhas e apresentação de dashboards. |
| [`backend/`](backend/README.md) | API Spring, autenticação/autorização, validação autoritativa dos dados e comunicação entre interface e Python. |
| [`analytics-python/`](analytics-python/README.md) | API FastAPI, limpeza, cálculos, geração de insights e persistência de lotes e resultados. |
| `database/` | Esquema PostgreSQL de referência. |
| `dados_teste/` | Planilhas para demonstração e desenvolvimento. |

## Arquitetura

```mermaid
flowchart LR
  U[Pessoa usuária] --> V[Vue 3 / Vercel]
  V -->|HTTP + JWT| J[Spring Boot / Java]
  J -->|valida e encaminha| P[FastAPI / Python]
  J -->|usuários| DB[(Azure Database for PostgreSQL)]
  P -->|lotes, clientes e indicadores| DB
  P -->|resultados e histórico| J
  J -->|resposta da API| V
```

O navegador não se conecta ao banco. A API Java mantém os dados da conta (`Consultor`, tabela `usuarios`) e o Python persiste os dados analíticos dos lotes. Em desenvolvimento, o Java usa H2 em arquivo e Python usa SQLite; PostgreSQL é selecionado por variáveis de ambiente. O ambiente de produção usa Azure Database for PostgreSQL.

## Endereços

Endereços do Daxo publicados na Vercel e no Azure App Service:

| Serviço | Endereço de produção |
| --- | --- |
| Front-end | [daxo-gamma.vercel.app](https://daxo-gamma.vercel.app) |
| Back-end | [cti-api-daxo-dwhmakcac8a0eggd.canadacentral-01.azurewebsites.net](https://cti-api-daxo-dwhmakcac8a0eggd.canadacentral-01.azurewebsites.net) |
| Python / health | [cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/saude](https://cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/saude) |

O health check do back-end está disponível em `/api/health` (por exemplo, `http://localhost:8080/api/health` localmente).

## Executar localmente

Requisitos: Node.js 22.12 ou superior com npm, Java 21, Maven 3.6.3 ou superior e Python 3.11 ou superior (produção: Python 3.12). Abra um terminal por serviço, todos na raiz do repositório. A ordem é: disponibilizar o banco (se usar Azure/PostgreSQL), iniciar Python, iniciar o back-end e iniciar o front-end. Os bancos locais H2/SQLite são criados automaticamente.

### 1. Python

```powershell
cd analytics-python
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn api:app --reload --port 8000
```

Sem `DB_HOST`, o serviço cria `analytics-python/data/cti_insights.db` (SQLite) automaticamente. Para usar PostgreSQL, configure `analytics-python/.env` conforme [`.env.example`](analytics-python/.env.example). Acesse `http://localhost:8000/saude` para verificar o serviço.

### 2. Back-end Java

```powershell
cd backend
mvn spring-boot:run
```

Por padrão, inicia em `http://localhost:8080` e cria o banco H2 local em `backend/data/`. A integração Python aponta para `http://localhost:8000`. Variáveis opcionais incluem `JWT_SECRET`, `CORS_ORIGIN`, `ETL_URL` e `ETL_KEY`; consulte [backend/README.md](backend/README.md).

### 3. Front-end

```powershell
cd frontend
npm install
npm run dev
```

Abra o endereço exibido pelo Vite, normalmente `http://localhost:5173`. Para apontar para outra API Java, defina `VITE_API_URL` no ambiente de build do Vite.

## Fluxo de uma planilha

O front-end lê XLSX/XLS/CSV no navegador, mostra inconsistências e envia ao Java somente as linhas sem erros locais. O Java valida novamente os campos e códigos repetidos, encaminha o lote ao endpoint Python `/etl` e devolve indicadores e rejeições. O Python padroniza, calcula estatísticas e persiste o lote. O dashboard consulta o Java, que recupera o resultado na API Python. A validação do navegador melhora a usabilidade; a validação do servidor é a barreira de confiança, pois qualquer cliente pode enviar requisições próprias.

## Documentação por camada

- [Front-end](frontend/README.md)
- [Back-end](backend/README.md)
- [Ciência de dados / Python](analytics-python/README.md)

## Configuração para Azure PostgreSQL

O perfil padrão local usa H2 no Java e SQLite no Python. Assim, uma conta cadastrada localmente pode não existir na produção. Para usar o Azure, configure o mesmo servidor PostgreSQL nos dois serviços e habilite o perfil `azure` do Java. Veja os comandos e variáveis no [README do back-end](backend/README.md#configuração-e-execução) e no [README Python](analytics-python/README.md#execução-e-configuração). O arquivo `.env` do Python não configura automaticamente o Java.

## Primeiro uso e manutenção

1. Crie uma conta em `/cadastro` e entre em `/login`.
2. Importe uma planilha em `/upload`. Os oito primeiros campos listados no README do front-end são obrigatórios.
3. Consulte `/dashboard`, `/graficos` e `/relatorios` para indicadores, histórico e inconsistências.
4. Para alterar regras da planilha, mantenha `uploadStore.js`, `ClienteDTO`/`ClienteValidacaoService` e `limpeza.py` compatíveis. O contrato entre serviços usa JSON, não o arquivo Excel original.

Os workflows em `.github/workflows/` publicam Java e Python no Azure quando há um push na branch `main`. A Vercel publica a interface desse mesmo repositório. Lotes históricos mantêm as estatísticas e frases gravadas na época; reimporte para calcular com regras novas.
