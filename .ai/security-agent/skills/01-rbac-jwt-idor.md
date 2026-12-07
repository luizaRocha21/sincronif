# Skill 01 — RBAC por Escopo, Autenticação JWT e Prevenção de IDOR

## Objetivo

Garantir que toda operação autenticada, sensível ou mutável da API **SincronIF** derive a identidade exclusivamente do token **JWT (JJWT HMAC-SHA256)** e imponha isolamento estrito de papéis e cursos por meio do **`ScopedRbacService`**, eliminando vulnerabilidades de **IDOR** (*Insecure Direct Object Reference*) e escalonamento de privilégios.

---

## Escopo no Repositório

- `backend/sincronif-api/src/main/java/br/com/ifba/infrastructure/security/JwtService.java`
- `backend/sincronif-api/src/main/java/br/com/ifba/infrastructure/security/ScopedRbacService.java`
- `backend/sincronif-api/src/main/java/br/com/ifba/infrastructure/security/PasswordHashService.java`
- `backend/sincronif-api/src/main/java/br/com/ifba/infrastructure/security/AuthController.java` e `AuthService.java`
- Todos os `*Controller.java` e `*Service.java` que manipulam recursos vinculados a `usuarioId`, `cursoId`, `docenteId`, `perfilEstudanteId`, `ofertaDisciplinaId`, `mandatoDa` ou `eventoPessoal`.

---

## Regras Obrigatórias de Verificação

### 1. Identidade Derivada Exclusivamente do Token JWT
- Todo endpoint mutável (`POST`, `PUT`, `DELETE`) ou consulta de dados restritos (`GET`) **deve** extrair o `usuarioAutenticadoId` do cabeçalho `Authorization: Bearer <token>` via `JwtService.extrairTokenBearer(...)` + `JwtService.validarToken(...)`.
- **Proibido** confiar em `usuarioId`, `criadoPorUsuarioId`, `docenteId` ou `perfilEstudanteId` enviados no corpo JSON, `@PathVariable` ou `@RequestParam` sem confrontá-los com o `usuarioAutenticadoId` do token JWT.
- Ao criar registros privados (ex.: `EventoPessoal`, `AssinaturaPush`, mensagens de negociação), sobrescreva o dono do recurso com o ID extraído do JWT no servidor.

### 2. Isolamento Multi-Curso via `ScopedRbacService`
- Valide sempre o escopo de curso (**ADS**, **MIND** e futuros cursos do Integrado/PROEJA) antes de ler ou alterar dados:
  - `SUPER_ADMIN`: acesso institucional global.
  - `ADMIN_CURSO`: restrito aos cursos onde possua `VinculoAdminCurso` ativo e vigente (`estaVigente() == true`).
  - `DOCENTE`: restrito aos cursos/ofertas onde possua `DocenteCurso` ativo ou vínculo direto na oferta (`docenteResponsavelId` / `docenteApoioId`).
  - `MEMBRO_DA`: restrito ao curso com `MandatoDA` ativo e vigente (`estaVigente() == true`), garantindo expiração automática ao fim do mandato.
  - `ESTUDANTE`: acesso restrito ao próprio perfil, próprias matrículas, agenda pessoal (Camada 4) e eventos das camadas visíveis ao seu curso/ofertas.
- Verifique se alterações em recursos filhos (`OfertaDisciplina`, `SessaoAula`, `EventoAcademico`, `Matricula`, `NegociacaoConflito`, `SolicitacaoReposicao`, `AcordoLiberacao`) resolvem o `cursoId` real no banco antes de autorizar (nunca aceite `cursoId` arbitrário do request).

### 3. Prevenção de IDOR em Operações por `{id}`
- Em `findById`, `update`, `delete` e ações de domínio (`/{id}/aceitar`, `/{id}/concluir`, `/{id}/estender-prova`, `/{id}/mensagens`):
  - Carregue o registro existente do banco primeiro e verifique se o `usuarioAutenticadoId` tem direito sobre o curso/proprietário daquele registro.
  - Em `EventoPessoal` (Camada 4), todas as consultas e mutações devem usar escopo obrigatório por `(id, usuarioAutenticadoId)` (`findByIdAndUsuarioId`).
  - Em `POST /usuarios/save` e `PUT /usuarios/update`, verifique se há proteção contra auto-promoção para `SUPER_ADMIN` ou alteração indevida de conta de terceiros.

### 4. Integridade do JWT (JJWT HMAC-SHA256) e Senhas (BCrypt)
- Confira no `JwtService`:
  - Algoritmo fixado em `HS256` (`Jwts.SIG.HS256`) com `requireIssuer("sincronif-api")` e validação obrigatória de assinatura e `exp` (expiração).
  - Rejeitar chave efêmera silenciosa em produção: `JWT_SECRET` deve ser obrigatória em `application-prod.properties` com entropia forte (>= 32 caracteres).
- Confira no `PasswordHashService`, `AuthService` e `UsuarioService`:
  - Senhas sempre armazenadas com **BCrypt** (`$2a$` / `$2b$` / `$2y$`), nunca em texto puro nem SHA/MD5.
  - Comparação de credenciais via `PasswordHashService.verificarSenha(...)` sem diferenciar excessivamente erro de "usuário inexistente" vs "senha incorreta" (evitar enumeração de contas).
  - Nenhum `*GetResponseDto` ou `LoginResponseDto` pode retornar `hashAcesso` ou credenciais.

---

## Checklist Rápido de Auditoria

- [ ] Todos os endpoints sensíveis/mutáveis exigem e validam `Authorization: Bearer <token>`?
- [ ] Nenhum serviço confia cegamente em `usuarioId`/`docenteId` vindo do payload ou query string?
- [ ] `ADMIN_CURSO` de ADS é bloqueado ao tentar acessar/alterar recursos do curso MIND?
- [ ] `DOCENTE` sem vínculo no curso ou na oferta é bloqueado pelo `ScopedRbacService`?
- [ ] `MandatoDA` expirado perde imediatamente privilégios de `MEMBRO_DA`?
- [ ] `JwtService` valida assinatura, emissor e expiração e `UsuarioGetResponseDto` omite `hashAcesso`?
- [ ] Falhas de autorização/autenticação lançam `BusinessException` tratada de forma limpa no `ApiExceptionHandler`?
