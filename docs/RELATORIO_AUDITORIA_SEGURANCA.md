# Relatório de Auditoria de Segurança — SincronIF

- **Agente Executor:** SincronIF Security Guardian (`.ai/security-agent/AGENT.md`)
- **Skills Aplicadas:** `01-rbac-jwt-idor.md`, `02-lgpd-privacidade-academica.md`, `03-secrets-cors-headers.md`, `04-rag-gemini-ai-security.md`, `05-upload-input-validation.md`
- **Escopo Auditado:** `backend/sincronif-api/src/`, `src/`, `public/sw.js`, `extension/`, `render.yaml`, `vercel.json`, `.env.example`, `.gitignore` e propriedades Spring Boot (`application.properties` / `application-prod.properties`)
- **Modo de Execução:** Somente leitura e diagnóstico (nenhum arquivo Java, TypeScript/JS, SQL ou de configuração foi alterado nesta etapa)

---

## 1. Resumo Executivo por Skill (01 a 05)

Foram identificados **20 achados reais** no repositório, distribuídos em **4 Críticos**, **4 Altos**, **8 Médios** e **4 Baixos**, além de um conjunto sólido de controles já implementados corretamente (detalhados na Seção 4).

| Skill | Domínio Auditado | Crítico | Alto | Médio | Baixo | Total | Avaliação Geral |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| **01** | RBAC por Escopo, JWT e IDOR | 2 | 2 | 1 | 0 | **5** | **Crítico** — Autenticação JWT aplicada apenas de forma pontual (10 de 32 controllers); 22 controllers e 5 grupos de rotas `GET` estão expostos sem autenticação. |
| **02** | LGPD e Privacidade Acadêmica | 1 | 0 | 0 | 1 | **2** | **Crítico** — Camada 4, RF14 e alertas agregados NAPNE estão bem protegidos, mas `/estudantes/findall` e `/findbyid/{id}` expõem `acompanhamentoNapne` e rotina de deslocamento sem autenticação/RBAC. |
| **03** | Segredos, Variáveis, CORS e Cabeçalhos HTTP | 0 | 1 | 3 | 1 | **5** | **Alto** — Zero segredos vazados no frontend ou no repositório, mas há lacunas em CORS, cabeçalhos HTTP de segurança, cache do Service Worker e declaração de variáveis no `render.yaml`. |
| **04** | Segurança de IA Generativa (Gemini) e RAG (`pgvector`) | 1 | 1 | 1 | 0 | **3** | **Crítico** — Proxy server-side e motor determinístico estão conformes, mas o fluxo RF07 (print SUAP) cria matrículas oficiais sem revisão humana/escopo de curso e o RAG permite escrita por estudantes. |
| **05** | Validação de Entradas, SQLi/XSS e Uploads | 0 | 0 | 3 | 2 | **5** | **Médio** — Zero SQLi, zero XSS no frontend e boa validação de *magic bytes* em uploads; ajustes pendentes no `ApiExceptionHandler`, validação de `storageBucketPath` e limites de paginação. |
| **Total** | **Consolidado Geral** | **4** | **4** | **8** | **4** | **20** | **Ação prioritária recomendada antes da exposição pública com dados reais.** |

---

## 2. Tabela Consolidada de Achados

