# Skill 02 — LGPD e Privacidade Acadêmica no SincronIF

## Objetivo

Assegurar conformidade estrita com a **LGPD (Lei nº 13.709/2018)** e com os princípios de minimização e sigilo acadêmico nas quatro camadas do **SincronIF**, protegendo a agenda privada (Camada 4), dados sensíveis de acompanhamento **NAPNE**, alertas de deslocamento intermunicipal (**RF12**), consultas docentes (**RF14**) e trilhas de log (**Log4j2**).

---

## Escopo no Repositório

- `backend/sincronif-api/src/main/java/br/com/ifba/pessoal/` (`EventoPessoal`, `EventoPessoalController`, `EventoPessoalService`)
- `backend/sincronif-api/src/main/java/br/com/ifba/motorconflito/` (`MotorConflitoEReposicaoService`, `RegraSuperiorStrategy`, `RegraIntegradoStrategy`, `RegraProejaStrategy`, `AlunoImpactadoDocenteDto`)
- `backend/sincronif-api/src/main/java/br/com/ifba/estudante/` (`PerfilEstudanteController`, `PerfilEstudanteDocenteResponseDto`, `PerfilEstudanteGetResponseDto`)
- `backend/sincronif-api/src/main/java/br/com/ifba/sessaoaula/` (`AlertaDeslocamento`, `AlertaDeslocamentoService`, `AlertaDeslocamentoGetResponseDto`)
- `backend/sincronif-api/src/main/java/br/com/ifba/auditoria/` (`AuditoriaLog`, `AuditoriaLogService`)
- Todas as chamadas `log.info`, `log.warn`, `log.error`, `log.debug` (`@Log4j2`) no backend.

---

## Regras Obrigatórias de Verificação

### 1. Blindagem da Camada 4 (`EventoPessoal`)
- A agenda pessoal da Camada 4 é **estritamente privada** ao usuário proprietário (`usuarioId`).
- Em `MotorConflitoEReposicaoService` (detecção de conflitos RF13 e ranqueamento de slots de prova/reposição):
  - **Nunca** incluir `titulo`, `descricao`, `categoria` ou qualquer detalhe textual do `EventoPessoal` de docentes ou estudantes nas mensagens de conflito, motivos de ranqueamento ou DTOs de resposta.
  - Expor **apenas** o indicador booleano de disponibilidade (`disponivel_docente_camada_4`) e, quando aplicável, a janela horária ocupada genérica (ex.: `19:00-20:00` ou `dia inteiro`).
- Em `EventoPessoalController` e `EventoPessoalService`, garantir que nenhum outro perfil (nem mesmo `ADMIN_CURSO` ou `DOCENTE`) liste ou leia registros da Camada 4 de terceiros.

### 2. Sigilo de Acompanhamento NAPNE (Dado Sensível)
- O indicador `acompanhamento_napne` é dado pessoal sensível (saúde/necessidade educacional específica).
- Em alertas gerais, detecção de conflitos (`DeteccaoConflitoResponseDto`), estratégias normativas (`RegraSuperiorStrategy`, `RegraIntegradoStrategy`, `RegraProejaStrategy`) e projeções docentes (`PerfilEstudanteDocenteResponseDto`):
  - **Nunca** retornar nomes individuais, matrículas, laudos ou diagnósticos de estudantes NAPNE em alertas gerais ou listagens abertas.
  - Expor **exclusivamente contadores agregados** (`possui_alerta_napne`, `qtd_estudantes_napne`) quando o solicitante possuir escopo autorizado.

### 3. Minimização de Dados no RF14 (Alunos Impactados por Docente) e RF12 (Deslocamento)
- **RF14 (`GET /motor-conflito/eventos/{eventoId}/alunos-impactados/docente/{docenteId}`)**:
  - Verificar que o DTO `AlunoImpactadoDocenteDto` contém **apenas** campos acadêmicos estritamente necessários (identificação mínima, matrícula SUAP, curso/turma, oferta/sessão e sobreposição de faixa), **sem** telefone, WhatsApp, endereço, cidade de residência, horário de saída de casa, meio de transporte ou flag NAPNE.
  - Validar rigorosamente em `validarPermissaoRf14(...)` que um `DOCENTE` **só pode consultar o seu próprio `docenteId`** (além de `ADMIN_CURSO` no escopo do curso e `SUPER_ADMIN`).
- **RF12 (`AlertaDeslocamento`)**:
  - Conferir que `AlertaDeslocamentoGetResponseDto` expõe apenas métricas agregadas (`qtd_alunos_total`, `qtd_alunos_deslocamento`, `qtd_alunos_aula_unica`, `menor_horario_saida`, `menor_saida_aula_unica`), jamais identificando qual estudante mora em qual cidade.
- **Consulta docente de estudantes (`/estudantes/consulta-docente`)**:
  - Confirmar uso obrigatório do DTO minimizado `PerfilEstudanteDocenteResponseDto` (sem `cidadeResidencia`, `meioTransporte`, `horarioSaidaCasa`, `acompanhamentoNapne`, `janelasEstudoJson`).

### 4. Higiene de Logs (`@Log4j2`) e Trilha de Auditoria
- **Proibido** logar em qualquer nível (`debug`, `info`, `warn`, `error`):
  - Senhas em texto puro, `hashAcesso`, tokens JWT (`Authorization: Bearer ...`), tokens OAuth do Classroom, chaves de API (`GEMINI_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, VAPID).
  - Títulos/descrições de `EventoPessoal` (Camada 4), flags NAPNE vinculadas a nomes individuais, ou payloads brutos completos de requisições com credenciais/PII.
- Na tabela `auditoria_logs` (`dados_anteriores` / `dados_novos`), nunca persistir senhas, hashes ou segredos.

---

## Checklist Rápido de Auditoria

- [ ] Respostas de `/motor-conflito/*` não contêm `titulo` nem `descricao` de `EventoPessoal`?
- [ ] Alertas NAPNE retornam apenas contagem agregada (`qtd_estudantes_napne`), sem nomes ou diagnósticos?
- [ ] RF14 bloqueia consulta cruzada entre docentes (Docente A tentando consultar `docenteId` do Docente B)?
- [ ] `AlunoImpactadoDocenteDto` e `PerfilEstudanteDocenteResponseDto` omitem dados sensíveis e de deslocamento individual?
- [ ] `AlertaDeslocamentoGetResponseDto` mantém 100% de agregação sem PII?
- [ ] Nenhuma chamada `log.*` no backend imprime tokens, senhas, chaves de API ou conteúdo privado da Camada 4?
