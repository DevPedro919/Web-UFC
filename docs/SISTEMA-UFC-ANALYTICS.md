# UFC Analytics — Documento do Sistema (estado atual)

> Documento gerado em **2026-12-23** com base no código deste repositório (`Web-UFC`).  
> Objetivo: descrever **o que existe no sistema hoje** e **como funciona** (frontend, backend, dados, fluxos e limitações conhecidas).

---

## 1. Visão geral

**UFC Analytics** é uma plataforma web local para consulta e organização de dados do UFC, com módulos de visualização (rankings/eventos), criação de cards e planejamento manual de próximas lutas.

O sistema é dividido em:

- **Frontend (Angular 20)**: interface web (PT/EN, tema claro/escuro), navegação por módulos e consumo da API.
- **Backend (Spring Boot / Java 21)**: API REST versionada (`/api/v1`), regras de negócio, persistência, ingestão/importação e serviços de análise/simulação.
- **Banco local (H2 por padrão)**: armazenamento local em arquivo, com migrações Flyway e opção de importação de dados do FightLab (SQLite).

---

## 2. Estrutura do projeto

```text
Web-UFC/
├── backend/                  # API Spring Boot (Maven)
│   ├── src/main/java/com/ufc/analytics/
│   │   ├── api/v1/controller # Endpoints REST
│   │   ├── api/v1/dto        # DTOs (request/response)
│   │   ├── config            # Configurações (CORS, etc.)
│   │   ├── modules/          # Domínios/regras de negócio
│   │   └── shared/           # Infra/erros/utilitários compartilhados
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── db/migration      # Migrações Flyway
│   └── data/                 # H2, fightlab.db, caches JSON
├── frontend/                 # App Angular (standalone)
│   └── src/app/
│       ├── core/             # layout, services, models
│       └── features/         # páginas/módulos
├── docs/                     # Documentação
└── README.md
```

---

## 3. Stack técnica

### Backend
- Java **21**
- Spring Boot **3.3.5**
- Maven (`mvnw` / `mvnw.cmd`)
- Spring Web + Spring Data JPA + Validation
- Flyway (migrações de banco)
- H2 (padrão local, arquivo)
- Drivers/runtime também presentes para PostgreSQL e SQLite
- springdoc OpenAPI/Swagger

### Frontend
- Angular **20** (standalone components)
- Angular Router com **lazy loading** de páginas
- Angular HttpClient + RxJS
- i18n próprio (serviço `I18nService`, PT/EN)
- Tema claro/escuro via `data-theme` no `html` (persistido em `localStorage`)

---

## 4. Como executar localmente

## 4.1 Pré-requisitos
- Node.js + npm
- JDK 21 (o projeto foi validado com `ms-21.0.10`, conforme README)

## 4.2 Subir o backend
```powershell
cd backend
$env:JAVA_HOME="C:\Users\Usuario\.jdks\ms-21.0.10"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd spring-boot:run
```

Endpoints úteis:
- API base: `http://localhost:8080`
- Health: `http://localhost:8080/api/health`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI: `http://localhost:8080/api-docs`
- H2 Console: `http://localhost:8080/h2-console`

## 4.3 Subir o frontend
```powershell
cd frontend
npm install
npm start
```

- App: `http://localhost:4200`
- O frontend chama o backend em `http://localhost:8080/api/v1` (URL fixa no `UfcApiService`).

---

## 5. Configuração atual do backend

Arquivo: `backend/src/main/resources/application.properties`

Configurações relevantes:
- Porta: `server.port=8080`
- Banco padrão (H2 arquivo): `jdbc:h2:file:./data/ufcdb;DB_CLOSE_DELAY=-1;AUTO_SERVER=TRUE`
- JPA: `spring.jpa.hibernate.ddl-auto=update`
- Flyway habilitado (`spring.flyway.enabled=true`, baseline on migrate)
- CORS: `app.cors.allowed-origins=http://localhost:4200`
- Swagger:
  - `/api-docs`
  - `/swagger-ui.html`
- Ingestão agendada: `app.ingestion.enabled=false` (desligada por padrão)
- Importação FightLab (SQLite): habilitada
  - `app.import.fightlab.enabled=true`
  - `app.import.fightlab.sqlite-path=./data/fightlab.db`