| ID | Skill | Arquivo e Linha Aprox. | Severidade | Evidência Encontrada no Código | Correção Recomendada (Compatível com PRG04) |
| :--- | :---: | :--- | :---: | :--- | :--- |
| **SEC-01** | 01 | `UsuarioController.java:46-117`, `PerfilEstudanteController.java:51-165`, `VinculoAdminCursoController.java`, `MandatoDAController.java`, `AuditoriaLogController.java:44-79`, `MatriculaController.java:60-211`, `SessaoAulaController.java:59-179`, `AssinaturaPushController.java:48-126` (+ 14 controllers acadêmicos) | **CRÍTICO** | 22 de 32 controllers não exigem `Authorization: Bearer` nem possuem filtro/interceptor JWT global. Qualquer cliente anônimo pode criar `SUPER_ADMIN`, atribuir `ADMIN_CURSO`/`MandatoDA`, importar CSV, alterar sessões RF12, cadastrar push para terceiros e ler logs de auditoria. | Criar `JwtAuthenticationInterceptor` (`HandlerInterceptor` em `br.com.ifba.infrastructure.security`) protegendo todas as rotas por padrão (exceto `/auth/login`), propagar `usuarioAutenticadoId` e aplicar `ScopedRbacService` em cada `*Service`. |
| **SEC-02** | 01 | `MaterialClassroomController.java:60-95`, `NegociacaoConflitoController.java:64-98`, `SolicitacaoReposicaoController.java:57-95`, `AcordoLiberacaoController.java:64-102`, `EventoAcademicoController.java:71-138` | **CRÍTICO** | Endpoints `GET /findall`, `GET /findbyid/{id}` e `GET /eventos-academicos/camada-2b/{cursoId}` executam sem cabeçalho `Authorization` e sem filtragem por cursos autorizados, embora `save/update/delete` nos mesmos controllers validem JWT. | Exigir JWT nas rotas `GET` desses 5 controllers e filtrar listagens/consultas no respectivo `*Service` usando `scopedRbacService.obterCursosPermitidos(...)` e `validarAcessoAoCurso(...)`. |
| **SEC-03** | 01 | `ScopedRbacService.java:52-86` (linhas 62-63 e 80-85) | **ALTO** | `validarPapelEEscopoCurso` valida o `papelPrincipal` global separadamente de `possuiAcessoAoCurso(usuarioId, cursoId)` (que aceita qualquer vínculo: admin, docente, DA ou estudante). Um `ADMIN_CURSO` de ADS matriculado ou vinculado como estudante/docente em MIND passa na checagem administrativa para MIND. | Verificar o vínculo específico correspondente a cada papel permitido no `cursoId` informado (ex.: `ADMIN_CURSO` exige `possuiPermissaoAdminCurso(uid, cursoId)`; `DOCENTE` exige `possuiPermissaoDocenteNoCurso`; `MEMBRO_DA` exige `possuiMandatoDaVigente`). |
| **SEC-04** | 01 | `MaterialClassroomService.java:132-148`, `NegociacaoConflitoService.java:145-160, 185-208`, `SolicitacaoReposicaoService.java:145-169`, `AcordoLiberacaoService.java:168-192` | **ALTO** | Em `MaterialClassroomService.update`, o RBAC valida apenas a nova `ofertaDisciplinaId`, sem validar `existente.getOfertaDisciplinaId()`. Nos 3 serviços de `reposicao`, `update` valida apenas o `cursoId` antigo e não valida o novo `cursoId`. Em `NegociacaoConflitoService.save`, `eventoConflitante` tem status alterado sem validar escopo sobre seu curso. | Validar RBAC na entidade de origem e no destino (ou tornar `cursoId`/`ofertaDisciplinaId` imutáveis em `update`), replicando o padrão de `EventoAcademicoService.update` (linhas 248 e 254), e checar permissão sobre `eventoConflitante.getCursoId()`. |
| **SEC-05** | 01 | `AuthService.java:53-61`, `AuthController.java:69-75` | **MÉDIO** | `AuthService.autenticar` verifica `usuario.getAtivo()` e lança `"Conta de usuário inativa."` antes de validar a senha BCrypt (permitindo enumeração de contas inativas). `AuthController.extrairIpCliente` confia diretamente no cabeçalho `X-Forwarded-For` enviado pelo cliente, permitindo falsificação de IP na auditoria. | Verificar a senha antes da checagem de status (retornando mensagem uniforme para credencial inválida) e habilitar `server.forward-headers-strategy=framework` usando `request.getRemoteAddr()`. |
| **SEC-06** | 02 | `PerfilEstudanteController.java:51-60, 107-112`; `PerfilEstudanteGetResponseDto.java:43-64` | **CRÍTICO** | As rotas `/estudantes/findall`, `/findbyid/{id}`, `/save`, `/update` e `/delete/{id}` não exigem JWT/RBAC e retornam `PerfilEstudanteGetResponseDto` completo com `acompanhamentoNapne` (dado sensível LGPD), `cidadeResidencia`, `horarioSaidaCasa`, `meioTransporte` e `janelasEstudoJson`, permitindo contornar `/consulta-docente`. | Proteger todas as rotas de `PerfilEstudanteController` com JWT + `ScopedRbacService`; restringir o DTO completo a `SUPER_ADMIN`, `ADMIN_CURSO` (no escopo do curso) e ao próprio titular (`/estudantes/meu-perfil`); bloquear `DOCENTE` nas rotas completas e escopar `/consulta-docente` por curso. |
| **SEC-07** | 02 | `PerfilEstudanteService.java:82`, `UsuarioService.java:42` | **BAIXO** | `log.info` grava `matriculaSuap` e `login` em texto plano nos logs operacionais, enquanto demais operações registram apenas IDs numéricos. | Substituir identificadores pessoais nos logs `@Log4j2` por IDs técnicos (`perfilId`, `usuarioId`, `cursoId`). |
| **SEC-08** | 03 | `CorsConfig.java:21-27` | **ALTO** | `allowedOrigins.split(",")` não aplica `.trim()` em cada origem, usa `.allowedOriginPatterns(origins)` sem rejeitar wildcard `"*"`, e combina `.allowedHeaders("*")` com `.allowCredentials(true)`. | Normalizar origens com `.trim()`, validar ausência de `"*"` quando `allowCredentials(true)`, usar `.allowedOrigins(...)` e restringir `.allowedHeaders("Authorization", "Content-Type", "Accept", "X-Google-Access-Token")`. |
| **SEC-09** | 03 | `backend/sincronif-api/src/main/java/br/com/ifba/infrastructure/config/` (ausente); `vercel.json:1-9` | **MÉDIO** | Ausência de filtro de cabeçalhos de segurança HTTP (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`) no backend e no `vercel.json`, e ausência de `Cache-Control: no-store` em respostas autenticadas. | Criar `SecurityHeadersFilter` (`OncePerRequestFilter` em `infrastructure/config`) aplicando os cabeçalhos defensivos e `Cache-Control: no-store` para rotas autenticadas; adicionar bloco `"headers"` no `vercel.json`. |
| **SEC-10** | 03 | `public/sw.js:79-91, 133-155` | **MÉDIO** | O Service Worker grava respostas de rotas de API (incluindo `/alertas-deslocamento/findall` e `/sessoes-aula/findall`) no cache `sincronif-grade-api-v1` sem verificar `Authorization` nem `Cache-Control: no-store`/`private`, e o logout não limpa automaticamente o cache. | Impedir cache no `public/sw.js` quando `response.headers.get("Cache-Control")` contiver `no-store`/`private` ou para rotas autenticadas sensíveis, e disparar mensagem `LIMPAR_CACHE_GRADE` ao SW dentro de `AuthContext.sair()`. |
| **SEC-11** | 03 | `render.yaml:8-24`, `.env.example:1-23`, `application-prod.properties:15,25,33,36-40`, `JwtService.java:125-130` | **MÉDIO** | `render.yaml` omite variáveis obrigatórias de produção (`JWT_SECRET`, `GEMINI_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `WEBPUSH_GATEWAY_BASE_URL` e chaves VAPID). `.env.example` não lista `JWT_SECRET`, `DATABASE_URL`, `DB_USERNAME`, `DB_PASSWORD`. `JwtService` não exige comprimento mínimo (>= 32 chars) em produção. | Declarar todas as variáveis sensíveis com `sync: false` em `render.yaml`, completar `.env.example` com placeholders vazios e validar comprimento mínimo de `JWT_SECRET` na inicialização em produção. |
| **SEC-12** | 03 | `extension/popup.ts:48-50, 291, 341-352` | **BAIXO** | `obterStorageSessao()` faz fallback para `chrome.storage.local` (persistido em disco) e `handleSincronizarClick` trafega `sessaoAtual.token` para o `contentScript` rodando na aba `classroom.google.com`. | Coletar apenas o snapshot estruturado no `contentScript` e executar o `POST /classroom/extensao/sincronizar` com o JWT diretamente no `popup.ts` (ou background worker), mantendo o token fora da página externa. |
| **SEC-13** | 04 | `IntegracaoIAService.java:379-443` | **CRÍTICO** | No fluxo RF07 (`extrairPrintSuap`), a saída JSON da IA aciona `localizarOfertaOficial(diarioSuap)` sem validar se `oferta.getCursoId().equals(perfilEstudante.getCursoId())` e grava diretamente `Matricula` oficial (`INTEGRACAO_SUAP`, `CURSANDO`) sem confirmação humana. Um print adulterado (ou com prompt injection na imagem) pode matricular o estudante em disciplinas de outros cursos. | Validar `oferta.getCursoId().equals(perfilEstudante.getCursoId())` (ou regra explícita de optativa autorizada) e exigir etapa de confirmação/revisão (ou gravar apenas rascunho `PRINT_SUAP_LOCAL` pendente de conciliação oficial). |
| **SEC-14** | 04 | `SyncClassroomService.java:102, 153, 163-178, 238-260`; `IntegracaoIAService.java:122-137, 1731-1740, 1939-1941, 1983-2003` | **ALTO** | `SyncClassroomService` autoriza `ESTUDANTE` (via `validarAcessoAoCurso`) a inserir/sobrescrever registros compartilhados em `materiais_classroom` usados no RAG da turma (risco de envenenamento de RAG / Indirect Prompt Injection). Nos prompts, `topicoFoco` é concatenado fora de tags XML, conteúdos não confiáveis não escapam `</...>` e as `SYSTEM_INSTRUCTION` de RF05/RF07 não têm diretiva anti-injection explícita. | Restringir escrita/sincronização em `materiais_classroom` a `SUPER_ADMIN`, `ADMIN_CURSO` e `DOCENTE`; encapsular `topicoFoco` em tag XML; sanitizar `<`/`>` em dados não confiáveis antes da interpolação nos prompts; reforçar diretiva anti-injection nas `SYSTEM_INSTRUCTION` de RF05 e RF07. |
| **SEC-15** | 04 | `MaterialClassroomService.java:209-233`, `IntegracaoIAService.java:807` | **MÉDIO** | Na busca semântica RAG e no guia de revisão (`gerarGuiaRevisao`), o escopo para `ESTUDANTE` filtra por `cursoId` em vez de ofertas nas quais o estudante possui matrícula ativa (`CURSANDO`), embora `MaterialClassroomRepository.buscarSemanticaPorOfertas(...)` (linhas 145-172) já exista. | Quando o usuário autenticado for `ESTUDANTE`, resolver suas ofertas com status `CURSANDO` via `MatriculaRepository` e consultar via `buscarSemanticaPorOfertas`, validando matrícula ativa se `ofertaDisciplinaId` for informado. |
| **SEC-16** | 05 | `ApiExceptionHandler.java:23-84` | **MÉDIO** | Apenas `BusinessException`, `MethodArgumentNotValidException` e `Exception` são tratados. Erros de cliente (`HttpMessageNotReadableException`, `MaxUploadSizeExceededException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`) caem no handler genérico e retornam HTTP `500`. | Adicionar `@ExceptionHandler` no `ApiExceptionHandler` para essas exceções, retornando HTTP `400` (ou `413` para upload excedido) com mensagem limpa em português no padrão `{ timestamp, status, error }`. |
| **SEC-17** | 05 | `SyncClassroomService.java:174, 253, 441-445`; `MaterialClassroomService.java:270-311` | **MÉDIO** | `storageBucketPath` vindo de DTOs externos é persistido em `MaterialClassroom` sem validação contra Path Traversal (`..`, `//`, `/` inicial ou caracteres inválidos), ao contrário da validação já existente em `SupabaseStorageWebClient.validarObjectPath`. | Validar `storageBucketPath` com regex whitelist (`^[A-Za-z0-9][A-Za-z0-9._/-]{0,254}$`, sem `..`/`//`) em `MaterialClassroomService` e `SyncClassroomService` (ou ignorar valor arbitrário vindo da extensão). |
| **SEC-18** | 05 | `application.properties`, `application-prod.properties` (sem `max-page-size`); controllers paginados com `Pageable` | **MÉDIO** | Não há teto configurado para `spring.data.web.pageable.max-page-size`, permitindo requisições com `?size=100000` (risco de DoS de memória/banco), e `?sort=campoInexistente` lança `PropertyReferenceException` retornando `500`. | Configurar `spring.data.web.pageable.max-page-size=100` e `default-page-size=20` nas properties, e tratar `PropertyReferenceException` como HTTP `400` no `ApiExceptionHandler`. |
| **SEC-19** | 05 | `IntegracaoIAController.java:65-88, 107-130`; `IntegracaoIAService.java:217-218, 309-310`; `application-prod.properties:26` | **BAIXO** | `IntegracaoIAController` não valida `Content-Type` HTTP do `MultipartFile` na borda (delegando toda validação aos *magic bytes* no Service), e ambos os fluxos (`extrairCalendarioPdf` e `extrairPrintSuap`) gravam no bucket padrão único (`sincronif-documentos`) em vez dos 3 buckets segregados previstos no deploy. | Validar `Content-Type` esperado na borda do controller como defesa em profundidade e parametrizar buckets dedicados (`calendarios-pdf`, `prints-suap`, `materiais-classroom`) via `application.properties`. |
| **SEC-20** | 05 | `MatriculaController.java:203-211`; `MatriculaService.java:152-158, 455-460` | **BAIXO** | `MatriculaService.importarLoteCsv` limita o tamanho usando `csvConteudo.length()` (caracteres UTF-16, não bytes UTF-8) e `sanitizarTexto` remove apenas caracteres de controle (`\p{Cntrl}`), sem proteção preventiva contra prefixos de fórmula (`=`, `+`, `-`, `@`) em caso de reexportação CSV. | Verificar o tamanho em bytes UTF-8 (`getBytes(StandardCharsets.UTF_8).length`) e sanitizar/rejeitar prefixos de fórmula em campos textuais importados (`nome`, `diario_suap`). |

