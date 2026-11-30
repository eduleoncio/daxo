# Back-end — CTI Insights

API REST que autentica usuários, valida os dados recebidos do navegador e coordena a integração com o serviço analítico Python.

**Produção informada nos exemplos anexos:** [https://cti-api-daxo-dwhmakcac8a0eggd.canadacentral-01.azurewebsites.net](https://cti-api-daxo-dwhmakcac8a0eggd.canadacentral-01.azurewebsites.net). O endpoint público `GET /api/health` responde `{"status":"ok"}` e pode ser usado para verificar se a aplicação está acessível.

## Stack implementada

Java 21 e Spring Boot **3.3.3** (conforme `pom.xml`), Spring Web, Spring Security, Spring Data JPA/Hibernate, Bean Validation, `java-jwt` da Auth0 para JWT, PostgreSQL JDBC e H2 para desenvolvimento local.

## Responsabilidades

- Cadastro/login e sessão sem estado por JWT. Senhas são codificadas com BCrypt.
- Autorização por papel: rotas `/consultores/**` exigem `ADMIN`; outras rotas autenticadas exigem token.
- Validação no servidor dos DTOs e dos códigos repetidos antes do processamento.
- Encaminhamento das linhas ao Python por `PythonEtlService` e consulta de resultados/histórico para o dashboard.

O back-end persiste somente as contas `Consultor` (entidade/tabela `consultor`). Clientes, contratos, lotes e estatísticas analíticas são persistidos pelo Python. Registros de cliente passam pelo Java para validação e encaminhamento, não para persistência Java. Nunca confie nas validações do navegador: a API é a autoridade e deve rejeitar requisições inválidas mesmo quando chamadas diretamente.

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

Raiz Java: `src/main/java/br/com/cti/insights/`.

| Pacote | Classes principais e papel |
| --- | --- |
| `controller` | `AuthController`, `ConsultorController`, `ClienteValidacaoController`, `DashboardController`: endpoints REST. |
| `service` | `AutenticacaoService`, `ConsultorService`, `ClienteValidacaoService`, `TokenService`, `PythonEtlService`: regras, tokens e integração. |
| `repository` | `ConsultorRepository`: acesso JPA às contas. |
| `model` | `Consultor`, `Perfil` e modelos de domínio legados (`Cliente`, `Contrato`, `Servico`, `Telemetria`, `Insight`). Os modelos analíticos não são gravados pelo fluxo corrente Java. |
| `dto` | `CadastroDTO`, `LoginDTO`, `TokenDTO`, `ConsultorRespostaDTO`, `ClienteDTO`, `ProcessamentoClientesDTO`. |
| `security` | `SecurityConfig`, `SecurityFilter`: regras HTTP, CORS e autenticação Bearer. |
| `exception` | `GlobalExceptionHandler` e exceções de domínio. |

## Endpoints

Prefixo local: `http://localhost:8080`. Rotas protegidas precisam de `Authorization: Bearer <token>`, salvo cadastro/login.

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