### Observação prática
Com o `fightlab.db` presente em `backend/data/`, o backend pode importar/enriquecer dados na inicialização (conforme lógica do importador), o que afeta a quantidade de atletas/eventos/rankings disponíveis na UI.

---

## 6. Frontend: funcionamento geral

## 6.1 Layout (shell)
Arquivos: `frontend/src/app/core/layout/app-shell.component.*`

Funções:
- **Sidebar fixa** com navegação entre módulos.
- **Topbar fixa** com nome da página, troca de idioma (PT/EN) e troca de tema (escuro/claro).
- Indicadores visuais no menu (ex.: `NOVO`, `ATIVO`, `API`).
- Persistência local (localStorage):
  - `ufc.sidebar.collapsed` (menu recolhido/expandido)
  - `ufc.theme` (`dark` ou `light`)
  - `ufc.lang` (`pt` ou `en`)

### Impressão
No modo de impressão (`@media print`), sidebar e topbar são ocultadas para permitir layouts de impressão específicos por página (ex.: “Próximas Lutas”).

## 6.2 Rotas e módulos
Arquivos:
- `frontend/src/app/app.routes.ts`
- `frontend/src/app/core/services/module-registry.service.ts`

Rotas disponíveis:
- `/dashboard` → **Início**
- `/card-creator` → **Criador de Cards**
- `/saved-cards` → **Cards Salvos**
- `/rankings` → **Rankings**
- `/past-events` → **Eventos Anteriores**
- `/next-fights` → **Próximas Lutas**
- `/predictions` → **Palpites**
- `/api-status` → **Status da API**

Todas as páginas usam lazy loading.

## 6.3 Serviços principais (frontend)
- `core/services/ufc-api.service.ts`: centraliza chamadas HTTP para a API (`/api/v1`).
- `core/services/i18n.service.ts`: tradução PT/EN, nomes de menus/abas e textos.
- `core/services/module-registry.service.ts`: definição dos itens de navegação.
- `core/services/card-poster-pdf.service.ts`: geração/abertura de PDF de poster do card.
- `core/services/country-flag.service.ts`: suporte visual para bandeiras/países.

---

## 7. Módulos do frontend (o que existe e como funciona)

## 7.1 Início (`/dashboard`)
**Arquivos:** `frontend/src/app/features/dashboard/*`

### O que faz
- Página inicial com atalhos para os módulos.
- Mostra resumo rápido (hero) com:
  - status da API (online/offline)
  - quantidade de atletas (quando disponível)
  - quantidade de cards salvos (quando disponível)

### Como funciona
No carregamento da página:
- chama `GET /api/health`
- chama `GET /api/v1/athletes?size=1` para ler total de atletas
- chama `GET /api/v1/event-cards?size=50` para contar cards retornados

---

## 7.2 Criador de Cards (`/card-creator`)
**Arquivos:** `frontend/src/app/features/card-creator/*`

### O que faz
Módulo para montar cards de evento com lutadores e metadados. É a tela mais completa do frontend.

Funcionalidades presentes no código:
- Busca/listagem de atletas com filtros (busca, divisão, nacionalidade, status, ordenação, paginação).
- Seleção de lutadores para compor lutas do card.
- Montagem de estrutura do card (ex.: main event / demais lutas, conforme UI).
- Preenchimento de dados do evento (nome, data, local/arena etc.).
- Consulta de arenas e locais de eventos para apoio ao preenchimento.
- Preview/análise de luta via API (quando há confronto selecionado).
- Salvar card (criar/atualizar) no backend.
- Carregar card existente para edição via query param (`cardId`).
- Pré-preenchimento por query params (ex.: vindo de Rankings/Eventos Anteriores).
- Geração de poster/PDF do card (serviço dedicado).

### Como funciona (fluxo)
1. A tela carrega atletas e dados auxiliares (arenas/locais).
2. Usuário filtra e escolhe lutadores.
3. Ao montar confronto, o frontend pode chamar análise (`POST /api/v1/analysis/fight`) para exibir probabilidades/insights.
4. Usuário salva o card (`POST` ou `PUT /api/v1/event-cards`).
5. O card pode ser reaberto depois em **Cards Salvos**.

---