---

## 3. Detalhamento Técnico dos Achados Críticos e Altos

### `[CRÍTICO]` SEC-01 — 22 de 32 controllers REST sem autenticação JWT nem RBAC
- **Skill de Referência:** `01-rbac-jwt-idor.md`
- **Localização:** `UsuarioController.java:46-117`, `PerfilEstudanteController.java:51-165`, `VinculoAdminCursoController.java`, `MandatoDAController.java`, `AuditoriaLogController.java:44-79`, `MatriculaController.java:60-211`, `SessaoAulaController.java:59-179`, `AssinaturaPushController.java:48-126` e 14 controllers de estrutura acadêmica (`CursoController`, `DisciplinaController`, `PerfilDocenteController`, `DocenteCursoController`, `OfertaDisciplinaController`, `HorarioOfertaController`, `PeriodoLetivoController`, `DiaCalendarioBaseController`, `SabadoReferenciaController`, `SubperiodoLetivoController`, `ModalidadeEnsinoController`, `FaixaHorarioCampusController`, `TurmaBaseController`, `AlertaDeslocamentoController`).
- **Evidência:** A aplicação não registra nenhum `Filter` ou `HandlerInterceptor` global de autenticação JWT. Apenas 10 controllers injetam `JwtService`, deixando os outros 22 completamente abertos para chamadas HTTP sem token.
- **Impacto:** Comprometimento total de confidencialidade e integridade: criação de contas `SUPER_ADMIN`, escalonamento via vínculos de `ADMIN_CURSO`/`MandatoDA`, leitura irrestrita de e-mails/telefones/logs com IPs e alteração arbitrária de sessões de aula e matrículas.
- **Correção Compatível com PRG04:** Implementar `JwtAuthenticationInterceptor` (`HandlerInterceptor` em `br.com.ifba.infrastructure.security`) registrado via `WebMvcConfigurer`, exigindo `Authorization: Bearer <token>` em toda a API (com lista explícita de exceções apenas para `/auth/login`), armazenando o `usuarioAutenticadoId` no `HttpServletRequest` e aplicando regras de papel/escopo via `ScopedRbacService` em cada `*Service`.

