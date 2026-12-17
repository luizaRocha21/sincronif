package br.com.ifba.sessaoaula.controller;

import br.com.ifba.docente.service.DocenteImpactoEnriquecimentoIService;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.sessaoaula.dto.AlertaDeslocamentoGetResponseDto;
import br.com.ifba.sessaoaula.dto.SessaoAulaAlterarStatusRequestDto;
import br.com.ifba.sessaoaula.dto.SessaoAulaAlterarStatusResponseDto;
import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
import br.com.ifba.sessaoaula.dto.SessaoAulaPostRequestDto;
import br.com.ifba.sessaoaula.dto.SessaoAulaPutRequestDto;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.service.AlertaDeslocamentoIService;
import br.com.ifba.sessaoaula.service.AlteracaoStatusSessaoResultado;
import br.com.ifba.sessaoaula.service.SessaoAulaIService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Controlador REST para gerenciamento de sessões de aula (soft delete via excluidoEm)
 * e alteração de status com recálculo em cascata RF12 (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/sessoes-aula")
@RequiredArgsConstructor
public class SessaoAulaController {

    private final SessaoAulaIService sessaoAulaService;
    private final AlertaDeslocamentoIService alertaDeslocamentoService;
    private final DocenteImpactoEnriquecimentoIService docenteImpactoEnriquecimentoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista sessões de aula ativas (não excluídas) de forma paginada, com filtros opcionais
     * e métricas de deslocamento calculadas em tempo real.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (filtra automaticamente registros com excluidoEm IS NULL)
     * @param cursoId Identificador opcional do curso.
     * @param ofertaDisciplinaId Identificador opcional da oferta de disciplina.
     * @param dataAula Data opcional das sessões (ISO yyyy-MM-dd).
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de SessaoAulaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<SessaoAulaGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId,
            @RequestParam(name = "dataAula", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataAula,
            Pageable pageable) {
        Page<SessaoAula> sessoesPage;
        if (ofertaDisciplinaId != null) {
            sessoesPage = sessaoAulaService.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
        } else if (dataAula != null) {
            sessoesPage = sessaoAulaService.findByDataAula(dataAula, pageable);
        } else if (cursoId != null) {
            sessoesPage = sessaoAulaService.findByCursoId(cursoId, pageable);
        } else {
            sessoesPage = sessaoAulaService.findAll(pageable);
        }

        List<LocalDate> datasPresentes = sessoesPage.getContent().stream()
                .map(SessaoAula::getDataAula)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, AlertaDeslocamento> alertasPorSessaoId =
                alertaDeslocamentoService.calcularAlertasTempoRealParaDatas(datasPresentes);

        List<SessaoAula> sessoesContent = sessoesPage.getContent();
        List<SessaoAulaGetResponseDto> dtos = sessoesContent.stream()
                .map(sessao -> toEnrichedDto(sessao, alertasPorSessaoId.get(sessao.getId())))
                .toList();
        docenteImpactoEnriquecimentoService.enriquecerSessoesDto(
                sessoesContent, dtos, AuthContextHolder.getUsuarioId());

        Page<SessaoAulaGetResponseDto> page = new PageImpl<>(
                dtos, sessoesPage.getPageable(), sessoesPage.getTotalElements());
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma sessão de aula ativa pelo identificador único com métricas de deslocamento em tempo real.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da sessão de aula.
     * @return ResponseEntity contendo SessaoAulaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SessaoAulaGetResponseDto> findById(@PathVariable Long id) {
        SessaoAula sessao = sessaoAulaService.findById(id);
        Map<Long, AlertaDeslocamento> alertas = sessao.getDataAula() != null
                ? alertaDeslocamentoService.calcularAlertasTempoRealParaDatas(List.of(sessao.getDataAula()))
                : Map.of();
        SessaoAulaGetResponseDto dto = toEnrichedDto(sessao, alertas.get(sessao.getId()));
        docenteImpactoEnriquecimentoService.enriquecerSessoesDto(
                List.of(sessao), List.of(dto), AuthContextHolder.getUsuarioId());
        return ResponseEntity.status(HttpStatus.OK).body(dto);
    }

    private SessaoAulaGetResponseDto toEnrichedDto(SessaoAula sessao, AlertaDeslocamento alerta) {
        SessaoAulaGetResponseDto dto = objectMapperUtil.map(sessao, SessaoAulaGetResponseDto.class);
        if (alerta != null) {
            dto.setQtdAlunosTotal(alerta.getQtdAlunosTotal());
            dto.setQtdAlunosDeslocamento(alerta.getQtdAlunosDeslocamento());
            dto.setQtdAlunosAulaUnica(alerta.getQtdAlunosAulaUnica());
            dto.setMenorHorarioSaida(alerta.getMenorHorarioSaida());
            dto.setMenorSaidaAulaUnica(alerta.getMenorSaidaAulaUnica());
            dto.setNivelAlerta(alerta.getNivelAlerta());
        } else {
            dto.setQtdAlunosTotal(0);
            dto.setQtdAlunosDeslocamento(0);
            dto.setQtdAlunosAulaUnica(0);
        }
        dto.setEhMinhaDisciplina(Boolean.TRUE);
        return dto;
    }

    /**
     * Cadastra uma nova sessão de aula e inicializa seu alerta de deslocamento agregado (1:1).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da sessão de aula.
     * @return ResponseEntity contendo a sessão salva (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SessaoAulaGetResponseDto> save(@RequestBody @Valid SessaoAulaPostRequestDto dto) {
        SessaoAula salva = sessaoAulaService.save(objectMapperUtil.map(dto, SessaoAula.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, SessaoAulaGetResponseDto.class));
    }

    /**
     * Atualiza uma sessão de aula ativa existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da sessão de aula.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid SessaoAulaPutRequestDto dto) {
        sessaoAulaService.update(objectMapperUtil.map(dto, SessaoAula.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Altera o status operacional de uma sessão (PENDENTE, CONFIRMADA, NEGADA ou ASSINCRONA)
     * com comentário docente opcional e dispara recálculo em cascata RF12 ao marcar NEGADA ou ASSINCRONA.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (RF12: atualiza qtdAlunosAulaUnica e menorSaidaAulaUnica das demais sessões do dia)
     * @param dto Identificador da sessão, novo status e comentário docente.
     * @return ResponseEntity contendo sessão atualizada e alertas recalculados (200 OK).
     */
    @PutMapping(
            path = "/alterar-status",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SessaoAulaAlterarStatusResponseDto> alterarStatus(
            @RequestBody @Valid SessaoAulaAlterarStatusRequestDto dto) {
        AlteracaoStatusSessaoResultado resultado = sessaoAulaService.alterarStatus(
                dto.getId(), dto.getStatus(), dto.getComentarioDocente());

        SessaoAulaGetResponseDto sessaoDto = objectMapperUtil.map(
                resultado.sessaoAtualizada(), SessaoAulaGetResponseDto.class);
        List<AlertaDeslocamento> alertas = resultado.alertasAtualizados() != null
                ? resultado.alertasAtualizados()
                : List.of();
        List<AlertaDeslocamentoGetResponseDto> alertasDto = objectMapperUtil.mapAll(
                alertas, AlertaDeslocamentoGetResponseDto.class);

        SessaoAulaAlterarStatusResponseDto response = new SessaoAulaAlterarStatusResponseDto(
                sessaoDto,
                resultado.recalculoCascataExecutado(),
                alertasDto.size(),
                alertasDto
        );
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Realiza soft delete (preenchendo excluidoEm) em uma sessão de aula pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da sessão de aula.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sessaoAulaService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