## 7.3 Cards Salvos (`/saved-cards`)
**Arquivos:** `frontend/src/app/features/saved-cards/saved-cards.page.ts`

### O que faz
- Lista cards salvos.
- Abre card no Criador para edição.
- Gera **Poster Oficial em PDF**.
- Exclui card.

### Como funciona
- Lista: `GET /api/v1/event-cards?size=50&sort=updatedAt&dir=desc`
- Excluir: `DELETE /api/v1/event-cards/{publicId}`
- Abrir no criador: navega para `/card-creator?cardId=...`
- PDF: `CardPosterPdfService.openPosterPdf(card, lang)`

---

## 7.4 Rankings (`/rankings`)
**Arquivos:** `frontend/src/app/features/rankings/rankings.page.ts`

### O que faz
- Exibe rankings em abas:
  - P4P Masculino
  - P4P Feminino
  - Divisões
- Sincroniza rankings.
- Filtra por nome dentro do ranking.
- Ações rápidas por atleta (ex.: abrir no Criador de Cards / usar no planejamento).

### Como funciona
- Carrega divisões: `GET /api/v1/divisions`
- Carrega ranking por aba: `GET /api/v1/rankings?type=...&division=...&gender=...`
- Sincronizar: `POST /api/v1/rankings/sync` e recarrega os dados

---

## 7.5 Eventos Anteriores (`/past-events`)
**Arquivos:** `frontend/src/app/features/past-events/*`

### O que faz
- Lista eventos concluídos/recentes (últimos eventos retornados pela API).
- Mostra lutas do evento, vencedor, método e round/tempo.
- Permite sincronizar eventos ao vivo.
- Permite enviar uma luta para o Criador de Cards.
- Permite abrir o módulo **Próximas Lutas** já com o evento selecionado.

### Como funciona
- Carrega eventos: `GET /api/v1/events/recent?limit=10`
- Sincroniza: `POST /api/v1/ingestion/sync-live?maxEvents=10`
- Atalho para planejamento: navega para `/next-fights?event=<chave-do-evento>`

---

## 7.6 Próximas Lutas (`/next-fights`) — estado atual
**Arquivos:** `frontend/src/app/features/next-fights/next-fights.page.ts|.html|.scss`

### O que faz
Permite montar manualmente um plano de próximas lutas com base em um card/evento já realizado.

### Fluxo de uso (atual)
1. Usuário escolhe um **evento concluído** (carregado da API).
2. Define para quem montar o plano:
   - **Todos os lutadores do card**, ou
   - **Somente selecionados** (marcação manual com filtro por nome)
3. Clica em **Montar plano**.
4. Para cada lutador listado, digita o nome do adversário e seleciona o atleta na busca.
5. O plano pode ser **copiado** ou **impresso**.

### Como funciona (implementação)
- Carrega eventos: `GET /api/v1/events/recent?limit=10`
- Busca adversário por nome (manual): `GET /api/v1/athletes?q=<nome>&size=8` (com debounce ~250ms)
- Não há sugestões automáticas pré-definidas na tela atual (o usuário escolhe o adversário pelo nome).
- O confronto é exibido em layout “faceoff” (lutador à esquerda, **X** no meio, adversário à direita).

### Impressão personalizada
A página possui CSS de impressão dedicado (`@media print`) para gerar um documento limpo do plano:
- oculta sidebar/topbar e controles da tela
- mantém apenas o cabeçalho do plano e os confrontos
- mostra confrontos definidos e marca os não definidos
- formatação em A4 (retrato) com margens reduzidas

> Observação: dependendo do navegador, pode ser necessário habilitar “gráficos de segundo plano” para imprimir cores/badges.

---

## 7.7 Status da API (`/api-status`)
**Arquivos:** `frontend/src/app/features/api-status/api-status.page.ts`

### O que faz
Painel técnico/operacional para validar integração e dados.

Funcionalidades:
- Verifica saúde da API.
- Mostra contadores/resumos (atletas, arenas, rankings, eventos, ingestões/qualidade, conforme retorno).
- Lista/consulta atletas e abre detalhe.
- Mostra completude e campos faltantes do atleta.
- Executa ações manuais:
  - sincronizar rankings
  - sincronizar eventos ao vivo

