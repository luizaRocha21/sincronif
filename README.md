# SincronIF — Gestão Acadêmica Multi-Curso (IFBA Campus Irecê)

Sistema institucional multi-curso desenvolvido no padrão arquitetural **PRG04** para coordenação de calendários em quatro camadas, prevenção determinística de conflitos acadêmicos (RF13), recálculo em cascata de alertas de deslocamento intermunicipal com proteção LGPD (RF12), mediação docente, sincronização com Google Classroom e apoio a estudos assistido por IA com busca vetorial (`pgvector`).

---

## Arquitetura e Stack Tecnológica

| Camada | Tecnologia | Hospedagem / Caminho |
| --- | --- | --- |
| **Frontend PWA** | React 19 + Vite 8 + Tailwind CSS 4 + Service Worker | Vercel (`https://sincronif.vercel.app`) — `/src`, `/public` |
| **Backend API REST** | Java 17 + Spring Boot 3.2.5 + Maven + ModelMapper 3.0.0 + WebClient + JJWT + BCrypt | Render (`https://sincronif-api.onrender.com`) — `/backend/sincronif-api` |
| **Banco de Dados & Storage** | PostgreSQL + extensão `pgvector` (`VECTOR(768)`) + Supabase Storage | Supabase — `/database` |
| **Extensão Chrome (Fallback)** | TypeScript + Vite (Manifest V3 para Google Classroom) | `/extension` |
| **Coleção de Testes API** | Postman Collection v2.1 (32 recursos no plural, 171 requisições) | `/postman/SincronIF_API.postman_collection.json` |

---

## Estrutura do Repositório

```text
.
├── backend/sincronif-api/          # API REST Spring Boot 3.x (padrão PRG04)
│   ├── Dockerfile                  # Build multi-stage Maven + Eclipse Temurin 17
│   ├── pom.xml                     # Dependências (JPA, Validation, WebFlux, ModelMapper 3.0.0, JJWT, H2)
│   └── src/
│       ├── main/java/br/com/ifba/  # 32 controllers, 30 entidades, serviços, clientes WebClient e motor de conflitos
│       └── test/                   # Testes JUnit 5 + MockMvc + H2 (CRUD, 400, RF12, RF13, Strategies)
├── database/
│   ├── supabase_schema_sincronif.sql   # DDL completo: pgvector, 18 ENUMs, 30 tabelas e índices
│   └── supabase_seed_inicial.sql       # Seed inicial: 3 modalidades, ADS/MIND e faixas noturnas N12/N34/N56
├── extension/                      # Extensão Chrome MV3 (fallback de sincronização do Google Classroom)
├── postman/
│   └── SincronIF_API.postman_collection.json
├── public/                         # manifest.json, sw.js e ícones PWA
├── src/                            # Componentes React funcionais e camada src/services/api.js
├── render.yaml                     # Blueprint de deploy do serviço sincronif-api no Render
├── vercel.json                     # Rewrites SPA para a Vercel
└── DEPLOY_CHECKLIST.md             # Roteiro completo de implantação e verificação pós-deploy
```

---

## Padrão PRG04 e Motor Determinístico de Modalidades

A API segue estritamente as camadas `Controller -> IService/Service -> Repository` (`JpaRepository<T, Long>`), injeção exclusivamente por construtor (`private final` + `@RequiredArgsConstructor`), logging via `@Log4j2`, mapeamento DTO via `ObjectMapperUtil`, tratamento centralizado no `ApiExceptionHandler` (`BusinessException` -> `400`, `MethodArgumentNotValidException` -> `400` com `timestamp/status/error/fields`, `Exception` -> `500`) e rotas padronizadas (`/findall`, `/findbyid/{id}`, `/save`, `/update`, `/delete/{id}`).

O motor determinístico (`br.com.ifba.motorconflito.strategy`) executa sempre antes de qualquer invocação à IA e resolve as regras por modalidade via `RegraModalidadeFactory`:

| Código da Modalidade | Estratégia | Regime | Dias Letivos | Regras Principais |
| --- | --- | --- | --- | --- |
| `SUPERIOR` | `RegraSuperiorStrategy` | Semestral | 100 | Res. CONSUP/IFBA nº 23/2019: máx. 7h-aula/dia, devolução mínima 48h antes da próxima prova, alerta agregado NAPNE (LGPD). |
| `TECNICO_INTEGRADO` (alias `INTEGRADO`) | `RegraIntegradoStrategy` | Anual | 200 | 3 unidades letivas, exigência estrutural de `TurmaBase`, máx. 8h-aula/dia, intervalo mínimo 48h entre avaliações e alerta agregado NAPNE. |
| `PROEJA` | `RegraProejaStrategy` | Semestral | 100 | Jornada noturna de jovens e adultos: máx. 6h-aula/dia, intervalo mínimo 48h entre avaliações e alerta agregado NAPNE. |

