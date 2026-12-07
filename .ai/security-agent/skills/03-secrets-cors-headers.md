# Skill 03 — Gestão de Segredos, Variáveis de Ambiente, CORS e Cabeçalhos HTTP

## Objetivo

Impedir vazamento de credenciais em código-fonte, bundles de frontend ou logs de deploy, além de garantir blindagem HTTP adequada entre o backend no **Render** (`sincronif-api`), o frontend PWA na **Vercel** (`https://sincronif.vercel.app`) e os serviços do **Supabase**.

---

## Escopo no Repositório

- Raiz: `.gitignore`, `.env.example`, `render.yaml`, `vercel.json`, `index.html`, `public/sw.js`
- Frontend: `src/` (especialmente `src/services/api.js` e `src/components/*.jsx`) e `extension/`
- Backend: `backend/sincronif-api/src/main/resources/application.properties`, `application-prod.properties`, `backend/sincronif-api/src/main/java/br/com/ifba/infrastructure/config/CorsConfig.java` e clientes em `br.com.ifba.client/`.

---

## Regras Obrigatórias de Verificação

### 1. Segregação Estrita de Segredos (Zero Chaves Privadas no Cliente)
- As seguintes variáveis são **estritamente server-side** (apenas no Render / ambiente do backend Spring Boot):
  - `GEMINI_API_KEY`
  - `SUPABASE_SERVICE_ROLE_KEY`
  - `JWT_SECRET`
  - `DB_PASSWORD` (e credenciais dentro de `DATABASE_URL`)
  - `WEBPUSH_VAPID_PRIVATE_KEY` e `WEBPUSH_GATEWAY_TOKEN`
- **Verificações obrigatórias**:
  - Nenhuma dessas chaves pode aparecer em `src/`, `public/`, `extension/`, `index.html`, `vercel.json` ou prefixada com `VITE_*` (no Vite, qualquer `VITE_*` é embutida em texto plano no bundle JS entregue ao navegador).
  - No frontend (`src/`), a única variável de ambiente de integração com o backend deve ser `import.meta.env.VITE_API_URL`.
  - Nenhuma chave real, token, senha ou `service_role` pode estar hardcoded em arquivos `.java`, `.properties`, `.yaml`, `.ts`, `.tsx`, `.jsx` ou `.sql`.

### 2. Higiene de `.gitignore` e `.env.example`
- `.gitignore` na raiz deve ignorar explicitamente `.env`, `.env.local`, `.env*` (com exceção controlada `!.env.example`), `node_modules/`, `dist/` e `backend/sincronif-api/target/`.
- `.env.example` deve conter **apenas** nomes de variáveis e placeholders inofensivos (nunca chaves reais, URLs com senhas embutidas ou tokens de teste reais).
- `render.yaml` deve usar `sync: false` para todos os segredos (`DATABASE_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `GEMINI_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, etc.), nunca valores literais.

### 3. Configuração Restrita de CORS (`CorsConfig`)
- `CORS_ALLOWED_ORIGINS` em produção deve restringir explicitamente à origem oficial (`https://sincronif.vercel.app`), sem wildcard `"*"` combinado com `allowCredentials(true)`.
- Métodos permitidos limitados aos utilizados pela API (`GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`) e cabeçalhos explicitamente controlados (`Authorization`, `Content-Type`, `Accept`).
- Evitar `allowedOriginPatterns("*")` em produção.

### 4. Cabeçalhos de Segurança HTTP e Cache de Dados Autenticados
- Verificar a presença e configuração adequada de cabeçalhos de proteção no backend (filtro servlet/Spring) e/ou `vercel.json`:
  - `X-Content-Type-Options: nosniff` (evita MIME sniffing).
  - `X-Frame-Options: DENY` ou `SAMEORIGIN` (mitiga Clickjacking; ajustar conforme necessidade de embed controlado).
  - `Referrer-Policy: strict-origin-when-cross-origin` (evita vazamento de paths/tokens em referrers).
  - `Permissions-Policy` restritiva para recursos não utilizados.
  - `Cache-Control: no-store` para respostas autenticadas com dados pessoais/acadêmicos (ex.: `/auth/*`, `/estudantes/*`, `/eventos-pessoais/*`, `/motor-conflito/*`), evitando cache compartilhado indevido no navegador ou no Service Worker (`public/sw.js`).
- Conferir no `public/sw.js` que respostas da API autenticada (`Authorization` header ou rotas privadas) **não** sejam gravadas em cache offline de forma compartilhada.

---

## Checklist Rápido de Auditoria

- [ ] Busca em `src/` e `extension/` retorna zero ocorrências de `GEMINI_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `JWT_SECRET`, `DB_PASSWORD` ou `VITE_*KEY`/`VITE_*SECRET`?
- [ ] `.gitignore` bloqueia `.env`, `.env.local`, `node_modules/`, `dist/` e `backend/sincronif-api/target/`?
- [ ] `.env.example`, `application*.properties` e `render.yaml` possuem zero credenciais reais hardcoded?
- [ ] `CorsConfig` lê `app.cors.allowed-origins` e bloqueia wildcard `"*"` com credenciais?
- [ ] Cabeçalhos `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy` e `Cache-Control: no-store` (rotas autenticadas) estão previstos/ativos?
- [ ] `public/sw.js` não faz cache indevido de respostas autenticadas com PII?