### `[CRÍTICO]` SEC-02 — Endpoints `GET` expostos sem autenticação em 5 controllers parcialmente protegidos
- **Skill de Referência:** `01-rbac-jwt-idor.md`
- **Localização:** `MaterialClassroomController.java:60-95`, `NegociacaoConflitoController.java:64-98`, `SolicitacaoReposicaoController.java:57-95`, `AcordoLiberacaoController.java:64-102`, `EventoAcademicoController.java:71-138`.
- **Evidência:** Enquanto `save/update/delete` extraem `usuarioAutenticadoId` via `jwtService.extrairUsuarioIdDoHeader(authorizationHeader)`, os métodos `GET /findall`, `GET /findbyid/{id}` e `GET /camada-2b/{cursoId}` não recebem `Authorization` nem consultam `ScopedRbacService`.
- **Impacto:** Vazamento público (sem login) e sem isolamento multi-curso de materiais sincronizados do Classroom, negociações entre docentes, solicitações de reposição, acordos de liberação e eventos acadêmicos.
- **Correção Compatível com PRG04:** Proteger todas as rotas `GET` com o interceptor JWT e filtrar as consultas no Service conforme os cursos permitidos ao usuário autenticado (`scopedRbacService.obterCursosPermitidos(...)`).

### `[CRÍTICO]` SEC-06 — Exposição de dados sensíveis LGPD (NAPNE e rotina de deslocamento) em `/estudantes`
- **Skill de Referência:** `02-lgpd-privacidade-academica.md`
- **Localização:** `PerfilEstudanteController.java:51-60, 107-112` e `PerfilEstudanteGetResponseDto.java:43-64`.
- **Evidência:** O endpoint `/estudantes/consulta-docente` usa corretamente o DTO minimizado (`PerfilEstudanteDocenteResponseDto`), mas `/estudantes/findall` e `/estudantes/findbyid/{id}` estão abertos sem autenticação e retornam o DTO completo contendo `acompanhamentoNapne`, `cidadeResidencia`, `horarioSaidaCasa`, `meioTransporte` e `janelasEstudoJson`.
- **Impacto:** Violação direta da LGPD (exposição individualizada de condição sensível NAPNE e rotina pessoal de estudantes) e contorno trivial da proteção aplicada em `/consulta-docente`.
- **Correção Compatível com PRG04:** Exigir JWT em `PerfilEstudanteController`; restringir `findall`/`findbyid`/`save`/`update`/`delete` a `SUPER_ADMIN` e `ADMIN_CURSO` (no escopo do curso do estudante); disponibilizar `/estudantes/meu-perfil` para o próprio titular; bloquear `DOCENTE` nas rotas completas e validar vínculo de curso em `/consulta-docente`.

