# Ciência de dados — CTI Insights

Serviço FastAPI responsável pelo ETL dos lotes: recebe registros encaminhados pelo Spring, limpa e padroniza campos, calcula indicadores, gera insights e persiste os dados analíticos.

**Produção (Azure):**

- Health check: [https://cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/saude](https://cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/saude)
- Swagger / OpenAPI: [https://cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/docs](https://cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/docs)
- ReDoc: [https://cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/redoc](https://cti-python-daxo-aphbc8czcgg5aca5.canadacentral-01.azurewebsites.net/redoc)

## Stack

FastAPI, Uvicorn, Pydantic, pandas, NumPy, SciPy, SQLAlchemy, psycopg e python-dotenv. As versões mínimas estão em `requirements.txt`. Pydantic é instalado como dependência do FastAPI. Requer Python 3.11 ou superior; o workflow de produção usa Python 3.12.

## Execução e configuração

Na pasta do serviço:

```bash
python -m venv .venv
```

Ative o ambiente (`.venv\Scripts\Activate.ps1` no PowerShell ou `source .venv/bin/activate` no Linux/macOS) e execute:

```bash
pip install -r requirements.txt
uvicorn api:app --reload --port 8000
```

Sem `DB_HOST`, `config.py` usa SQLite em `data/cti_insights.db`; tabelas são criadas na inicialização da conexão. Para PostgreSQL, crie `.env` a partir de `.env.example` e defina `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_SSLMODE`. `ETL_API_KEY` é opcional; quando definida, deve coincidir com `ETL_KEY` do back-end. Mantenha `.env` fora do controle de versão.

## Endpoints

| Método | Rota | Uso |
| --- | --- | --- |
| `GET` | `/saude` | Retorna `{"status":"ok"}`. |
| `POST` | `/testar` | Executa limpeza/análise sem persistir lote. |
| `POST` | `/etl` | Recebe lote e persiste seu resultado; pode exigir `X-ETL-Key`. |
| `GET` | `/lotes` | Lista até 100 lotes mais recentes. |
| `GET` | `/lotes/ultimo` | Retorna o lote mais recente com estatísticas. |
| `GET` | `/lotes/{lote_id}` | Consulta lote por identificador. |

## Pipeline de processamento

```mermaid
flowchart TD
  J[Spring Boot] -->|POST /etl| A[api.py<br/>Pydantic, chave ETL e HTTP]
  A --> M[main.py<br/>orquestra o lote]
  M --> R[banco.py<br/>reserva lote PROCESSANDO]
  M --> L[limpeza.py<br/>normaliza e rejeita linhas]
  L --> N[analise.py<br/>calcula indicadores]
  N --> I[insights.py<br/>redige interpretações]
  I --> B[banco.py<br/>grava dados e marca PROCESSADO]
  B --> M --> A --> J
```

`api.py` define endpoints e valida o corpo com Pydantic. `main.py` coordena. `limpeza.py` trata linha a linha. `analise.py` calcula estatísticas e agrupamentos; `insights.py` monta textos a partir dos resultados; `banco.py` gerencia tabelas, migrações compatíveis e transações. Falhas na etapa do lote são registradas com status `ERRO` quando possível.

## Limpeza, padronização e descarte

Os nomes de campos camelCase recebidos do Java são convertidos para `snake_case`. Textos têm espaços externos removidos e espaços consecutivos reduzidos. Para consultores, a capitalização é padronizada mantendo partículas (`de`, `da`, `do`, `das`, `dos`, `e`) em minúsculas no meio do nome. Código e nível ficam em maiúsculas; UF também. Segmentos conhecidos são mapeados para rótulos consistentes; serviços conhecidos recebem grafia canônica. Serviços separados por `;` são divididos e duplicatas removidas.

| Entrada | Resultado de exemplo |
| --- | --- |
| `"  maria   da silva "` (consultor) | `"Maria da Silva"` |
| `"IND"` (segmento) | `"Indústria"` |
| `"internet dedicada; FIREWALL; firewall"` | `["Internet Dedicada", "Firewall"]` |
| `"1.234,56"` (faturamento) | `1234.56` |
| `"15/03/2025"` (data) | `date(2025, 3, 15)` |

Valores monetários aceitam números e formatos brasileiros/internacionais com separadores reconhecíveis. Datas aceitam `AAAA-MM-DD` e `DD/MM/AAAA`. A linha é rejeitada quando falta qualquer campo obrigatório (código, nome, consultor, segmento, nível, faturamento, serviços ou data), o faturamento não é finito/positivo ou a data não pode ser interpretada. Cidade e UF são opcionais. Linhas rejeitadas retornam número da linha e campos problemáticos; elas não entram nas estatísticas nem são persistidas como clientes.

## Indicadores calculados

- Resumo da carteira: clientes válidos, linhas recebidas/rejeitadas, faturamento total, média, mediana, desvio padrão populacional (`ddof=0`), mínimo, máximo, amplitude (`máximo - mínimo`) e coeficiente de variação (`desvio padrão / média × 100`). O coeficiente é zero se não houver faturamento ou a média for zero.
- Quartis Q1, Q2 (mediana) e Q3 via `numpy.percentile`.
- Contagens e agrupamentos por segmento, nível, consultor, serviço e mês; top cinco faturamentos e modas.
- Correlação de Pearson entre quantidade de serviços por cliente e faturamento quando há dados suficientes. Correlação indica associação, não causalidade.
- Insights textuais sobre o segmento líder, comparação entre média e mediana, participação de clientes nível A no faturamento e na carteira, consultor e serviço em destaque, concentração mensal, correlação de Pearson, correções de padronização e proporção de rejeições. Eles aparecem no dashboard e no relatório PDF porque ambos consomem `estatisticas.insights`.

O desvio padrão é populacional (`ddof=0`), então o coeficiente de variação é calculado a partir dessa mesma medida e retornado em percentual. Os dois campos novos ficam em `estatisticas.resumo.amplitude` e `estatisticas.resumo.coeficienteVariacao`.

## Persistência

`banco.py` registra lotes em `upload_lote`, clientes e serviços em `cliente`/`contrato`, dimensões auxiliares e o JSON de estatísticas em `estatistica_lote`. SQLite é o padrão local; PostgreSQL é escolhido ao configurar `DB_HOST`. O Java não grava estes dados analíticos.

### Exemplo de `.env` para Azure

Crie `.env` na pasta `analytics-python/` usando `.env.example` e substitua os valores fictícios:

```dotenv
DB_HOST=seu-servidor.postgres.database.azure.com
DB_PORT=5432
DB_NAME=ctiinsights
DB_USER=seu-usuario
DB_PASSWORD=sua-senha
DB_SSLMODE=require
ETL_API_KEY=
```

Para SQLite local, deixe `DB_HOST` vazio. `.env` é carregado por `config.py`; variáveis já definidas no processo têm prioridade. `ETL_API_KEY`, quando preenchida, é conferida em `/etl`; os demais endpoints não verificam essa chave. `/saude` verifica a API, sem abrir conexão com o banco. A conexão e as tabelas são preparadas de forma preguiçosa na primeira operação que exige persistência.

### Lotes, transações e manutenção

`main.processar_lote()` reserva o identificador e registra `PROCESSANDO`. Depois grava clientes, dimensões, contratos, estatísticas e status `PROCESSADO` em uma transação. Em falha, tenta marcar `ERRO` em transação separada. O lote recebe contagens de linhas recebidas, válidas e inválidas; rejeitadas somam descartes informados pelo Java e rejeições adicionais da limpeza Python. A chave `(lote_id, codigo_cti)` é única: códigos iguais em lotes diferentes são permitidos, mas duplicatas dentro de um lote podem causar falha de persistência. O Java deve detectá-las antes do ETL.

Os mapas `SEGMENTOS` e `SERVICOS` de `limpeza.py` centralizam sinônimos e grafias. Segmentos não reconhecidos recebem capitalização, sem descarte automático. Exemplo de normalização para comparação: `"  INDÚSTRIA "` usa a chave `industria` e resulta em `Indústria`. Nome do cliente e cidade têm espaços normalizados, mas não recebem a capitalização de consultor. Para mudar as estatísticas, altere `analise.calcular`; para mudar as frases, `insights.gerar`. Novas regras valem para lotes futuros, pois o histórico guarda o JSON pronto.

A média é a soma dos faturamentos dividida pelo número de clientes; a mediana é o valor central ordenado. O desvio padrão usa a população inteira (`ddof=0`); a amplitude é máximo menos mínimo; CV é desvio dividido pela média, em percentual. Quartis usam percentis 25, 50 e 75 de NumPy. Para lote vazio, resumo numérico e quartis ficam em zero; correlação indisponível fica em `null`. Lotes com apenas um faturamento têm desvio, amplitude e CV iguais a zero.
