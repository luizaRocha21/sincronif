# Checklist de Deploy em Produção — SincronIF

Roteiro passo a passo para implantação completa do **SincronIF** (IFBA Campus Irecê) no **Supabase**, **Render** (`sincronif-api`) e **Vercel** (`https://sincronif.vercel.app`), incluindo validação pós-deploy e premissas `[Inferido]` conforme Regra 22 da PRG04.

---

## 1. Supabase — Banco de Dados PostgreSQL + `pgvector`

1. Crie o projeto no painel do Supabase (região recomendada: `sa-east-1` / São Paulo).
2. Abra **SQL Editor** e execute, nesta ordem exata:
   - [ ] **Passo 1 (DDL)**: cole e execute integralmente `database/supabase_schema_sincronif.sql`.
     - Confirme a criação da extensão `vector`, dos 18 tipos `ENUM`, das 30 tabelas e da coluna `materiais_classroom.embedding_vetorial VECTOR(768)`.
   - [ ] **Passo 2 (Seed Inicial)**: cole e execute integralmente `database/supabase_seed_inicial.sql`.
     - Confirme que `modalidades_ensino` contém `SUPERIOR` (`ativa = TRUE`), `TECNICO_INTEGRADO` (`ativa = FALSE`) e `PROEJA` (`ativa = FALSE`).
     - Confirme que `cursos` contém `SUP-ADS` (`ADS`) e `SUP-MIND` (`MIND`).
     - Confirme que `faixas_horario_campus` contém `N12` (17:20–18:50), `N34` (18:50–20:20) e `N56` (20:30–22:00).
3. Verifique rapidamente no SQL Editor:
   ```sql
   SELECT extname FROM pg_extension WHERE extname = 'vector';
   SELECT codigo, regime_padrao, ativa FROM modalidades_ensino ORDER BY id;
   SELECT codigo, sigla, turno_padrao FROM cursos ORDER BY id;
   SELECT codigo, hora_inicio, hora_fim FROM faixas_horario_campus ORDER BY ordem;
   ```
4. Obtenha a string JDBC em **Project Settings -> Database -> Connection String (Transaction Pooler, porta 6543)**:
   ```text
   jdbc:postgresql://<POOLER_HOST>:6543/postgres?sslmode=require&prepareThreshold=0
   ```

---

## 2. Supabase Storage — Criação dos 3 Buckets Privados

Acesse **Storage -> New bucket** e crie os **3 buckets privados** abaixo (deixe **Public bucket DESMARCADO** em todos):

| # | Nome do Bucket | Visibilidade | Limite sugerido | MIME types recomendados | Finalidade |
| --- | --- | --- | --- | --- | --- |
| 1 | `sincronif-documentos` | Privado (`OFF`) | 15 MB | `application/pdf`, `image/png`, `image/jpeg`, `image/webp`, `text/csv` | Bucket padrão (`SUPABASE_STORAGE_BUCKET`): PDFs de calendário acadêmico (RF05), prints de horário SUAP (RF07) e documentos institucionais. |
| 2 | `sincronif-materiais` | Privado (`OFF`) | 20 MB | `application/pdf`, `application/vnd.openxmlformats-officedocument.*`, `text/plain` | Materiais didáticos e anexos sincronizados do Google Classroom (`materiais_classroom.storage_bucket_path`). |
| 3 | `sincronif-avatares` | Privado (`OFF`) | 2 MB | `image/png`, `image/jpeg`, `image/webp` | Imagens de perfil de usuários e ativos visuais dos cursos. |

- [ ] Bucket `sincronif-documentos` criado como privado.
- [ ] Bucket `sincronif-materiais` criado como privado.
- [ ] Bucket `sincronif-avatares` criado como privado.
- [ ] Copie em **Project Settings -> API**:
  - `Project URL` -> montar `SUPABASE_STORAGE_BASE_URL=https://<SEU-PROJETO>.supabase.co/storage/v1`
  - `service_role` key -> configurar em `SUPABASE_SERVICE_ROLE_KEY` **exclusivamente no Render** (nunca no frontend/Vercel).

---

## 3. Render — Deploy da API Spring Boot (`sincronif-api`)

1. Conecte o repositório Git no Render usando `render.yaml` (serviço Docker `sincronif-api`, `rootDir: backend/sincronif-api`, `dockerfilePath: ./Dockerfile`).
2. Configure todas as variáveis de ambiente no painel do Render (**Environment -> Environment Variables**):