### `[CRÍTICO]` SEC-13 — Auto-matrícula oficial via saída da IA sem revisão humana nem validação de curso (RF07)
- **Skill de Referência:** `04-rag-gemini-ai-security.md`
- **Localização:** `IntegracaoIAService.java:379-443`.
- **Evidência:** Em `extrairPrintSuap`, o código extrai `diario_suap` da resposta do Gemini, chama `localizarOfertaOficial(diarioSuap)` sem verificar se `oferta.getCursoId().equals(perfilEstudante.getCursoId())` e persiste automaticamente `Matricula` com `origemMatricula = INTEGRACAO_SUAP` e `status = CURSANDO`.
- **Impacto:** Um estudante pode submeter um print editado (ou contendo texto malicioso para induzir a extração do LLM) com códigos de diário de outros cursos/turmas e gerar matrículas oficiais no banco de dados sem aprovação administrativa.
- **Correção Compatível com PRG04:** Exigir correspondência entre `oferta.getCursoId()` e `perfilEstudante.getCursoId()` e converter o fluxo RF07 em proposta/rascunho revisável (ou gravar apenas `PRINT_SUAP_LOCAL` não-oficial até conciliação via CSV/gestão).

### `[ALTO]` SEC-03 — Confusão de papel e escopo multi-curso em `ScopedRbacService`
- **Skill de Referência:** `01-rbac-jwt-idor.md`
- **Localização:** `ScopedRbacService.java:52-86` (linhas 62-63 e 80-85).
- **Evidência:** O método checa `papeisPermitidos.contains(usuario.getPapelPrincipal())` independentemente do curso e depois chama `possuiAcessoAoCurso(usuarioId, cursoId)`, que retorna `true` se existir **qualquer** vínculo no curso (inclusive vínculo de estudante ou docente).
- **Impacto:** Escalonamento horizontal entre cursos: um usuário com papel `ADMIN_CURSO` em ADS que possua matrícula de estudante ou vínculo docente em MIND consegue executar ações administrativas de `ADMIN_CURSO` dentro de MIND.
- **Correção Compatível com PRG04:** Em `validarPapelEEscopoCurso`, exigir que pelo menos um papel de `papeisPermitidos` corresponda a um vínculo ativo do **mesmo tipo** naquele `cursoId` específico.

