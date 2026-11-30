# Back-end — CTI Insights

API REST que autentica usuários, valida os dados recebidos do navegador e coordena a integração com o serviço analítico Python.

**Produção (Azure):** [https://cti-api-daxo-dwhmakcac8a0eggd.canadacentral-01.azurewebsites.net](https://cti-api-daxo-dwhmakcac8a0eggd.canadacentral-01.azurewebsites.net). O endpoint público `GET /api/health` responde `{"status":"ok"}` e pode ser usado para verificar se a aplicação está acessível.

## Stack implementada

Java 21 e Spring Boot **3.3.3** (conforme `pom.xml`), Spring Web, Spring Security, Spring Data JPA/Hibernate, Bean Validation, `java-jwt` da Auth0 para JWT, PostgreSQL JDBC e H2 para desenvolvimento local.

## Responsabilidades

- Cadastro/login e sessão sem estado por JWT. Senhas são codificadas com BCrypt.
- Autorização por papel: rotas `/consultores/**` exigem `ADMIN`; outras rotas autenticadas exigem token.
- Validação no servidor dos DTOs e dos códigos repetidos antes do processamento.
- Encaminhamento das linhas ao Python por `PythonEtlService` e consulta de resultados/histórico para o dashboard.

O back-end persiste somente as contas `Consultor` (entidade Java que representa o usuário, mapeada para a tabela `usuarios`). Clientes, contratos, lotes e estatísticas analíticas são persistidos pelo Python. Registros de cliente passam pelo Java para validação e encaminhamento, não para persistência Java. Nunca confie nas validações do navegador: a API é a autoridade e deve rejeitar requisições inválidas mesmo quando chamadas diretamente.

## Fluxo

```mermaid
flowchart LR
  UI[Vue / Axios] --> C[Controller]
  C --> S[Service]
  S --> V[Bean Validation e regras de domínio]
  V -->|cadastro/conta| R[Repository / JPA]
  R --> DB[(H2 local ou PostgreSQL)]
  V -->|linhas válidas| ETL[PythonEtlService]
  ETL --> PY[FastAPI]
  PY --> DB2[(SQLite local ou PostgreSQL)]
  PY --> ETL --> C --> UI
```

Controllers recebem HTTP e delegam aos serviços. A injeção é por construtor. DTOs usam `record`, anotações Bean Validation e não expõem diretamente entidades. `GlobalExceptionHandler` centraliza respostas de erro.

## Pacotes e mapa de classes

Raiz Java: `src/main/java/br/com/cti/insights/`. O papel de configuração descrito na atividade fica em `security/` neste projeto (`SecurityConfig`); não há um pacote separado chamado `config`. A classe de inicialização é `CtiInsightsApplication`.

| Pacote | Classes principais e papel |
| --- | --- |
| `controller` | `AuthController`, `ConsultorController`, `ClienteValidacaoController`, `DashboardController`, `HealthController`: endpoints REST. |
| `service` | `AutenticacaoService`, `ConsultorService`, `ClienteValidacaoService`, `TokenService`, `PythonEtlService`: regras, tokens e integração. |
| `repository` | `ConsultorRepository`: acesso JPA às contas. |
| `model` | `Consultor`, `Perfil` e modelos de domínio legados (`Cliente`, `Contrato`, `Servico`, `Telemetria`, `Insight`). Os modelos analíticos não são gravados pelo fluxo corrente Java. |
| `dto` | `CadastroDTO`, `LoginDTO`, `TokenDTO`, `ConsultorRespostaDTO`, `ClienteDTO`, `ProcessamentoClientesDTO`. |
| `security` | `SecurityConfig`, `SecurityFilter`: regras HTTP, CORS e autenticação Bearer. |
| `exception` | `GlobalExceptionHandler` e exceções de domínio. |

## Endpoints

Prefixo local: `http://localhost:8080`. Rotas protegidas precisam de `Authorization: Bearer <token>`, salvo cadastro/login e o health check.

| Método | Rota | Acesso / finalidade |
| --- | --- | --- |
| `POST` | `/auth/register` | Público; cadastro de conta. |
| `POST` | `/auth/login` | Público; obtém token JWT. |
| `GET` | `/auth/me` | Autenticado; dados da sessão. |
| `GET` | `/api/health` | Público; liveness check da aplicação (não testa a conexão com o banco). |
| `POST` | `/api/clientes/validar` | Autenticado; valida e padroniza uma lista. |
| `POST` | `/api/clientes/analisar` | Autenticado; valida e encaminha lote ao Python. |
| `GET` | `/api/dashboard` | Autenticado; último lote; aceita `?loteId=<id>`. |
| `GET` | `/api/dashboard/lotes` | Autenticado; histórico de lotes. |
| `POST` | `/consultores` | Somente ADMIN; cria conta. |
| `GET` | `/consultores` | Somente ADMIN; lista contas. |
| `GET` | `/consultores/{id}` | Somente ADMIN; consulta conta. |
| `PUT` | `/consultores/{id}` | Somente ADMIN; atualiza conta. |
| `DELETE` | `/consultores/{id}` | Somente ADMIN; exclui conta. |

## Configuração e execução

Requisitos: JDK 21 e Maven. Na pasta `backend/`:

```bash
mvn spring-boot:run
```

Configuração local em `src/main/resources/application.properties`: H2 em `./data/cti-insights`, porta `8080`, Python em `http://localhost:8000`. Para Azure Database for PostgreSQL, use o perfil `azure` e forneça as variáveis abaixo no ambiente:

```text
DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD, DB_SSLMODE
JWT_SECRET, CORS_ORIGIN, ETL_URL, ETL_KEY
```

`JWT_SECRET` deve ser um segredo forte em produção. `CORS_ORIGIN` deve corresponder à origem publicada do front-end. Configure `ETL_URL` com a URL base da API Python. Se `ETL_KEY` estiver configurada, defina a mesma chave como `ETL_API_KEY` no Python. Não versionar segredos.

## Manutenção

Crie ou altere regras de entrada nos DTOs e serviços, mantendo respostas de controllers livres de entidades internas. Mudanças no contrato de cliente precisam ser refletidas no front-end e em `analytics-python`. Erros inesperados e de validação devem continuar tratados pelo mecanismo centralizado.

### Variáveis do ambiente

| Variável | Função / padrão local |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `azure` para PostgreSQL; ausente usa H2. |
| `DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Credenciais do PostgreSQL, obrigatórias no perfil `azure`. |
| `DB_PORT`, `DB_SSLMODE` | Porta `5432` e SSL `require`, por padrão no perfil Azure. |
| `JWT_SECRET` | Segredo usado para assinar tokens; obrigatório no perfil Azure. |
| `CORS_ORIGIN` | Uma origem permitida; local `http://localhost:5173`; produção `https://daxo-gamma.vercel.app`. |
| `ETL_URL` | Base da API Python; local `http://localhost:8000`. |
| `ETL_KEY` | Chave opcional enviada no header `X-ETL-Key`. |

Exemplo no PowerShell, dentro de `backend/`, com valores fictícios a substituir:

```powershell
$env:SPRING_PROFILES_ACTIVE = "azure"
$env:DB_HOST = "seu-servidor.postgres.database.azure.com"
$env:DB_PORT = "5432"
$env:DB_NAME = "ctiinsights"
$env:DB_USER = "seu-usuario"
$env:DB_PASSWORD = "sua-senha"
$env:DB_SSLMODE = "require"
$env:JWT_SECRET = "substitua-por-um-segredo-forte-com-32-caracteres-ou-mais"
$env:CORS_ORIGIN = "http://localhost:5173"
$env:ETL_URL = "http://localhost:8000"
mvn spring-boot:run
```

No Azure App Service, defina essas variáveis no ambiente do serviço; use as URLs de produção em CORS/ETL. O firewall do PostgreSQL precisa permitir a conexão dos serviços. Para empacotar e executar o JAR:

```powershell
mvn -DskipTests package
java -jar target/cti-insights-0.0.1-SNAPSHOT.jar
```

### Contratos e erros

Cadastro recebe `{ "nome": "Pessoa Exemplo", "email": "pessoa@example.com", "senha": "Exemplo123" }`; login recebe e-mail e senha e devolve `token`, `nome`, `email` e `perfil`. As respostas de conta não incluem senha. O JWT expira em 120 minutos na configuração padrão. Contas comuns são `USER`; o projeto não fornece criação automática do primeiro `ADMIN`.

`/api/clientes/analisar` recebe `arquivoNome`, `recebidas` e a lista `linhas` com campos camelCase de `ClienteDTO`. O Java valida tamanho e presença dos textos, nível, faturamento positivo, data e UF; o serviço também verifica códigos repetidos e padroniza campos. A resposta contém `clientes`, `loteId`, `estatisticas` e `rejeitadas`. O arquivo Excel não chega ao servidor.

`GlobalExceptionHandler` (`@RestControllerAdvice`) trata validações de DTO e regras com 400, credenciais inválidas com 401, conta inexistente com 404 e e-mail duplicado com 409. Falhas de integração HTTP com Python usam `ResponseStatusException` (por exemplo, 502/503). Nunca exponha senhas ou entidades diretamente no contrato da API.