### Como funciona
Na carga inicial (em paralelo), chama endpoints como:
- `GET /api/health`
- `GET /api/v1/athletes?size=20`
- `GET /api/v1/arenas?size=100`
- `GET /api/v1/rankings?...`
- `GET /api/v1/events/recent?limit=10`
- `GET /api/v1/ingestion/runs`
- `GET /api/v1/ingestion/quality/athletes`

Para detalhe do atleta:
- `GET /api/v1/athletes/{publicId}`
- `GET /api/v1/athletes/{publicId}/completeness`

Ações:
- `POST /api/v1/rankings/sync`
- `POST /api/v1/ingestion/sync-live?maxEvents=10`

---

## 7.8 Palpites (`/predictions`)
**Arquivos:** `frontend/src/app/features/predictions/predictions.page.ts|.html|.scss`

### O que faz
Tela independente para registrar palpites definitivos nos cards futuros do UFC (não reutiliza **Próximas Lutas**).

### Fluxo de uso
1. Usuário escolhe um **card futuro** na lista lateral (ordenado por data).
2. As lutas do card aparecem **de cima para baixo**, com o **evento principal no topo** (`boutOrder` decrescente).
3. Para cada luta, escolhe **vencedor** (clicando no lutador), **método** (Decisão / KO-TKO / Finalização), **round**, **confiança** e **observação opcional**.
4. Clica em **Salvar palpite**; o palpite fica persistido no banco.
5. **1 dia antes do evento** (D-1, dia do evento ou após), o palpite é **bloqueado automaticamente** e passa a ser definitivo (tanto na interface quanto no backend).

### Fonte dos dados
- Agenda UFC/ESPN (`UpcomingFightSyncService`, `https://site.api.espn.com/apis/site/v2/sports/mma/ufc/scoreboard`) sincronizada via `POST /api/v1/predictions/sync-upcoming?daysAhead=...`.
- Importação manual/local de cards (inclusive Tapology) via `backend/data/upcoming_fights.json`.
- Fallback local somente para visualização quando o backend está indisponível: `frontend/public/upcoming_fights.json` (salvar exige backend).

### Endpoints
- `GET /api/v1/predictions/upcoming`
- `PUT /api/v1/predictions/upcoming/{upcomingFightPublicId}`
- `POST /api/v1/predictions/sync-upcoming?daysAhead=...`

---

## 8. Backend: domínios e endpoints (resumo funcional)

Base da API: `http://localhost:8080/api/v1`  
Health simples: `http://localhost:8080/api/health`

## 8.1 Atletas
**Controllers:** `AthleteController`, `AthleteGovernanceController`, `AthleteQualityController`

Principais endpoints:
- `GET /athletes` (listar/buscar com filtros)
- `GET /athletes/nationalities`
- `GET /athletes/{publicId}`
- `GET /athletes/{publicId}/fights`
- `GET /athletes/{publicId}/profile`
- `GET /athletes/{publicId}/stats`
- `GET /athletes/{publicId}/valences`
- `POST /athletes/{publicId}/valences/recalculate`
- `POST /athletes/valences/recalculate-all`
- `GET /athletes/{publicId}/evolution`
- `GET /athletes/compare` (comparação)
- `POST /athletes/{publicId}/corrections` (governança)
- `GET /athletes/{publicId}/audit`
- Endpoints de qualidade de atleta (ex.: completude/quality no namespace de atletas)

## 8.2 Rankings e divisões
**Controller:** `RankingController`
- `GET /rankings`
- `GET /divisions`
- `POST /rankings/sync`

## 8.3 Arenas
**Controller:** `ArenaController`
- `GET /arenas`
- `GET /arenas/{publicId}`
- `GET /arenas/{publicId}/events`
- `GET /arenas/{publicId}/history`
- `POST /arenas`

## 8.4 Eventos reais
**Controller:** `RealEventController`
- `GET /events`
- `GET /events/locations`
- `GET /events/recent`
- `GET /events/{publicId}`

## 8.5 Cards de evento (criados pelo usuário)
**Controller:** `EventCardController`
- `GET /event-cards`
- `GET /event-cards/{publicId}`
- `POST /event-cards`
- `PUT /event-cards/{publicId}`
- `DELETE /event-cards/{publicId}`
- `GET /event-cards/{publicId}/versions`
- `GET /event-cards/{publicId}/versions/{version}`
- `GET /event-cards/{publicId}/versions/compare`