### `[ALTO]` SEC-04 — IDOR entre cursos em operações `update` e vinculação de `eventoConflitanteId`
- **Skill de Referência:** `01-rbac-jwt-idor.md`
- **Localização:** `MaterialClassroomService.java:140`, `NegociacaoConflitoService.java:145-160, 191`, `SolicitacaoReposicaoService.java:151`, `AcordoLiberacaoService.java:174`.
- **Evidência:** `MaterialClassroomService.update` valida RBAC apenas na oferta de destino; os 3 serviços em `reposicao` validam apenas o `cursoId` de origem no `update`; e `NegociacaoConflitoService.save` altera o status do `eventoConflitante` sem validar se o usuário tem escopo sobre o curso desse evento.
- **Impacto:** Modificação ou sequestro de registros pertencentes a outro curso por usuário autenticado de um curso diferente.
- **Correção Compatível com PRG04:** Replicar o padrão já adotado em `EventoAcademicoService.update` (validar escopo na origem e no destino, ou proibir alteração de `cursoId`/`ofertaDisciplinaId` no `update`) e validar acesso ao curso do `eventoConflitante`.

### `[ALTO]` SEC-08 — Configuração permissiva de CORS combinada com `allowCredentials(true)`
- **Skill de Referência:** `03-secrets-cors-headers.md`
- **Localização:** `CorsConfig.java:21-27`.
- **Evidência:** Split por vírgula sem `.trim()`, uso de `.allowedOriginPatterns(origins)` sem bloqueio explícito de `"*"`, e `.allowedHeaders("*")` combinado com `.allowCredentials(true)`.
- **Impacto:** Risco de falha silenciosa na correspondência de origens quando configuradas com espaço após vírgula e ampliação desnecessária da superfície de cabeçalhos/padrões aceitos com credenciais.
- **Correção Compatível com PRG04:** Fazer `.trim()` nas origens, rejeitar `"*"` na inicialização, migrar para `.allowedOrigins(...)` e declarar lista fechada de cabeçalhos permitidos.