| Variável | Valor / Formato | Obrigatória |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` | Sim |
| `DATABASE_URL` | `jdbc:postgresql://<POOLER_HOST>:6543/postgres?sslmode=require&prepareThreshold=0` | Sim |
| `DB_USERNAME` | `postgres.<project-ref>` | Sim |
| `DB_PASSWORD` | `<senha-banco-supabase>` | Sim |
| `JWT_SECRET` | `<string-aleatoria-forte-min-32-chars>` | Sim |
| `JWT_EXPIRATION_MS` | `86400000` | Não (default `86400000`) |
| `CORS_ALLOWED_ORIGINS` | `https://sincronif.vercel.app` | Sim |
| `GEMINI_API_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta` | Sim |
| `GEMINI_API_KEY` | `<chave-api-gemini>` | Sim (rotas `/ia/*` e busca semântica) |
| `GEMINI_GENERATE_MODEL` | `gemini-4-hydrogen` | Não |
| `GEMINI_EMBEDDING_MODEL` | `gemini-embedding-2` | Não |
| `GEMINI_EMBEDDING_DIMENSIONS` | `768` | Não |
| `GEMINI_TIMEOUT_SECONDS` | `60` | Não |
| `CLASSROOM_API_BASE_URL` | `https://classroom.googleapis.com/v1` | Sim |
| `CLASSROOM_TIMEOUT_SECONDS` | `20` | Não |
| `SUPABASE_STORAGE_BASE_URL` | `https://<SEU-PROJETO>.supabase.co/storage/v1` | Sim |
| `SUPABASE_SERVICE_ROLE_KEY` | `<supabase-service-role-key>` | Sim |
| `SUPABASE_STORAGE_BUCKET` | `sincronif-documentos` | Não (default `sincronif-documentos`) |
| `SUPABASE_STORAGE_SIGNED_URL_EXPIRES_IN` | `3600` | Não |
| `SUPABASE_STORAGE_TIMEOUT_SECONDS` | `30` | Não |
| `WEBPUSH_GATEWAY_BASE_URL` | `https://<seu-gateway-webpush>` | Opcional (necessário se ativar Web Push) |
| `WEBPUSH_VAPID_PUBLIC_KEY` | `<chave-publica-vapid>` | Opcional |
| `WEBPUSH_VAPID_PRIVATE_KEY` | `<chave-privada-vapid>` | Opcional |
| `WEBPUSH_VAPID_SUBJECT` | `mailto:sincronif@ifba.edu.br` | Não |
| `WEBPUSH_GATEWAY_TOKEN` | `<token-gateway-webpush>` | Opcional |
| `PUSH_CUTOFF_MARGEM_MINUTOS` | `30` | Não |
| `PUSH_CUTOFF_INTERVALO_MS` | `300000` | Não |

- [ ] Build Docker concluído sem erros (`mvn clean package -DskipTests -B`).
- [ ] Logs de boot exibem `Started SincronIfApplication`, `Hibernate ddl-auto=validate` aprovado e `RegraModalidadeFactory inicializada com 3 estratégia(s): [SUPERIOR, TECNICO_INTEGRADO, PROEJA]`.

---

## 4. Vercel — Deploy do Frontend PWA (`https://sincronif.vercel.app`)

1. Importe o repositório na Vercel com raiz `.`, Framework Preset `Vite`, Build Command `npm run build` e Output Directory `dist` (`vercel.json` já configura o rewrite SPA para `/index.html`).
2. Configure a variável de ambiente em **Project Settings -> Environment Variables**:

| Variável | Ambiente | Valor |
| --- | --- | --- |
| `VITE_API_URL` | Production (e Preview) | `https://sincronif-api.onrender.com` |

