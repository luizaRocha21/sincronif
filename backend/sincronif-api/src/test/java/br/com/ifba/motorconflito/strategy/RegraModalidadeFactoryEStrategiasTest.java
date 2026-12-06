package br.com.ifba.motorconflito.strategy;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.SeveridadeConflitoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testes unitários JUnit 5 para {@link RegraIntegradoStrategy}, {@link RegraProejaStrategy}
 * e registro das três estratégias na {@link RegraModalidadeFactory}.
 *
 * @author Equipe SincronIF
 */
class RegraModalidadeFactoryEStrategiasTest {

    private RegraSuperiorStrategy superiorStrategy;
    private RegraIntegradoStrategy integradoStrategy;
    private RegraProejaStrategy proejaStrategy;
    private RegraModalidadeFactory factory;

    @BeforeEach
    void setUp() {
        this.superiorStrategy = new RegraSuperiorStrategy();
        this.integradoStrategy = new RegraIntegradoStrategy();
        this.proejaStrategy = new RegraProejaStrategy();
        ModalidadeEnsinoRepository modalidadeRepoMock = Mockito.mock(ModalidadeEnsinoRepository.class);
        this.factory = new RegraModalidadeFactory(
                List.of(superiorStrategy, integradoStrategy, proejaStrategy),
                modalidadeRepoMock
        );
    }

    @Test
    @DisplayName("RegraModalidadeFactory deve resolver SUPERIOR, TECNICO_INTEGRADO (e alias INTEGRADO) e PROEJA")
    void deveResolverTodasAsTresEstrategiasRegistradas() {
        assertThat(factory.listarCodigosRegistrados())
                .containsExactlyInAnyOrder("SUPERIOR", "TECNICO_INTEGRADO", "PROEJA");
        assertThat(factory.obterPorCodigo("SUPERIOR")).isSameAs(superiorStrategy);
        assertThat(factory.obterPorCodigo("TECNICO_INTEGRADO")).isSameAs(integradoStrategy);
        assertThat(factory.obterPorCodigo("INTEGRADO")).isSameAs(integradoStrategy);
        assertThat(factory.obterPorCodigo("PROEJA")).isSameAs(proejaStrategy);
    }

    @Test
    @DisplayName("RegraIntegradoStrategy: deve validar regime anual (200 dias, 3 unidades), exigência de TurmaBase e limite de 8h/dia")
    void deveValidarRegrasDoTecnicoIntegrado() {
        assertThat(integradoStrategy.getRegimeLetivo()).isEqualTo("ANUAL");
        assertThat(integradoStrategy.getMinimoDiasLetivos()).isEqualTo(200);
        assertThat(integradoStrategy.getQuantidadeUnidades()).isEqualTo(3);
        assertThat(integradoStrategy.isExigeTurmaBase()).isTrue();

        EventoAcademico provaSemTurmaBase = new EventoAcademico();
        provaSemTurmaBase.setId(100L);
        provaSemTurmaBase.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaSemTurmaBase.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaSemTurmaBase.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaSemTurmaBase.setTitulo("Avaliação I Unidade - Informática Integrado");
        provaSemTurmaBase.setDataEvento(LocalDate.of(2026, 4, 20));
        provaSemTurmaBase.setTurmaBaseId(null);

        ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                provaSemTurmaBase,
                9,
                4,
                List.of(),
                1
        );

        List<RegraModalidadeViolacao> violacoes = integradoStrategy.avaliarRegrasEvento(contexto);

        assertThat(violacoes)
                .anySatisfy(v -> {
                    assertThat(v.codigoRegra()).isEqualTo("INTEGRADO_EXIGE_TURMA_BASE");
                    assertThat(v.severidade()).isEqualTo(SeveridadeConflitoEnum.CRITICA);
                })
                .anySatisfy(v -> {
                    assertThat(v.codigoRegra()).isEqualTo("INTEGRADO_MAX_8H_DIA");
                    assertThat(v.severidade()).isEqualTo(SeveridadeConflitoEnum.CRITICA);
                })
                .anySatisfy(v -> {
                    assertThat(v.codigoRegra()).isEqualTo("INTEGRADO_ALERTA_NAPNE");
                    assertThat(v.severidade()).isEqualTo(SeveridadeConflitoEnum.INFORMATIVA);
                });
    }

    @Test
    @DisplayName("RegraProejaStrategy: deve validar regime semestral (100 dias), limite de 6h/dia e intervalo de 48h entre provas")
    void deveValidarRegrasDoProeja() {
        assertThat(proejaStrategy.getRegimeLetivo()).isEqualTo("SEMESTRAL");
        assertThat(proejaStrategy.getMinimoDiasLetivos()).isEqualTo(100);
        assertThat(proejaStrategy.getMaxHorasAulaPorDia()).isEqualTo(6);

        EventoAcademico prova1 = new EventoAcademico();
        prova1.setId(200L);
        prova1.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        prova1.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        prova1.setTitulo("Avaliação I - PROEJA");
        prova1.setDataEvento(LocalDate.of(2026, 5, 10));

        EventoAcademico prova2 = new EventoAcademico();
        prova2.setId(201L);
        prova2.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        prova2.setStatus(StatusEventoAcademicoEnum.PREVISTO);
        prova2.setTitulo("Avaliação II - PROEJA");
        prova2.setDataEvento(LocalDate.of(2026, 5, 11));

        ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                prova2,
                7,
                2,
                List.of(prova1, prova2),
                0
        );

        List<RegraModalidadeViolacao> violacoes = proejaStrategy.avaliarRegrasEvento(contexto);

        assertThat(violacoes)
                .anySatisfy(v -> {
                    assertThat(v.codigoRegra()).isEqualTo("PROEJA_MAX_6H_DIA");
                    assertThat(v.severidade()).isEqualTo(SeveridadeConflitoEnum.MODERADA);
                })
                .anySatisfy(v -> {
                    assertThat(v.codigoRegra()).isEqualTo("PROEJA_DEVOLUCAO_48H");
                    assertThat(v.severidade()).isEqualTo(SeveridadeConflitoEnum.CRITICA);
                });
    }
}
