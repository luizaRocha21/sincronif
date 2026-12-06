package br.com.ifba.sessaoaula.controller;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.modalidade.entity.ModalidadeEnsino;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.sessaoaula.dto.SessaoAulaAlterarStatusRequestDto;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.service.SessaoAulaIService;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração JUnit 5 + MockMvc + H2 para o recálculo em cascata de aula única
 * e alertas agregados de deslocamento intermunicipal (RF12 / LGPD).
 *
 * @author Equipe SincronIF
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@Transactional
@RequiredArgsConstructor
class RecalculoCascataRf12IntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final ModalidadeEnsinoRepository modalidadeRepository;
    private final CursoRepository cursoRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final MatriculaRepository matriculaRepository;
    private final SessaoAulaIService sessaoAulaService;

    @Test
    @DisplayName("RF12: Ao marcar aula como NEGADA, deve recalcular em cascata qtd_alunos_aula_unica e menor_saida_aula_unica na aula remanescente do dia")
    void deveRecalcularEmCascataQuandoSessaoForMarcadaComoNegada() throws Exception {
        CenarioRf12 cenario = prepararCenarioDuasAulasNoMesmoDia();

        // Antes da negação: ambos os estudantes possuem 2 aulas presenciais ativas no dia (aula única = 0)
        mockMvc.perform(get("/alertas-deslocamento/findbysessao/{sessaoAulaId}", cenario.sessao2().getId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.qtd_alunos_total").value(2))
                .andExpect(jsonPath("$.qtd_alunos_deslocamento").value(2))
                .andExpect(jsonPath("$.qtd_alunos_aula_unica").value(0))
                .andExpect(jsonPath("$.menor_horario_saida").value("16:30:00"))
                .andExpect(jsonPath("$.menor_saida_aula_unica").value(nullValue()))
                .andExpect(jsonPath("$.nivel_alerta").value("NORMAL"));

        // Docente marca Sessao 1 (N12) como NEGADA -> dispara recálculo em cascata RF12
        SessaoAulaAlterarStatusRequestDto negacaoDto = new SessaoAulaAlterarStatusRequestDto(
                cenario.sessao1().getId(),
                StatusSessaoAulaEnum.NEGADA,
                "Participação em banca avaliadora do campus."
        );

        mockMvc.perform(put("/sessoes-aula/alterar-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negacaoDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessao.id").value(cenario.sessao1().getId()))
                .andExpect(jsonPath("$.sessao.status").value("NEGADA"))
                .andExpect(jsonPath("$.sessao.comentario_docente").value("Participação em banca avaliadora do campus."))
                .andExpect(jsonPath("$.recalculo_cascata_executado").value(true))
                .andExpect(jsonPath("$.total_alertas_atualizados_no_dia").value(2));

        // Alerta da sessão 1 (NEGADA) passa para VIAGEM_CANCELADA_TOTAL com 0 alunos em aula única
        mockMvc.perform(get("/alertas-deslocamento/findbysessao/{sessaoAulaId}", cenario.sessao1().getId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivel_alerta").value("VIAGEM_CANCELADA_TOTAL"))
                .andExpect(jsonPath("$.qtd_alunos_aula_unica").value(0));

        // Alerta da sessão 2 (remanescente N34) recebe recálculo em cascata RF12 (2 alunos em aula única, menor saída 16:30)
        mockMvc.perform(get("/alertas-deslocamento/findbysessao/{sessaoAulaId}", cenario.sessao2().getId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivel_alerta").value("ATENCAO_AULA_UNICA"))
                .andExpect(jsonPath("$.qtd_alunos_total").value(2))
                .andExpect(jsonPath("$.qtd_alunos_deslocamento").value(2))
                .andExpect(jsonPath("$.qtd_alunos_aula_unica").value(2))
                .andExpect(jsonPath("$.menor_saida_aula_unica").value("16:30:00"));
    }

    @Test
    @DisplayName("RF12: Deve recalcular em cascata ao marcar ASSINCRONA e reverter para NORMAL ao reativar como CONFIRMADA")
    void deveRecalcularAoMarcarAssincronaEReverterAoReativar() throws Exception {
        CenarioRf12 cenario = prepararCenarioDuasAulasNoMesmoDia();

        // Marca Sessão 1 como ASSINCRONA -> Sessão 2 passa para ATENCAO_AULA_UNICA
        SessaoAulaAlterarStatusRequestDto assincronaDto = new SessaoAulaAlterarStatusRequestDto(
                cenario.sessao1().getId(),
                StatusSessaoAulaEnum.ASSINCRONA,
                "Atividade dirigida disponível no Classroom."
        );

        mockMvc.perform(put("/sessoes-aula/alterar-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assincronaDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recalculo_cascata_executado").value(true));

        mockMvc.perform(get("/alertas-deslocamento/findbysessao/{sessaoAulaId}", cenario.sessao2().getId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivel_alerta").value("ATENCAO_AULA_UNICA"))
                .andExpect(jsonPath("$.qtd_alunos_aula_unica").value(2))
                .andExpect(jsonPath("$.menor_saida_aula_unica").value("16:30:00"));

        // Reativa Sessão 1 como CONFIRMADA -> cascata reverte Sessão 2 para NORMAL (qtd_alunos_aula_unica = 0)
        SessaoAulaAlterarStatusRequestDto reativarDto = new SessaoAulaAlterarStatusRequestDto(
                cenario.sessao1().getId(),
                StatusSessaoAulaEnum.CONFIRMADA,
                "Aula presencial retomada normalmente."
        );

        mockMvc.perform(put("/sessoes-aula/alterar-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reativarDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recalculo_cascata_executado").value(true));

        mockMvc.perform(get("/alertas-deslocamento/findbysessao/{sessaoAulaId}", cenario.sessao2().getId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivel_alerta").value("NORMAL"))
                .andExpect(jsonPath("$.qtd_alunos_aula_unica").value(0));
    }

    private CenarioRf12 prepararCenarioDuasAulasNoMesmoDia() {
        ModalidadeEnsino superior = new ModalidadeEnsino();
        superior.setCodigo("SUPERIOR_RF12");
        superior.setNome("Superior");
        superior.setNivelEnsino("GRADUACAO");
        superior.setRegimePadrao("SEMESTRAL");
        superior.setAtiva(Boolean.TRUE);
        superior = modalidadeRepository.save(superior);

        Curso ads = new Curso();
        ads.setModalidadeId(superior.getId());
        ads.setCodigo("ADS_RF12");
        ads.setSigla("ADS12");
        ads.setNome("Análise e Desenvolvimento de Sistemas");
        ads.setTurnoPadrao(TurnoEnum.NOTURNO);
        ads = cursoRepository.save(ads);

        PeriodoLetivo periodo = new PeriodoLetivo();
        periodo.setModalidadeId(superior.getId());
        periodo.setCodigo("2026.1-RF12");
        periodo.setAno(2026);
        periodo.setSemestre(1);
        periodo.setDataInicio(LocalDate.of(2026, 2, 1));
        periodo.setDataFim(LocalDate.of(2026, 7, 15));
        periodo.setEmAndamento(Boolean.TRUE);
        periodo = periodoLetivoRepository.save(periodo);

        Disciplina prg04 = criarDisciplina(ads.getId(), "PRG04-RF12", "PRG04", "Programação IV");
        Disciplina bd02 = criarDisciplina(ads.getId(), "BD02-RF12", "BD02", "Banco de Dados II");

        Usuario usuarioDocente = criarUsuario("docente.rf12", "docente.rf12@ifba.edu.br", "Prof. Rafael Silva", PapelUsuarioEnum.DOCENTE);
        PerfilDocente docente = new PerfilDocente();
        docente.setUsuarioId(usuarioDocente.getId());
        docente.setSiape("1987654");
        docente.setTitulacao("Mestre");
        docente = perfilDocenteRepository.save(docente);

        Usuario uEst1 = criarUsuario("est1.rf12", "est1.rf12@ifba.edu.br", "Lucas Lapão", PapelUsuarioEnum.ESTUDANTE);
        Usuario uEst2 = criarUsuario("est2.rf12", "est2.rf12@ifba.edu.br", "Marina João Dourado", PapelUsuarioEnum.ESTUDANTE);

        PerfilEstudante est1 = criarEstudanteIntermunicipal(
                uEst1.getId(), ads.getId(), "20261001RF12", "Lapão", LocalTime.of(16, 30), 75);
        PerfilEstudante est2 = criarEstudanteIntermunicipal(
                uEst2.getId(), ads.getId(), "20261002RF12", "João Dourado", LocalTime.of(17, 15), 45);

        FaixaHorarioCampus faixaN12 = criarFaixa("N12_RF12", TurnoEnum.NOTURNO, 1, LocalTime.of(18, 30), LocalTime.of(20, 10));
        FaixaHorarioCampus faixaN34 = criarFaixa("N34_RF12", TurnoEnum.NOTURNO, 2, LocalTime.of(20, 20), LocalTime.of(22, 0));

        OfertaDisciplina oferta1 = criarOferta(ads.getId(), periodo.getId(), prg04.getId(), docente.getId(), "DIARIO-RF12-01");
        OfertaDisciplina oferta2 = criarOferta(ads.getId(), periodo.getId(), bd02.getId(), docente.getId(), "DIARIO-RF12-02");

        matricular(oferta1.getId(), est1.getId());
        matricular(oferta1.getId(), est2.getId());
        matricular(oferta2.getId(), est1.getId());
        matricular(oferta2.getId(), est2.getId());

        LocalDate dataAula = LocalDate.of(2026, 5, 14);
        SessaoAula sessao1 = new SessaoAula();
        sessao1.setCursoId(ads.getId());
        sessao1.setOfertaDisciplinaId(oferta1.getId());
        sessao1.setFaixaHorarioId(faixaN12.getId());
        sessao1.setDocenteEfetivoId(docente.getId());
        sessao1.setDataAula(dataAula);
        sessao1.setStatus(StatusSessaoAulaEnum.CONFIRMADA);
        sessao1 = sessaoAulaService.save(sessao1);

        SessaoAula sessao2 = new SessaoAula();
        sessao2.setCursoId(ads.getId());
        sessao2.setOfertaDisciplinaId(oferta2.getId());
        sessao2.setFaixaHorarioId(faixaN34.getId());
        sessao2.setDocenteEfetivoId(docente.getId());
        sessao2.setDataAula(dataAula);
        sessao2.setStatus(StatusSessaoAulaEnum.CONFIRMADA);
        sessao2 = sessaoAulaService.save(sessao2);

        return new CenarioRf12(sessao1, sessao2);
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

    private PerfilEstudante criarEstudanteIntermunicipal(
            Long usuarioId, Long cursoId, String matriculaSuap, String cidade, LocalTime saidaCasa, int tempoMin) {
        PerfilEstudante est = new PerfilEstudante();
        est.setUsuarioId(usuarioId);
        est.setCursoId(cursoId);
        est.setMatriculaSuap(matriculaSuap);
        est.setSemestreIngresso("2025.1");
        est.setSemestreAtual(3);
        est.setCidadeResidencia(cidade);
        est.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        est.setHorarioSaidaCasa(saidaCasa);
        est.setTempoMedioDeslocamentoMin(tempoMin);
        est.setAtivo(Boolean.TRUE);
        return perfilEstudanteRepository.save(est);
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

    private record CenarioRf12(SessaoAula sessao1, SessaoAula sessao2) {
    }
}
