package br.com.ifba.reposicao.service;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.reposicao.dto.AceitarAcordoLiberacaoRequestDto;
import br.com.ifba.reposicao.entity.AcordoLiberacao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Contrato de serviço para {@link AcordoLiberacao} em opções nível {@code AMARELO},
 * incluindo o aceite transacional com criação automática da {@code SessaoAula} do tipo
 * {@code REPOSICAO}, vinculação em {@code sessaoGeradaId} e notificação dos envolvidos
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface AcordoLiberacaoIService {

    Page<AcordoLiberacao> findAll(Pageable pageable);

    Page<AcordoLiberacao> findByCursoId(Long cursoId, Pageable pageable);

    Page<AcordoLiberacao> findBySessaoAulaId(Long sessaoAulaId, Pageable pageable);

    Page<AcordoLiberacao> findBySolicitacaoReposicaoId(Long solicitacaoReposicaoId, Pageable pageable);

    Page<AcordoLiberacao> findByStatus(StatusFluxoAprovacaoEnum status, Pageable pageable);

    AcordoLiberacao findById(Long id);

    AcordoLiberacao save(AcordoLiberacao acordo, Long usuarioAutenticadoId);

    void update(AcordoLiberacao acordo, Long usuarioAutenticadoId);

    void delete(Long id, Long usuarioAutenticadoId);

    AceiteAcordoLiberacaoResultado aceitarAcordo(
            Long acordoId,
            AceitarAcordoLiberacaoRequestDto request,
            Long usuarioAutenticadoId);
}
