package br.com.ifba.motorconflito.strategy;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.infrastructure.enums.SeveridadeConflitoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testes unitários JUnit 5 para as regras normativas da Resolução CONSUP/IFBA nº 23/2019
 * implementadas em {@link RegraSuperiorStrategy}: limite máximo de 7h-aula/dia, devolução
 * mínima de 48h antes da próxima prova e alerta agregado NAPNE (LGPD).
 *
 * @author Equipe SincronIF
 */
class RegraSuperiorStrategyTest {

    private RegraSuperiorStrategy strategy;

    @BeforeEach
    void setUp() {
        this.strategy = new RegraSuperiorStrategy();
    }

    @Test
    @DisplayName("Deve aprovar sem violações quando carga diária for exatamente 7h-aula e intervalo entre provas for exatamente 48h (2 dias)")
    void deveAprovarQuandoDentroDosLimitesExatosDe7hE48h() {
        EventoAcademico provaAnterior = criarProva(10L, "Prova I", LocalDate.of(2026, 6, 10), StatusEventoAcademicoEnum.CONFIRMADO);
        EventoAcademico novaProva = criarProva(11L, "Prova II", LocalDate.of(2026, 6, 12), StatusEventoAcademicoEnum.CONFIRMADO);

        ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                novaProva,
                7,
                0,
                List.of(provaAnterior, novaProva),
                0
        );

        List<RegraModalidadeViolacao> violacoes = strategy.avaliarRegrasEvento(contexto);

        assertThat(strategy.getCodigoModalidade()).isEqualTo("SUPERIOR");
        assertThat(strategy.isAtiva()).isTrue();
        assertThat(strategy.getMaxHorasAulaPorDia()).isEqualTo(7);
        assertThat(strategy.getMinHorasDevolucaoAntesProximaProva()).isEqualTo(48);
        assertThat(violacoes).isEmpty();
    }

    @Test
    @DisplayName("Regra 7h/dia: Deve reportar violação CRITICA para evento CONFIRMADO com 8h-aula/dia")
    void deveReportarViolacaoCriticaQuandoExceder7HorasAulaDiaEmEventoConfirmado() {
        EventoAcademico provaConfirmada = criarProva(20L, "Avaliação Final", LocalDate.of(2026, 6, 15), StatusEventoAcademicoEnum.CONFIRMADO);

        ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                provaConfirmada,
                8,
                5,
                List.of(),
                0
        );

        List<RegraModalidadeViolacao> violacoes = strategy.avaliarRegrasEvento(contexto);

        assertThat(violacoes).hasSize(1);
        RegraModalidadeViolacao violacao = violacoes.get(0);
        assertThat(violacao.codigoRegra()).isEqualTo("RES_23_2019_MAX_7H_DIA");
        assertThat(violacao.severidade()).isEqualTo(SeveridadeConflitoEnum.CRITICA);
        assertThat(violacao.normaReferencia()).isEqualTo("Resolução CONSUP/IFBA nº 23/2019");
        assertThat(violacao.qtdEstudantesAfetados()).isEqualTo(5);
        assertThat(violacao.mensagem()).contains("8h-aula/dia").contains("7h-aula/dia");
    }

    @Test
    @DisplayName("Regra 7h/dia: Deve reportar violação MODERADA para evento PREVISTO com mais de 7h-aula/dia")
    void deveReportarViolacaoModeradaQuandoExceder7HorasAulaDiaEmEventoPrevisto() {
        EventoAcademico provaPrevista = criarProva(21L, "Avaliação Prevista", LocalDate.of(2026, 6, 16), StatusEventoAcademicoEnum.PREVISTO);

        ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                provaPrevista,
                9,
                2,
                List.of(),
                0
        );

        List<RegraModalidadeViolacao> violacoes = strategy.avaliarRegrasEvento(contexto);

        assertThat(violacoes).hasSize(1);
        assertThat(violacoes.get(0).codigoRegra()).isEqualTo("RES_23_2019_MAX_7H_DIA");
        assertThat(violacoes.get(0).severidade()).isEqualTo(SeveridadeConflitoEnum.MODERADA);
    }

    @Test
    @DisplayName("Regra 48h: Deve reportar violação CRITICA quando provas da mesma oferta tiverem intervalo inferior a 48h (1 dia)")
    void deveReportarViolacaoDevolucao48hQuandoIntervaloInferiorA48h() {
        EventoAcademico prova1 = criarProva(30L, "Prova I", LocalDate.of(2026, 6, 20), StatusEventoAcademicoEnum.CONFIRMADO);
        EventoAcademico provaCancelada = criarProva(31L, "Prova Cancelada", LocalDate.of(2026, 6, 21), StatusEventoAcademicoEnum.CANCELADO);
        EventoAcademico prova2 = criarProva(32L, "Prova II", LocalDate.of(2026, 6, 21), StatusEventoAcademicoEnum.PREVISTO);

        ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                prova2,
                4,
                0,
                List.of(prova1, provaCancelada, prova2),
                0
        );

        List<RegraModalidadeViolacao> violacoes = strategy.avaliarRegrasEvento(contexto);

        assertThat(violacoes).hasSize(1);
        RegraModalidadeViolacao violacao = violacoes.get(0);
        assertThat(violacao.codigoRegra()).isEqualTo("RES_23_2019_DEVOLUCAO_48H");
        assertThat(violacao.severidade()).isEqualTo(SeveridadeConflitoEnum.CRITICA);
        assertThat(violacao.normaReferencia()).isEqualTo("Resolução CONSUP/IFBA nº 23/2019");
        assertThat(violacao.mensagem()).contains("48h").contains("Prova I");
    }

    @Test
    @DisplayName("Regra 48h: Deve reportar severidade MODERADA quando ambas as provas com intervalo < 48h estiverem PREVISTAS")
    void deveReportarViolacao48hModeradaQuandoAmbasPrevistas() {
        EventoAcademico prova1 = criarProva(40L, "Prova Parcial A", LocalDate.of(2026, 7, 1), StatusEventoAcademicoEnum.PREVISTO);
        EventoAcademico prova2 = criarProva(41L, "Prova Parcial B", LocalDate.of(2026, 7, 2), StatusEventoAcademicoEnum.PREVISTO);

        ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                prova2,
                6,
                0,
                List.of(prova1, prova2),
                3
        );

        List<RegraModalidadeViolacao> violacoes = strategy.avaliarRegrasEvento(contexto);

        assertThat(violacoes).hasSize(2);
        assertThat(violacoes)
                .anySatisfy(v -> {
                    assertThat(v.codigoRegra()).isEqualTo("RES_23_2019_DEVOLUCAO_48H");
                    assertThat(v.severidade()).isEqualTo(SeveridadeConflitoEnum.MODERADA);
                })
                .anySatisfy(v -> {
                    assertThat(v.codigoRegra()).isEqualTo("RES_23_2019_ALERTA_NAPNE");
                    assertThat(v.severidade()).isEqualTo(SeveridadeConflitoEnum.INFORMATIVA);
                    assertThat(v.qtdEstudantesAfetados()).isEqualTo(3);
                });
    }

    private EventoAcademico criarProva(Long id, String titulo, LocalDate data, StatusEventoAcademicoEnum status) {
        EventoAcademico prova = new EventoAcademico();
        prova.setId(id);
        prova.setTitulo(titulo);
        prova.setDataEvento(data);
        prova.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        prova.setStatus(status);
        return prova;
    }
}