### `[ALTO]` SEC-14 — Envenenamento de RAG por estudantes e delimitadores XML incompletos em prompts
- **Skill de Referência:** `04-rag-gemini-ai-security.md`
- **Localização:** `SyncClassroomService.java:102, 153`, `IntegracaoIAService.java:122-137, 1731-1740, 1939-1941, 1983-2003`.
- **Evidência:** Qualquer `ESTUDANTE` do curso pode gravar/sobrescrever registros em `materiais_classroom` via `SyncClassroomService` (alimentando o RAG compartilhado da disciplina). Adicionalmente, `topicoFoco` não está encapsulado em tags XML e strings externas não neutralizam `<`/`>`, permitindo quebra de delimitador XML nos prompts.
- **Impacto:** Um estudante pode injetar instruções maliciosas no conteúdo sincronizado de uma disciplina, manipulando guias de revisão gerados pelo Gemini para colegas e docentes.
- **Correção Compatível com PRG04:** Restringir escrita em `SyncClassroomService` a `SUPER_ADMIN`, `ADMIN_CURSO` e `DOCENTE`; encapsular `topicoFoco` em tag XML; criar helper `sanitizarConteudoXmlPrompt(String)` neutralizando `<`/`>` e incluir cláusula anti-prompt-injection nas `SYSTEM_INSTRUCTION` de RF05 e RF07.

---

## 4. Itens Já Conformes (Controles Verificados)

### Skill 01 — RBAC, JWT e IDOR
- **`JwtService.java`:** Algoritmo fixado em `HS256` (`Jwts.SIG.HS256`), validação estrita de `issuer` (`sincronif-api`), assinatura, claims (`uid`, `sub`, `role`) e expiração (`exp`).
- **Hashing de senhas (`PasswordHashService.java`, `UsuarioService.java`, `MatriculaService.java`):** Uso exclusivo de **BCrypt** (força 12) com verificação de prefixo `$2a$/$2b$/$2y$`; provisionamento em lote via CSV gera senhas aleatórias com `SecureRandom` (24 bytes).
- **DTOs de usuário (`UsuarioGetResponseDto.java`, `LoginResponseDto.java`):** Não expõem `hashAcesso` nem credenciais.
- **Vigência temporal de papéis (`ScopedRbacService.java`):** `VinculoAdminCurso.estaVigente()` e `MandatoDA.estaVigente()` verificam vigência automática; `EventoAcademicoService.validarPermissaoEscrita` isola corretamente Camadas 1, 2B (`MandatoDA` restrito a `EVENTO_ESTUDANTIL`) e 3.
- **Camada 4 (`EventoPessoalController.java` + `EventoPessoalService.java`):** 100% dos 7 endpoints exigem JWT, forçam `usuarioId = usuarioAutenticadoId` no servidor e consultam por `findByIdAndUsuarioId` (sem IDOR).
- **Motor de Conflito (`MotorConflitoController.java` + `MotorConflitoEReposicaoService.java`):** 100% dos 5 endpoints exigem JWT e `validarPermissaoRf14` impede consulta cruzada entre docentes.