---

## Configuração Rápida do Supabase (SQL + 3 Buckets)

1. **Banco de dados (SQL Editor do Supabase)** — execute nesta ordem exata:
   - `database/supabase_schema_sincronif.sql` (cria extensão `vector`, 18 ENUMs, 30 tabelas e índices).
   - `database/supabase_seed_inicial.sql` (insere `SUPERIOR` ativa, `TECNICO_INTEGRADO` e `PROEJA` inativas, cursos `ADS`/`MIND` e faixas `N12`/`N34`/`N56`).
2. **Supabase Storage (3 buckets privados, `Public bucket = OFF`)**:
   - `sincronif-documentos` — bucket padrão (`SUPABASE_STORAGE_BUCKET`) para PDFs de calendário acadêmico (RF05), prints de horário SUAP (RF07) e documentos institucionais.
   - `sincronif-materiais` — anexos e materiais didáticos sincronizados do Google Classroom (`materiais_classroom.storage_bucket_path`).
   - `sincronif-avatares` — imagens de perfil e identidade visual de usuários/cursos.

> Todos os uploads e downloads passam pelo backend (`SupabaseStorageWebClient`) com `SUPABASE_SERVICE_ROLE_KEY` e URLs assinadas temporárias, nunca expondo chaves privilegiadas no navegador.

---

## Variáveis de Ambiente

### Backend — Render (`sincronif-api`)

| Variável | Obrigatória | Exemplo / Padrão | Descrição |
| --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Sim | `prod` | Ativa `application-prod.properties` (`ddl-auto=validate`, Hikari max pool 5). |
| `PORT` | Automática | `8080` | Porta HTTP injetada pelo Render. |
| `DATABASE_URL` | Sim | `jdbc:postgresql://<host>:6543/postgres?sslmode=require&prepareThreshold=0` | URL JDBC do PostgreSQL Supabase (Transaction Pooler recomendado). |
| `DB_USERNAME` | Sim | `postgres.<project-ref>` | Usuário do banco Supabase. |
| `DB_PASSWORD` | Sim | `<segredo>` | Senha do banco Supabase. |
| `JWT_SECRET` | Sim | `<chave-aleatoria-min-32-chars>` | Segredo HMAC-SHA256 para emissão e validação de tokens JWT. |
| `JWT_EXPIRATION_MS` | Não | `86400000` | Validade do token JWT em milissegundos (padrão: 24 horas). |
| `CORS_ALLOWED_ORIGINS` | Sim | `https://sincronif.vercel.app` | Origens permitidas no CORS (separadas por vírgula). |
| `GEMINI_API_BASE_URL` | Não | `https://generativelanguage.googleapis.com/v1beta` | URL base da API REST do Gemini via `WebClient`. |
| `GEMINI_API_KEY` | Sim (IA) | `<segredo>` | Chave da API Gemini mantida exclusivamente no servidor. |
| `GEMINI_GENERATE_MODEL` | Não | `gemini-4-hydrogen` | Modelo generativo usado nas rotas `/ia/*`. |
| `GEMINI_EMBEDDING_MODEL` | Não | `gemini-embedding-2` | Modelo de embeddings vetoriais (768 dimensões). |
| `GEMINI_EMBEDDING_DIMENSIONS` | Não | `768` | Dimensão dos vetores armazenados em `pgvector`. |
| `GEMINI_TIMEOUT_SECONDS` | Não | `60` | Timeout das chamadas ao `GeminiWebClient`. |
| `CLASSROOM_API_BASE_URL` | Não | `https://classroom.googleapis.com/v1` | URL base da Google Classroom API. |
| `CLASSROOM_TIMEOUT_SECONDS` | Não | `20` | Timeout das chamadas ao `ClassroomWebClient`. |
| `SUPABASE_STORAGE_BASE_URL` | Sim (Storage) | `https://<SEU-PROJETO>.supabase.co/storage/v1` | Endpoint base do Supabase Storage. |
| `SUPABASE_SERVICE_ROLE_KEY` | Sim (Storage) | `<segredo>` | Service Role Key do Supabase (apenas server-side). |
| `SUPABASE_STORAGE_BUCKET` | Não | `sincronif-documentos` | Bucket padrão de documentos no Storage. |
| `SUPABASE_STORAGE_SIGNED_URL_EXPIRES_IN` | Não | `3600` | Validade padrão (segundos) das URLs assinadas temporárias. |
| `SUPABASE_STORAGE_TIMEOUT_SECONDS` | Não | `30` | Timeout do `SupabaseStorageWebClient`. |
| `WEBPUSH_GATEWAY_BASE_URL` | Opcional | `https://<seu-gateway-push>` | Endpoint do gateway Web Push para alertas de cutoff. |
| `WEBPUSH_VAPID_PUBLIC_KEY` | Opcional | `<chave-publica-vapid>` | Chave pública VAPID para assinaturas push PWA. |
| `WEBPUSH_VAPID_PRIVATE_KEY` | Opcional | `<chave-privada-vapid>` | Chave privada VAPID (exclusivamente server-side). |
| `WEBPUSH_VAPID_SUBJECT` | Não | `mailto:sincronif@ifba.edu.br` | Contato administrativo VAPID. |
| `WEBPUSH_GATEWAY_TOKEN` | Opcional | `<segredo>` | Token Bearer de autenticação junto ao gateway Web Push. |
| `PUSH_CUTOFF_MARGEM_MINUTOS` | Não | `30` | Antecedência do alerta de cutoff de deslocamento intermunicipal. |
| `PUSH_CUTOFF_INTERVALO_MS` | Não | `300000` | Intervalo (ms) do agendador `AlertaCutoffScheduler`. |

