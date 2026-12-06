package br.com.ifba.motorconflito.controller;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.modalidade.entity.ModalidadeEnsino;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.motorconflito.dto.DetectarConflitoRequestDto;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração JUnit 5 + MockMvc + H2 para o motor determinístico de detecção
 * de conflitos RF13 ({@link MotorConflitoController}), cobrindo severidades MODERADA/CRITICA,
 * atuação multi-curso do docente, indisponibilidade na Camada 4 (LGPD), alerta NAPNE agregado
 * e violações normativas da Res. 23/2019 (7h/dia e 48h entre provas).
 *
 * @author Equipe SincronIF
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@Transactional
@RequiredArgsConstructor
class MotorConflitoRf13IntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final JwtService jwtService;
    private final ModalidadeEnsinoRepository modalidadeRepository;
    private final CursoRepository cursoRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final DocenteCursoRepository docenteCursoRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final MatriculaRepository matriculaRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final EventoPessoalRepository eventoPessoalRepository;

    @Test
    @DisplayName("RF13: Deve detectar conflito de provas no mesmo dia (MODERADA para PREVISTO e CRITICA para CONFIRMADO) e alerta agregado NAPNE")
    void deveDetectarConflitoDeProvasComSeveridadeModeradaECriticaEAlertaNapne() throws Exception {
        CenarioRf13 base = prepararCenarioBase();
        LocalDate dataProva = LocalDate.of(2026, 6, 10);

        // Persiste prova PREVISTA na oferta 2 na mesma data
        EventoAcademico provaExistente = new EventoAcademico();
        provaExistente.setCursoId(base.cursoAds().getId());
        provaExistente.setOfertaDisciplinaId(base.oferta2().getId());
        provaExistente.setCriadoPorUsuarioId(base.usuarioDocente().getId());
        provaExistente.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaExistente.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaExistente.setStatus(StatusEventoAcademicoEnum.PREVISTO);
        provaExistente.setTitulo("Prova I - Banco de Dados");
        provaExistente.setDataEvento(dataProva);
        provaExistente.setFaixaHorarioId(base.faixaN34().getId());
        eventoAcademicoRepository.save(provaExistente);

        // 1. Candidata PREVISTA na oferta 1 -> severidade MODERADA + alerta NAPNE agregado
        DetectarConflitoRequestDto candidatoPrevisto = new DetectarConflitoRequestDto();
        candidatoPrevisto.setCursoId(base.cursoAds().getId());
        candidatoPrevisto.setOfertaDisciplinaId(base.oferta1().getId());
        candidatoPrevisto.setCamada(CamadaEventoEnum.DISCIPLINA);
        candidatoPrevisto.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        candidatoPrevisto.setStatus(StatusEventoAcademicoEnum.PREVISTO);
        candidatoPrevisto.setTitulo("Prova I - PRG04");
        candidatoPrevisto.setDataEvento(dataProva);
        candidatoPrevisto.setFaixaHorarioId(base.faixaN12().getId());

        mockMvc.perform(post("/motor-conflito/detectar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + base.tokenDocente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidatoPrevisto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modalidade_codigo").value("SUPERIOR"))
                .andExpect(jsonPath("$.possui_conflito").value(true))
                .andExpect(jsonPath("$.severidade_maxima").value("MODERADA"))
                .andExpect(jsonPath("$.total_conflitos_moderados").value(1))
                .andExpect(jsonPath("$.total_conflitos_criticos").value(0))
                .andExpect(jsonPath("$.possui_alerta_napne").value(true))
                .andExpect(jsonPath("$.qtd_estudantes_napne").value(1))
                .andExpect(jsonPath("$.conflitos[*].codigo", hasItem("CONFLITO_MULTIPLAS_PROVAS_MESMO_DIA")))
                .andExpect(jsonPath("$.conflitos[*].codigo", hasItem("RES_23_2019_ALERTA_NAPNE")));

        // 2. Candidata CONFIRMADA na oferta 1 -> eleva severidade para CRITICA
        candidatoPrevisto.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);

        mockMvc.perform(post("/motor-conflito/detectar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + base.tokenDocente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidatoPrevisto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.possui_conflito").value(true))
                .andExpect(jsonPath("$.severidade_maxima").value("CRITICA"))
                .andExpect(jsonPath("$.total_conflitos_criticos").value(1));
    }

    @Test
    @DisplayName("RF13: Deve detectar indisponibilidade multi-curso, bloqueio Camada 4 sem vazar título privado (LGPD) e violações Res. 23/2019 (7h/dia e 48h)")
    void deveDetectarMultiCursoCamada4ERegrasRes23_2019() throws Exception {
        CenarioRf13 base = prepararCenarioBase();
        LocalDate dataAlvo = LocalDate.of(2026, 6, 17);

        // 1. Sessão do mesmo docente em OUTRO curso (MIND) na mesma faixa N12 -> conflito multi-curso
        SessaoAula sessaoOutroCurso = new SessaoAula();
        sessaoOutroCurso.setCursoId(base.cursoMind().getId());
        sessaoOutroCurso.setOfertaDisciplinaId(base.ofertaMind().getId());
        sessaoOutroCurso.setFaixaHorarioId(base.faixaN12().getId());
        sessaoOutroCurso.setDocenteEfetivoId(base.docente().getId());
        sessaoOutroCurso.setDataAula(dataAlvo);
        sessaoOutroCurso.setStatus(StatusSessaoAulaEnum.CONFIRMADA);
        sessaoAulaRepository.save(sessaoOutroCurso);

        // 2. Compromisso privado Camada 4 do docente sobrepondo N12 (título sigiloso NÃO pode vazar)
        String tituloPrivadoSigiloso = "Consulta Médica Sigilosa Particular";
        EventoPessoal compromissoDocente = new EventoPessoal();
        compromissoDocente.setUsuarioId(base.usuarioDocente().getId());
        compromissoDocente.setCategoria(CategoriaEventoPessoalEnum.GERAL);
        compromissoDocente.setTitulo(tituloPrivadoSigiloso);
        compromissoDocente.setDataEvento(dataAlvo);
        compromissoDocente.setHoraInicio(LocalTime.of(19, 0));
        compromissoDocente.setHoraFim(LocalTime.of(20, 0));
        compromissoDocente.setConcluido(Boolean.FALSE);
        eventoPessoalRepository.save(compromissoDocente);

        // 3. Mais 3 sessões (6h-aula) no mesmo dia para o estudante + 2h da prova candidata = 8h > 7h (Res. 23/2019)
        criarSessao(base.cursoAds().getId(), base.oferta2().getId(), base.faixaM12().getId(), base.docenteOutro().getId(), dataAlvo);
        criarSessao(base.cursoAds().getId(), base.oferta2().getId(), base.faixaM34().getId(), base.docenteOutro().getId(), dataAlvo);
        criarSessao(base.cursoAds().getId(), base.oferta2().getId(), base.faixaN34().getId(), base.docenteOutro().getId(), dataAlvo);

        // 4. Outra prova da MESMA oferta 1 no dia anterior (24h < 48h -> viola RES_23_2019_DEVOLUCAO_48H)
        EventoAcademico provaDiaAnterior = new EventoAcademico();
        provaDiaAnterior.setCursoId(base.cursoAds().getId());
        provaDiaAnterior.setOfertaDisciplinaId(base.oferta1().getId());
        provaDiaAnterior.setCriadoPorUsuarioId(base.usuarioDocente().getId());
        provaDiaAnterior.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaDiaAnterior.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaDiaAnterior.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaDiaAnterior.setTitulo("Prova Parcial I - PRG04");
        provaDiaAnterior.setDataEvento(dataAlvo.minusDays(1));
        provaDiaAnterior.setFaixaHorarioId(base.faixaN12().getId());
        eventoAcademicoRepository.save(provaDiaAnterior);

        DetectarConflitoRequestDto candidato = new DetectarConflitoRequestDto();
        candidato.setCursoId(base.cursoAds().getId());
        candidato.setOfertaDisciplinaId(base.oferta1().getId());
        candidato.setCamada(CamadaEventoEnum.DISCIPLINA);
        candidato.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        candidato.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        candidato.setTitulo("Prova II - PRG04");
        candidato.setDataEvento(dataAlvo);
        candidato.setFaixaHorarioId(base.faixaN12().getId());

        mockMvc.perform(post("/motor-conflito/detectar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + base.tokenDocente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidato)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.possui_conflito").value(true))
                .andExpect(jsonPath("$.severidade_maxima").value("CRITICA"))
                .andExpect(jsonPath("$.disponivel_docente_multicurso").value(false))
                .andExpect(jsonPath("$.disponivel_docente_camada_4").value(false))
                .andExpect(jsonPath("$.conflitos[*].codigo", hasItem("CONFLITO_DOCENTE_MULTICURSO")))
                .andExpect(jsonPath("$.conflitos[*].codigo", hasItem("INDISPONIBILIDADE_DOCENTE_CAMADA_4")))
                .andExpect(jsonPath("$.conflitos[*].codigo", hasItem("RES_23_2019_MAX_7H_DIA")))
                .andExpect(jsonPath("$.conflitos[*].codigo", hasItem("RES_23_2019_DEVOLUCAO_48H")))
                .andExpect(content().string(not(containsString(tituloPrivadoSigiloso))));
    }

    @Test
    @DisplayName("RF13: Deve retornar HTTP 400 quando o cabeçalho Authorization Bearer não for enviado")
    void deveRetornar400QuandoSemTokenBearer() throws Exception {
        DetectarConflitoRequestDto candidato = new DetectarConflitoRequestDto();
        candidato.setCamada(CamadaEventoEnum.DISCIPLINA);
        candidato.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        candidato.setTitulo("Prova sem token");
        candidato.setDataEvento(LocalDate.of(2026, 6, 20));

        mockMvc.perform(post("/motor-conflito/detectar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidato)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    private CenarioRf13 prepararCenarioBase() {
        ModalidadeEnsino superior = new ModalidadeEnsino();
        superior.setCodigo("SUPERIOR");
        superior.setNome("Ensino Superior");
        superior.setNivelEnsino("GRADUACAO");
        superior.setRegimePadrao("SEMESTRAL");
        superior.setAtiva(Boolean.TRUE);
        superior = modalidadeRepository.save(superior);

        Curso cursoAds = new Curso();
        cursoAds.setModalidadeId(superior.getId());
        cursoAds.setCodigo("ADS_RF13");
        cursoAds.setSigla("ADS13");
        cursoAds.setNome("Análise e Desenvolvimento de Sistemas");
        cursoAds.setTurnoPadrao(TurnoEnum.NOTURNO);
        cursoAds = cursoRepository.save(cursoAds);

        Curso cursoMind = new Curso();
        cursoMind.setModalidadeId(superior.getId());
        cursoMind.setCodigo("MIND_RF13");
        cursoMind.setSigla("MIND13");
        cursoMind.setNome("Manutenção Industrial");
        cursoMind.setTurnoPadrao(TurnoEnum.NOTURNO);
        cursoMind = cursoRepository.save(cursoMind);

        PeriodoLetivo periodo = new PeriodoLetivo();
        periodo.setModalidadeId(superior.getId());
        periodo.setCodigo("2026.1-RF13");
        periodo.setAno(2026);
        periodo.setSemestre(1);
        periodo.setDataInicio(LocalDate.of(2026, 2, 1));
        periodo.setDataFim(LocalDate.of(2026, 7, 20));
        periodo.setEmAndamento(Boolean.TRUE);
        periodo = periodoLetivoRepository.save(periodo);

        Disciplina d1 = criarDisciplina(cursoAds.getId(), "PRG04-RF13", "PRG04", "Programação IV");
        Disciplina d2 = criarDisciplina(cursoAds.getId(), "BD02-RF13", "BD02", "Banco de Dados II");
        Disciplina dMind = criarDisciplina(cursoMind.getId(), "AUT01-RF13", "AUT01", "Automação Industrial");

        Usuario uDocente = criarUsuario("prof.rf13", "prof.rf13@ifba.edu.br", "Prof. André MultiCurso", PapelUsuarioEnum.DOCENTE);
        PerfilDocente docente = new PerfilDocente();
        docente.setUsuarioId(uDocente.getId());
        docente.setSiape("20261301");
        docente.setAtivo(Boolean.TRUE);
        docente = perfilDocenteRepository.save(docente);

        vincularDocenteCurso(docente.getId(), cursoAds.getId(), true);
        vincularDocenteCurso(docente.getId(), cursoMind.getId(), false);

        Usuario uOutroDocente = criarUsuario("prof2.rf13", "prof2.rf13@ifba.edu.br", "Profa. Carla", PapelUsuarioEnum.DOCENTE);
        PerfilDocente outroDocente = new PerfilDocente();
        outroDocente.setUsuarioId(uOutroDocente.getId());
        outroDocente.setSiape("20261302");
        outroDocente.setAtivo(Boolean.TRUE);
        outroDocente = perfilDocenteRepository.save(outroDocente);
        vincularDocenteCurso(outroDocente.getId(), cursoAds.getId(), true);

        Usuario uEst = criarUsuario("est.rf13", "est.rf13@ifba.edu.br", "João Pedro Estudante", PapelUsuarioEnum.ESTUDANTE);
        PerfilEstudante est = new PerfilEstudante();
        est.setUsuarioId(uEst.getId());
        est.setCursoId(cursoAds.getId());
        est.setMatriculaSuap("2026130001");
        est.setSemestreIngresso("2025.1");
        est.setSemestreAtual(3);
        est.setAcompanhamentoNapne(Boolean.TRUE);
        est.setAtivo(Boolean.TRUE);
        est = perfilEstudanteRepository.save(est);

        FaixaHorarioCampus m12 = criarFaixa("M12_RF13", TurnoEnum.MATUTINO, 1, LocalTime.of(7, 30), LocalTime.of(9, 10));
        FaixaHorarioCampus m34 = criarFaixa("M34_RF13", TurnoEnum.MATUTINO, 2, LocalTime.of(9, 20), LocalTime.of(11, 0));
        FaixaHorarioCampus n12 = criarFaixa("N12_RF13", TurnoEnum.NOTURNO, 3, LocalTime.of(18, 30), LocalTime.of(20, 10));
        FaixaHorarioCampus n34 = criarFaixa("N34_RF13", TurnoEnum.NOTURNO, 4, LocalTime.of(20, 20), LocalTime.of(22, 0));

        OfertaDisciplina oferta1 = criarOferta(cursoAds.getId(), periodo.getId(), d1.getId(), docente.getId(), "DIARIO-RF13-1");
        OfertaDisciplina oferta2 = criarOferta(cursoAds.getId(), periodo.getId(), d2.getId(), outroDocente.getId(), "DIARIO-RF13-2");
        OfertaDisciplina ofertaMind = criarOferta(cursoMind.getId(), periodo.getId(), dMind.getId(), docente.getId(), "DIARIO-RF13-M");

        matricular(oferta1.getId(), est.getId());
        matricular(oferta2.getId(), est.getId());

        String tokenDocente = jwtService.gerarToken(uDocente);
        return new CenarioRf13(
                cursoAds, cursoMind, uDocente, docente, outroDocente,
                oferta1, oferta2, ofertaMind, m12, m34, n12, n34, tokenDocente
        );
    }

    private void criarSessao(Long cursoId, Long ofertaId, Long faixaId, Long docenteId, LocalDate data) {
        SessaoAula s = new SessaoAula();
        s.setCursoId(cursoId);
        s.setOfertaDisciplinaId(ofertaId);
        s.setFaixaHorarioId(faixaId);
        s.setDocenteEfetivoId(docenteId);
        s.setDataAula(data);
        s.setStatus(StatusSessaoAulaEnum.CONFIRMADA);
        sessaoAulaRepository.save(s);
    }

    private void vincularDocenteCurso(Long docenteId, Long cursoId, boolean principal) {
        DocenteCurso dc = new DocenteCurso();
        dc.setPerfilDocenteId(docenteId);
        dc.setCursoId(cursoId);
        dc.setAtuacaoPrincipal(principal);
        dc.setAtivo(Boolean.TRUE);
        docenteCursoRepository.save(dc);
    }

    private Disciplina criarDisciplina(Long cursoId, String codigo, String sigla, String nome) {
        Disciplina d = new Disciplina();
        d.setCursoId(cursoId);
        d.setCodigo(codigo);
        d.setSigla(sigla);
        d.setNome(nome);
        d.setSemestreIdeal(4);
        d.setCargaHorariaTotal(60);
        return disciplinaRepository.save(d);
    }

    private Usuario criarUsuario(String login, String email, String nome, PapelUsuarioEnum papel) {
        Usuario u = new Usuario();
        u.setLogin(login);
        u.setEmail(email);
        u.setHashAcesso("$2a$10$7EqJtq98hPqEX7fNZaFWoOHi7l6W1rQ8K4vP5x4G0C3Q0mQ2p7W2a");
        u.setNomeCompleto(nome);
        u.setPapelPrincipal(papel);
        u.setAtivo(Boolean.TRUE);
        return usuarioRepository.save(u);
    }

    private FaixaHorarioCampus criarFaixa(String codigo, TurnoEnum turno, int ordem, LocalTime inicio, LocalTime fim) {
        FaixaHorarioCampus faixa = new FaixaHorarioCampus();
        faixa.setCodigo(codigo);
        faixa.setTurno(turno);
        faixa.setOrdem(ordem);
        faixa.setHoraInicio(inicio);
        faixa.setHoraFim(fim);
        faixa.setQuantidadeTempos(2);
        faixa.setAtiva(Boolean.TRUE);
        return faixaHorarioCampusRepository.save(faixa);
    }

    private OfertaDisciplina criarOferta(Long cursoId, Long periodoId, Long disciplinaId, Long docenteId, String diario) {
        OfertaDisciplina oferta = new OfertaDisciplina();
        oferta.setCursoId(cursoId);
        oferta.setPeriodoLetivoId(periodoId);
        oferta.setDisciplinaId(disciplinaId);
        oferta.setDocenteResponsavelId(docenteId);
        oferta.setDiarioSuap(diario);
        oferta.setCodigoOferta(diario);
        oferta.setAtiva(Boolean.TRUE);
        return ofertaDisciplinaRepository.save(oferta);
    }

    private void matricular(Long ofertaId, Long estudanteId) {
        Matricula m = new Matricula();
        m.setOfertaDisciplinaId(ofertaId);
        m.setPerfilEstudanteId(estudanteId);
        m.setOrigemMatricula(OrigemMatriculaEnum.MANUAL);
        m.setStatus(StatusMatriculaEnum.CURSANDO);
        matriculaRepository.save(m);
    }

    private record CenarioRf13(
            Curso cursoAds,
            Curso cursoMind,
            Usuario usuarioDocente,
            PerfilDocente docente,
            PerfilDocente docenteOutro,
            OfertaDisciplina oferta1,
            OfertaDisciplina oferta2,
            OfertaDisciplina ofertaMind,
            FaixaHorarioCampus faixaM12,
            FaixaHorarioCampus faixaM34,
            FaixaHorarioCampus faixaN12,
            FaixaHorarioCampus faixaN34,
            String tokenDocente
    ) {
    }
}