## 8.6 Análise e matchmaking
**Controller:** `AnalysisController`
- `GET /analysis/weights`
- `POST /analysis/fight`
- `POST /analysis/matchmaking`
- `GET /analysis/matchmaking/suggestions`
- `POST /analysis/location`
- `POST /analysis/event-cards/{cardPublicId}`
- `GET /analysis/event-cards/{cardPublicId}/suggestions`

## 8.7 Simulações
**Controller:** `SimulationController`
- `POST /simulations/fight`
- `POST /simulations/event-cards/{cardPublicId}`
- `GET /simulations/jobs/{jobId}`
- `GET /simulations/backtest`

## 8.8 Comparação
**Controller:** `ComparisonController`
- `GET /comparisons/athletes`

## 8.9 Ingestão / importação / qualidade / operação
**Controllers:** `IngestionController`, `IngestionOpsController`, `UfcImportController`, `DataQualityController`, `DataGovernanceController`, `OpsController`

Exemplos de endpoints:
- Ingestão:
  - `POST /ingestion/nationalities`
  - `POST /ingestion/photos`
  - `POST /ingestion/athletes`
  - `GET /ingestion/runs`
  - `GET /ingestion/quality/athletes`
  - `POST /ingestion/sync-dwcs-2026`
- Operações de ingestão:
  - `POST /ingestion/sync`
  - `GET /ingestion/check-updates`
  - `POST /ingestion/sync-live`
  - `POST /ingestion/fights`
  - `POST /ingestion/cleanup-non-ufc`
  - `POST /ingestion/import-ufcstats`
- Qualidade/governança:
  - `GET /quality/consistency`
  - `GET /quality/conflicts`
  - `POST /quality/conflicts/{id}/resolve`
  - `POST /quality/athletes/merge`
- Operação:
  - `GET /ops/health`
  - `GET /ops/alerts`
  - `POST /ops/backup`
  - `POST /ops/backup/verify-restore`

> Nem todos os endpoints acima possuem uma tela dedicada no frontend atualmente; vários já estão prontos/expostos no backend e parcialmente integrados via serviço.

---

## 9. Persistência e dados

## 9.1 Banco local
- H2 em arquivo: `backend/data/ufcdb`
- Console H2: `/h2-console`
- Migrações Flyway: `backend/src/main/resources/db/migration`

## 9.2 Arquivos de dados locais
Na pasta `backend/data/` existem arquivos auxiliares (exemplos no estado atual do projeto):
- `fightlab.db` (SQLite, fonte de importação)
- `ufc-rankings.json`
- `ufc_fighters_image_overrides.json`
- `rejected_fighters.json`
- `ufcdb.mv.db` / `ufcdb.trace.db` (H2)

## 9.3 Impacto no funcionamento
- O sistema roda localmente sem dependência obrigatória de infra externa.
- Os dados exibidos na UI dependem do que já foi importado/sincronizado no banco local.

---

## 10. Estado atual e observações importantes

- O frontend usa URL da API fixa (`http://localhost:8080/api/v1`) no código (não há configuração por ambiente no Angular neste momento).
- O README está mais enxuto/desatualizado em relação ao estado real do código (o sistema já tem mais módulos além do “Card Creator placeholder”).
- O módulo **Próximas Lutas** (estado atual do código) funciona com **seleção manual do adversário por nome** (busca em atletas), e não com sugestões automáticas pré-definidas.
- O módulo **Próximas Lutas** possui **impressão personalizada** do plano.
- O backend possui superfície de API maior que a UI atual (análises, simulações, governança/qualidade/operação), indicando base pronta para expansão.

---

## 11. Resumo rápido (onboarding)

1. Suba backend (`8080`) e frontend (`4200`).
2. Abra **Status da API** para confirmar conexão e dados.
3. Consulte **Rankings** e **Eventos Anteriores**.
4. Crie um card no **Criador de Cards** e gerencie em **Cards Salvos**.
5. Em **Próximas Lutas**, escolha um evento, selecione os lutadores e defina manualmente o adversário pelo nome; depois copie ou imprima o plano.
