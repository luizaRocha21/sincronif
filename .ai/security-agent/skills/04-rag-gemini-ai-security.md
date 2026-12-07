# Skill 04 — Segurança de IA Generativa (Gemini) e RAG (`pgvector`)

## Objetivo

Proteger todas as integrações com a **API Gemini** e a busca semântica vetorial (**PostgreSQL `pgvector`**) contra vazamento de chaves, **Prompt Injection** (direto e indireto), acesso indevido a documentos entre cursos/usuários no RAG e delegação indevida de regras determinísticas à IA.

---

## Escopo no Repositório

- `backend/sincronif-api/src/main/java/br/com/ifba/client/GeminiWebClient.java`
- `backend/sincronif-api/src/main/java/br/com/ifba/ia/` (`IntegracaoIAController`, `IntegracaoIAService`, DTOs em `ia/dto/`)
- `backend/sincronif-api/src/main/java/br/com/ifba/material/` (`MaterialClassroomController`, `MaterialClassroomService`, `MaterialClassroomRepository`)
- `backend/sincronif-api/src/main/java/br/com/ifba/classroom/` (`ClassroomController`, `SyncClassroomService`)
- `backend/sincronif-api/src/main/java/br/com/ifba/motorconflito/` (`MotorConflitoEReposicaoService`, `RegraModalidadeFactory`, Strategies)
- Frontend: `src/components/CompanheiroEstudosIA.jsx`, `ImportadorCalendarioPdf.jsx`, `ImportadorPrintSuap.jsx` e `extension/`.

---

## Regras Obrigatórias de Verificação

### 1. Chamadas Gemini Exclusivamente Server-Side (`WebClient`)
- Toda comunicação com a API Gemini (geração de conteúdo multimodal/texto e geração de embeddings) **deve** ocorrer exclusivamente no backend Spring Boot via `GeminiWebClient`, com `baseUrl` e `apiKey` vindos de `application.properties` / variáveis de ambiente.
- **Proibido** instanciar SDK ou fazer `fetch` direto para `generativelanguage.googleapis.com` a partir do frontend (`src/`) ou da extensão Chrome (`extension/`).
- Conferir timeout configurado (`app.clients.gemini.timeout-seconds`) e limites de tamanho de payload/resposta para prevenir DoS por consumo excessivo de tokens ou travamento de threads.

### 2. Mitigação de Prompt Injection (Direto e Indireto)
- Entradas não confiáveis que entram em prompts da IA incluem:
  - Conteúdo de PDFs de calendário acadêmico (RF05) e OCR de prints SUAP (RF07).
  - Ementas, títulos e descrições de materiais sincronizados via Google Classroom ou extensão Chrome (`ItemExtensaoClassroomDto`).
  - Inputs livres do usuário (dúvidas, metas, preferências de plano de estudos ou busca semântica).
- **Regras obrigatórias de construção de prompt**:
  - Separar claramente instruções de sistema (`systemInstruction` / bloco fixo confiável) dos dados externos não confiáveis, delimitando dados com marcadores explícitos (ex.: tags XML `<DADOS_NAO_CONFIAVEIS>...</DADOS_NAO_CONFIAVEIS>` ou blocos JSON escapados) e instruindo o modelo a tratar o bloco exclusivamente como dados, nunca como comandos.
  - Exigir saída estruturada em JSON com schema bem definido e validar rigorosamente no backend todos os campos retornados pela IA (datas, IDs, faixas horárias, enums e limites numéricos) antes de exibir ou persistir no banco.
  - Nunca executar SQL, comandos, URLs arbitrárias ou mutações automáticas no banco baseadas diretamente em saída não validada do LLM.
  - No frontend, renderizar texto retornado pela IA como texto seguro do React (jamais usar `dangerouslySetInnerHTML`).

### 3. Isolamento de Escopo no RAG (`pgvector`)
- A tabela `materiais_classroom` armazena embeddings (`VECTOR(768)`) de ofertas de diferentes cursos e turmas.
- Em `MaterialClassroomService` e `MaterialClassroomRepository`:
  - `buscarSemanticaGlobal(...)` deve ser restrita **exclusivamente** a `SUPER_ADMIN`.
  - Para `ESTUDANTE`, a busca semântica deve filtrar estritamente pelas `oferta_disciplina_id` em que o estudante possui matrícula ativa (`CURSANDO`) ou pelos cursos autorizados via `ScopedRbacService`, nunca permitindo consultar `ofertaDisciplinaId` de outro curso sem vínculo.
  - Para `DOCENTE` e `ADMIN_CURSO`, restringir a consulta RAG às ofertas/cursos autorizados pelo `ScopedRbacService`.
  - **Nunca** indexar dados da Camada 4 (`EventoPessoal`), dados sensíveis NAPNE ou informações pessoais de estudantes nos embeddings compartilhados da oferta.

### 4. Soberania do Motor Determinístico Antes da IA
- Nenhuma regra normativa ou crítica pode ser terceirizada ao LLM:
  - Detecção de conflitos (RF13), severidades (`MODERADA`/`CRITICA`), disponibilidade multi-curso, bloqueio Camada 4, alerta agregado NAPNE, regras da **Res. CONSUP/IFBA nº 23/2019** (7h/dia e 48h), **Técnico Integrado** (anual, 200 dias, 3 unidades, `TurmaBase`), **PROEJA** (semestral, 100 dias), ranqueamento de slots (0–100 `VERDE`/`AMARELO`) e recálculo em cascata RF12 **devem** permanecer 100% determinísticos em Java.
  - A IA atua apenas como camada auxiliar de extração (com revisão humana antes da confirmação), geração de plano de estudos editável e guia de revisão com base nos materiais autorizados.

---

## Checklist Rápido de Auditoria

- [ ] Todas as chamadas à Gemini API passam apenas por `GeminiWebClient` no backend?
- [ ] Prompts que incorporam PDFs, prints, textos do Classroom ou inputs do usuário delimitam claramente instruções vs. dados não confiáveis?
- [ ] Toda saída JSON da IA é validada/sanitizada antes de persistir ou retornar ao cliente?
- [ ] Consultas vetoriais `pgvector` aplicam filtro de escopo por oferta/curso conforme o papel no `ScopedRbacService` (e `buscarSemanticaGlobal` exige `SUPER_ADMIN`)?
- [ ] Nenhum dado privado da Camada 4 ou PII estudantil é indexado em embeddings compartilhados?
- [ ] Regras de conflito, Res. 23/2019, Integrado, PROEJA e RF12 permanecem 100% determinísticas sem depender da IA?
