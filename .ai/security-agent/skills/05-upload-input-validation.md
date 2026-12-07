# Skill 05 — Validação de Entradas, SQL Injection/XSS e Segurança de Uploads

## Objetivo

Garantir validação rigorosa de toda entrada HTTP (JSON, query params, path variables, CSV e uploads multipart), eliminar qualquer vetor de **SQL Injection**, **XSS** e **Path Traversal**, proteger o tratamento global de exceções no `ApiExceptionHandler` (GlobalExceptionHandler) e blindar o envio de arquivos aos buckets privados do **Supabase Storage**.

---

## Escopo no Repositório

- Todos os `*Controller.java` e `*RequestDto.java` em `backend/sincronif-api/src/main/java/br/com/ifba/`
- `backend/sincronif-api/src/main/java/br/com/ifba/infrastructure/exception/ApiExceptionHandler.java` (GlobalExceptionHandler) e `BusinessException.java`
- Repositórios com `@Query` / `nativeQuery = true` (especialmente `MaterialClassroomRepository.java`)
- `backend/sincronif-api/src/main/java/br/com/ifba/client/SupabaseStorageWebClient.java`
- Endpoints de upload/importação: `IntegracaoIAController.java`, `MatriculaController.java`
- Frontend: `src/components/*.jsx` e `extension/`.

---

## Regras Obrigatórias de Verificação

### 1. Bean Validation em DTOs e Tratamento Limpo de Exceções
- Todo `@RequestBody` em controllers deve receber um DTO dedicado (`*PostRequestDto`, `*PutRequestDto`, `*RequestDto`) anotado com **`@Valid`** (exceto payloads `text/csv` explicitamente validados na camada de serviço).
- Conferir uso consistente das anotações **Jakarta Bean Validation** em português nos DTOs: `@NotNull`, `@NotBlank`, `@Size`, `@Email`, `@Min`, `@Max`, `@Positive`, `@Pattern`.
- Conferir no **`ApiExceptionHandler`** (`@ControllerAdvice` — GlobalExceptionHandler):
  - `BusinessException` -> HTTP `400` com `{ timestamp, status, error }`.
  - `MethodArgumentNotValidException` -> HTTP `400` com `{ timestamp, status, error, fields }`.
  - `Exception` genérica -> HTTP `500` com mensagem fixa padronizada, **nunca** expondo `ex.getMessage()`, nome de tabela/coluna SQL, versão do Hibernate ou stack trace ao cliente em produção.
  - Garantir também tratamento seguro para `HttpMessageNotReadableException`, `MaxUploadSizeExceededException` e `MethodArgumentTypeMismatchException` (retornando `400` limpo sem stack trace).

### 2. Proteção contra SQL Injection (JPA e Queries Nativas `pgvector`)
- Inspecionar todas as anotações `@Query` (JPQL e `nativeQuery = true`), especialmente em `MaterialClassroomRepository`:
  - **100% parâmetros vinculados** (`:param` com `@Param(...)`) — **zero** concatenação de strings (`+`), `String.format` ou construção dinâmica de SQL com dados de usuário.
  - Verificar cláusulas `LIMIT :limite`, `IN (:ids)` e casts `CAST(:queryEmbedding AS vector)` para garantir que o literal vetorial seja gerado apenas a partir de `double[]`/`float[]` numéricos validados (sem caracteres arbitrários) e que `limite` seja limitado em faixa segura (ex.: `1..50`).
  - Validar também que parâmetros de `Pageable` (`sort`) não permitam injeção de propriedades arbitrárias ou DoS por `size` excessivo.

### 3. Proteção contra XSS e Injeção em CSV/Frontend
- No frontend React (`src/`) e extensão Chrome (`extension/`):
  - **Proibido** usar `dangerouslySetInnerHTML`, `innerHTML`, `outerHTML`, `document.write` ou `eval`.
  - Validar URLs externas vindas do banco (`urlOriginal`, `classroomLink`, `avatarUrl`, `lattesUrl`) para aceitar apenas esquemas seguros (`https://` ou `http://`), bloqueando `javascript:` e `data:`.
- Em importações CSV (`MatriculaController` / `MatriculaService`): limitar tamanho do arquivo (ex.: 2 MB), validar cabeçalho e colunas obrigatórias, e evitar fórmulas perigosas em eventuais exportações CSV.

### 4. Segurança de Uploads para Buckets Privados do Supabase Storage
- Buckets privados cobertos pela arquitetura do projeto (conforme configuração e evoluções de segregação):
  - `sincronif-documentos` (bucket padrão), `calendarios-pdf`, `prints-suap`, `materiais-classroom`, `sincronif-materiais`, `sincronif-avatares`.
- Em todo fluxo de upload (`IntegracaoIAController`, `IntegracaoIAService`, `SupabaseStorageWebClient`):
  - **Extensão e MIME type real**: validar não apenas a extensão do nome do arquivo, mas também o `Content-Type` permitido e a assinatura binária (*magic bytes*: `%PDF-` para PDF, `\x89PNG` para PNG, `\xFF\xD8\xFF` para JPEG, `RIFF....WEBP` para WebP).
  - **Tamanho máximo**: aplicar limites em `spring.servlet.multipart.max-file-size` / `max-request-size` e validação explícita por tipo de endpoint (ex.: PDF de calendário, print SUAP, CSV).
  - **Sanitização de nome e prevenção de Path Traversal**:
    - Rejeitar `..`, `/`, `\`, `//`, bytes nulos e caracteres fora da whitelist (`BUCKET_PATTERN` e `OBJECT_PATH_PATTERN` no `SupabaseStorageWebClient`).
    - Gerar o `objectPath` no servidor (ex.: prefixo de escopo + UUID + extensão validada), nunca utilizando o `originalFilename` bruto do usuário como caminho no bucket.
  - **Acesso privado**: buckets sempre com `Public = OFF`; entrega ao cliente apenas via URL assinada temporária (`gerarUrlAssinada`) com validade curta após checagem de escopo RBAC.

---

## Checklist Rápido de Auditoria

- [ ] Todos os endpoints com `@RequestBody` possuem `@Valid` e DTOs com anotações Jakarta Validation completas?
- [ ] `ApiExceptionHandler` (GlobalExceptionHandler) nunca vaza stack trace ou detalhes internos de banco em produção?
- [ ] Todas as queries nativas (`pgvector` incluído) usam exclusivamente parâmetros vinculados (`@Param`) sem concatenação?
- [ ] Uploads validam extensão, MIME type real (*magic bytes*), tamanho máximo e sanitizam completamente o caminho do objeto contra Path Traversal?
- [ ] Buckets privados no Supabase Storage são acessados apenas server-side com URLs assinadas temporárias?
- [ ] Frontend e extensão Chrome não usam `dangerouslySetInnerHTML`/`innerHTML` e bloqueiam URLs `javascript:`?