### Skill 02 — LGPD e Privacidade Acadêmica
- **Privacidade da Camada 4 (`MotorConflitoEReposicaoService.java:289-324`):** Exposição restrita ao sinalizador booleano `disponivel_docente_camada_4` e janela horária genérica (`HH:mm-HH:mm` ou `"dia inteiro"`), sem vazar `titulo` ou `descricao`.
- **Agregação NAPNE (`MotorConflitoEReposicaoService.java:357, 398, 411-412, 1230-1238`):** Retorna exclusivamente sinalizador e contador agregado (`possui_alerta_napne`, `qtd_estudantes_napne`), sem nomes ou diagnósticos individuais.
- **Minimização em RF14 (`AlunoImpactadoDocenteDto.java`):** Omite telefone, cidade, horário de saída, meio de transporte e flag NAPNE.
- **Métricas agregadas em RF12 (`AlertaDeslocamentoGetResponseDto.java`):** Sem exposição de dados pessoais identificáveis.
- **Logs `@Log4j2` e `AuditoriaLog`:** Zero impressão de senhas, `hashAcesso`, JWT, tokens OAuth, chaves de API (`GEMINI_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, VAPID) ou conteúdo de `EventoPessoal`; zero `System.out.println`.

### Skill 03 — Segredos, Variáveis de Ambiente, CORS e Cabeçalhos
- **Isolamento de segredos no frontend (`src/`) e extensão (`extension/`):** Zero ocorrências de chaves privadas ou variáveis `VITE_*SECRET`/`VITE_*KEY`; frontend usa exclusivamente `import.meta.env.VITE_API_URL`.
- **Sessão JWT no frontend web (`src/services/api.js`, `src/components/AuthContext.jsx`):** Token mantido exclusivamente em memória (sem `localStorage`/`sessionStorage`).
- **Higiene do repositório (`.gitignore`, `application*.properties`, `render.yaml`, `.env.example`):** Arquivos `.env`, `.env.local`, `node_modules/`, `dist/` e `backend/sincronif-api/target/` devidamente ignorados; zero credenciais reais hardcoded; `spring.jpa.show-sql=false` em produção.

### Skill 04 — IA Generativa (Gemini) e RAG (`pgvector`)
- **Proxy 100% server-side (`GeminiWebClient.java`):** Todas as chamadas ao Gemini ocorrem no backend Java com timeout configurável (`60s`), limite de buffer (`20 MB`) e saída estruturada (`responseMimeType = application/json` + `responseSchema`).
- **Busca global RAG protegida (`MaterialClassroomService.java:219-222`):** `buscarSemanticaGlobal` só é acessível para `SUPER_ADMIN`.
- **Separação entre Camada 4 / PII e embeddings:** Nenhum dado de `EventoPessoal` ou PII estudantil é indexado em `materiais_classroom`.
- **Motor determinístico preservado:** Regras 7h/48h (`RegraSuperiorStrategy`), `RegraIntegradoStrategy`, `RegraProejaStrategy` e recálculo em cascata RF12 executam de forma 100% determinística em Java.
- **Revisão humana em RF05 (`extrairCalendarioPdf`):** Retorna rascunho (`publicadoCamada1 = false`) sem persistir automaticamente na Camada 1.

### Skill 05 — Validação de Entradas, SQLi/XSS e Uploads
- **DTOs e Bean Validation:** 100% dos endpoints `@RequestBody` JSON utilizam DTOs com `@Valid` e mensagens em português; nenhuma `Entity` JPA é exposta em Controller.
- **Prevenção de SQL Injection (`MaterialClassroomRepository.java`, `EventoAcademicoRepository.java`):** 100% das consultas `@Query` (JPQL e `nativeQuery` com `pgvector`) utilizam parâmetros vinculados (`@Param`), `formatarPgVector` valida exatamente 768 dimensões numéricas e `limite` é travado em `1..50`.
- **Tratamento de erro `500` (`ApiExceptionHandler.java:73-83`):** Nunca expõe stack trace ou `ex.getMessage()` ao cliente.
- **Segurança de uploads (`IntegracaoIAService.java`, `SupabaseStorageWebClient.java`):** Validação de *magic bytes* (`%PDF-`, PNG, JPEG, WebP), limite de tamanho (15 MB / 10 MB), nomes com `UUID`, validação de bucket/path com whitelist + `pathSegment(...)` e acesso por URL assinada temporária.
- **Prevenção de XSS (`src/`, `extension/`, `MaterialClassroomService.java`, `SyncClassroomService.java`):** Zero uso de `dangerouslySetInnerHTML`, `innerHTML`, `outerHTML`, `document.write` ou `eval`; URLs externas validadas para aceitar apenas `http`/`https`.

---

## 5. Sugestão de Plano de Remediação (Para Aprovação)

Para facilitar a priorização sem quebrar os builds Maven/Vite nem os testes JUnit/MockMvc existentes:

- **Onda 1 — Bloqueadores Críticos (Autenticação, LGPD e IA RF07):** `SEC-01`, `SEC-02`, `SEC-06`, `SEC-13`
- **Onda 2 — Isolamento Multi-Curso, RAG e CORS:** `SEC-03`, `SEC-04`, `SEC-08`, `SEC-14`
- **Onda 3 — Hardening de Infraestrutura, PWA, RAG Estudantil e Validações:** `SEC-05`, `SEC-09`, `SEC-10`, `SEC-11`, `SEC-15`, `SEC-16`, `SEC-17`, `SEC-18`, `SEC-07`, `SEC-12`, `SEC-19`, `SEC-20`