### Frontend — Vercel (`https://sincronif.vercel.app`)

| Variável | Obrigatória | Valor em Produção | Descrição |
| --- | --- | --- | --- |
| `VITE_API_URL` | Sim | `https://sincronif-api.onrender.com` | URL base da API REST Spring Boot consumida via `import.meta.env.VITE_API_URL`. |

---

## Execução Local e Testes

### Frontend PWA (React + Vite)
```bash
npm install
npm run dev       # http://localhost:3000
npm run build     # Build de produção em dist/
npm run lint      # Verificação de tipos TypeScript
```

### Backend API (Java 17 + Maven)
```bash
cd backend/sincronif-api
mvn test          # Executa suíte JUnit 5 + MockMvc + H2 (CRUD, 400, RF12, RF13, Strategies)
mvn spring-boot:run
```

### Coleção Postman e Testes Pós-Deploy
Importe `postman/SincronIF_API.postman_collection.json`, execute `POST {{baseUrl}}/auth/login` (que grava automaticamente `{{token}}`) e valide o checklist operacional completo em [`DEPLOY_CHECKLIST.md`](./DEPLOY_CHECKLIST.md).

---

## [Inferido] — Decisões Técnicas Inferidas (Regra 22 PRG04)

Em conformidade com a Regra 22 da disciplina PRG04, registram-se explicitamente os parâmetros e decisões arquiteturais inferidos pela equipe quando não especificados literalmente nos documentos institucionais:

1. **Nomenclatura e segregação dos 3 buckets privados no Supabase Storage**: adotados os nomes `sincronif-documentos` (bucket padrão configurável via `SUPABASE_STORAGE_BUCKET`), `sincronif-materiais` e `sincronif-avatares`, todos privados com acesso exclusivo via URLs assinadas temporárias geradas pelo `SupabaseStorageWebClient` (`SUPABASE_SERVICE_ROLE_KEY`).
2. **Limites diários de horas-aula para modalidades secundárias**: para `RegraIntegradoStrategy` (anual, 200 dias, 3 unidades, exigência de `TurmaBase`) foi inferido teto de **8 horas-aula/dia** e intervalo mínimo de **48h** entre provas da mesma oferta; para `RegraProejaStrategy` (semestral, 100 dias) foi inferido teto de **6 horas-aula/dia** (compatível com turno noturno de trabalhadores) e intervalo de **48h** entre avaliações.
3. **Aliases de resolução na `RegraModalidadeFactory`**: além dos códigos canônicos do seed SQL (`SUPERIOR`, `TECNICO_INTEGRADO`, `PROEJA`), a factory aceita os aliases `INTEGRADO` e `MEDIO_INTEGRADO` mapeados para `TECNICO_INTEGRADO`, mantendo o controle de habilitação no campus centralizado na coluna `modalidades_ensino.ativa`.
4. **Parâmetros de segurança e pool em produção**: assinatura JWT HMAC-SHA256 com expiração padrão de 24h (`86400000` ms), `spring.jpa.hibernate.ddl-auto=validate` em produção, `open-in-view=false` e pool Hikari limitado a `5` conexões para estabilidade nos planos gratuitos do Supabase e Render.
5. **Parâmetros do motor de ranqueamento e IA**: janela padrão de 30 dias (limite padrão de 15 e máximo de 50 sugestões), corte de score `>= 75` para classificação `VERDE` (demais viáveis como `AMARELO`), vetores de `768` dimensões para `pgvector` e fallback de cache estático/rede no Service Worker (`public/sw.js`).
6. **Validação de unicidade no `UsuarioService`**: verificação explícita de duplicidade de `login` e `email` antes de persistir, retornando HTTP `400` (`BusinessException`) em vez de violação bruta de constraint SQL (`500`).