- [ ] Nenhuma chave secreta (`GEMINI_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `JWT_SECRET`, `DB_PASSWORD`) foi cadastrada na Vercel.
- [ ] Deploy concluído e acessível em `https://sincronif.vercel.app`.

---

## 5. Testes Pós-Deploy

### 5.1. Suíte Automatizada Local / CI (JUnit 5 + MockMvc + H2)
```bash
cd backend/sincronif-api
mvn test
```
- [ ] `UsuarioControllerTest` (CRUD 201/200/204 + erros 400 com `fields` + login duplicado 400).
- [ ] `RecalculoCascataRf12IntegrationTest` (recálculo em cascata `NEGADA`/`ASSINCRONA` e reversão).
- [ ] `MotorConflitoRf13IntegrationTest` (severidade `MODERADA`/`CRITICA`, multi-curso, Camada 4 sem vazar título LGPD, NAPNE, 7h/dia e 48h).
- [ ] `RegraSuperiorStrategyTest` e `RegraModalidadeFactoryEStrategiasTest` (`SUPERIOR`, `TECNICO_INTEGRADO`, `PROEJA`).

### 5.2. Smoke Tests HTTP na API em Produção (`https://sincronif-api.onrender.com`)

1. **Modalidades, Cursos e Faixas (HTTP 200 com `content` paginado)**:
   ```bash
   curl -i "https://sincronif-api.onrender.com/modalidades/findall?page=0&size=10"
   curl -i "https://sincronif-api.onrender.com/cursos/findall?page=0&size=10"
   curl -i "https://sincronif-api.onrender.com/faixas-horario/findall?page=0&size=10"
   ```
   - [ ] Retornou `200 OK` com `SUPERIOR`, `TECNICO_INTEGRADO`, `PROEJA`, `ADS`, `MIND`, `N12`, `N34`, `N56`.

2. **Validação Bean Validation PRG04 (HTTP 400 com `fields`)**:
   ```bash
   curl -i -X POST "https://sincronif-api.onrender.com/usuarios/save" \
     -H "Content-Type: application/json" \
     -d '{"login":"ab","email":"invalido","hashAcesso":"123","nomeCompleto":""}'
   ```
   - [ ] Retornou `400 Bad Request` contendo `timestamp`, `status: 400`, `error` e objeto `fields`.

3. **Cadastro do primeiro `SUPER_ADMIN`, Login JWT e Validação de Token**:
   ```bash
   curl -i -X POST "https://sincronif-api.onrender.com/usuarios/save" \
     -H "Content-Type: application/json" \
     -d '{
       "login":"admin.irece",
       "email":"admin.irece@ifba.edu.br",
       "hashAcesso":"TroqueEstaSenha#2026",
       "nomeCompleto":"Coordenação Geral SincronIF",
       "papelPrincipal":"SUPER_ADMIN",
       "ativo":true
     }'

   curl -s -X POST "https://sincronif-api.onrender.com/auth/login" \
     -H "Content-Type: application/json" \
     -d '{"loginOuEmail":"admin.irece","senha":"TroqueEstaSenha#2026"}'
   ```
   - [ ] `POST /usuarios/save` retornou `201 Created` sem expor `hashAcesso`.
   - [ ] `POST /auth/login` retornou `200 OK` com `token` JWT válido.
   - [ ] `GET /auth/validar` com `Authorization: Bearer <TOKEN>` retornou `200 OK` e escopos do usuário.

4. **Validação de CORS para a Vercel**:
   ```bash
   curl -i -X OPTIONS "https://sincronif-api.onrender.com/cursos/findall" \
     -H "Origin: https://sincronif.vercel.app" \
     -H "Access-Control-Request-Method: GET"
   ```
   - [ ] Resposta contém `Access-Control-Allow-Origin: https://sincronif.vercel.app`.

5. **Coleção Postman**:
   - [ ] Importe `postman/SincronIF_API.postman_collection.json`.
   - [ ] Confirme `{{baseUrl}} = https://sincronif-api.onrender.com`.
   - [ ] Execute `POST /auth/login` e valide o preenchimento automático de `{{token}}`.
   - [ ] Execute fluxos de `sessoes-aula/alterar-status` (RF12), `motor-conflito/detectar` (RF13), `ia/extrair-calendario-pdf` (Storage + Gemini) e `materiais-classroom/busca-semantica` (`pgvector`).

### 5.3. Validação do Frontend PWA (`https://sincronif.vercel.app`)
- [ ] Login funcional na interface e persistência da sessão JWT.
- [ ] Carregamento do Calendário em 4 Camadas sem erros de CORS no console.
- [ ] `https://sincronif.vercel.app/manifest.json` e `https://sincronif.vercel.app/sw.js` respondem `200 OK` (PWA instalável).
- [ ] Recarregar rotas internas diretamente no navegador funciona sem `404` (`vercel.json`).

---

## 6. [Inferido] — Premissas e Itens Inferidos (Regra 22 PRG04)

Conforme a **Regra 22 da PRG04**, documentam-se abaixo os pontos inferidos para operacionalizar o deploy em produção:

1. **Segregação em 3 buckets privados no Supabase Storage**: inferida a criação dos buckets `sincronif-documentos` (padrão via `SUPABASE_STORAGE_BUCKET`), `sincronif-materiais` e `sincronif-avatares`, todos configurados como privados com acesso exclusivo via URLs assinadas temporárias geradas pelo backend (`SupabaseStorageWebClient`).
2. **Transaction Pooler Supabase + `prepareThreshold=0`**: inferido o uso da porta `6543` com `sslmode=require&prepareThreshold=0` e `spring.datasource.hikari.maximum-pool-size=5` para compatibilidade com PgBouncer do Supabase e limites de conexão do Free Tier do Render.
3. **Variável `WEBPUSH_GATEWAY_BASE_URL` em produção**: como o `application-prod.properties` lê `${WEBPUSH_GATEWAY_BASE_URL}` sem default, caso o gateway Web Push ainda não esteja provisionado na primeira subida, defina um placeholder interno (ex.: `https://push.sincronif.internal`) até ativar o serviço push real.
4. **Provisionamento inicial do `SUPER_ADMIN`**: inferido o bootstrap via `POST /usuarios/save` (que gera automaticamente hash BCrypt em `UsuarioService`) seguido de revogação/restrição de cadastro aberto conforme política institucional do campus.
5. **Regras normativas padrão de `RegraIntegradoStrategy` e `RegraProejaStrategy`**: inferidos os tetos diários de `8h-aula/dia` (Técnico Integrado — anual, 200 dias, 3 unidades, obrigatório vínculo `TurmaBase`) e `6h-aula/dia` (PROEJA — semestral, 100 dias), mantendo devolução mínima de `48h` e alerta agregado `NAPNE` sem PII (LGPD).
