package br.com.ifba.oferta.controller;

import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.oferta.dto.GeracaoSessoesResponseDto;
import br.com.ifba.oferta.dto.OfertaDisciplinaGetResponseDto;
import br.com.ifba.oferta.dto.OfertaDisciplinaPostRequestDto;
import br.com.ifba.oferta.dto.OfertaDisciplinaPutRequestDto;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.service.GeracaoSessoesResultado;
import br.com.ifba.oferta.service.OfertaDisciplinaIService;
import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

import java.util.List;
import java.util.Map;

/**
 * Controlador REST para gerenciamento de ofertas de disciplina e geração automática
 * de sessões de aula no período letivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/ofertas-disciplina")
@RequiredArgsConstructor
public class OfertaDisciplinaController {

    private final OfertaDisciplinaIService ofertaDisciplinaService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista ofertas de disciplina paginadas, permitindo filtragem opcional por cursoId ou periodoLetivoId,
     * enriquecidas com código e nome real da disciplina.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param cursoId Identificador opcional do curso.
     * @param periodoLetivoId Identificador opcional do período letivo.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de OfertaDisciplinaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<OfertaDisciplinaGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "periodoLetivoId", required = false) Long periodoLetivoId,
            Pageable pageable) {
        Page<OfertaDisciplina> ofertasPage;
        if (cursoId != null) {
            ofertasPage = ofertaDisciplinaService.findByCursoId(cursoId, pageable);
        } else if (periodoLetivoId != null) {
            ofertasPage = ofertaDisciplinaService.findByPeriodoLetivoId(periodoLetivoId, pageable);
        } else {
            ofertasPage = ofertaDisciplinaService.findAll(pageable);
        }

        Map<Long, Disciplina> disciplinasPorId = ofertaDisciplinaService.buscarDisciplinasPorIds(
                ofertasPage.getContent().stream().map(OfertaDisciplina::getDisciplinaId).toList());
        Page<OfertaDisciplinaGetResponseDto> page = ofertasPage
                .map(oferta -> enriquecerDto(oferta, disciplinasPorId));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Lista as ofertas de disciplina em que o estudante autenticado possui matrícula ativa,
     * já enriquecidas com código, nome real da disciplina e diário SUAP.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.1 para suportar seletores do módulo Materiais & IA
     * @return ResponseEntity contendo lista de OfertaDisciplinaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/minhas", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OfertaDisciplinaGetResponseDto>> listarMinhasOfertas() {
        List<OfertaDisciplina> ofertas = ofertaDisciplinaService.listarMinhasOfertasMatriculadas();
        Map<Long, Disciplina> disciplinasPorId = ofertaDisciplinaService.buscarDisciplinasPorIds(
                ofertas.stream().map(OfertaDisciplina::getDisciplinaId).toList());
        List<OfertaDisciplinaGetResponseDto> dtos = ofertas.stream()
                .map(oferta -> enriquecerDto(oferta, disciplinasPorId))
                .toList();
        return ResponseEntity.status(HttpStatus.OK).body(dtos);
    }

    /**
     * Busca uma oferta de disciplina pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da oferta de disciplina.
     * @return ResponseEntity contendo OfertaDisciplinaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OfertaDisciplinaGetResponseDto> findById(@PathVariable Long id) {
        OfertaDisciplina oferta = ofertaDisciplinaService.findById(id);
        Map<Long, Disciplina> disciplinasPorId = oferta.getDisciplinaId() != null
                ? ofertaDisciplinaService.buscarDisciplinasPorIds(List.of(oferta.getDisciplinaId()))
                : Map.of();
        return ResponseEntity.status(HttpStatus.OK)
                .body(enriquecerDto(oferta, disciplinasPorId));
    }

    /**
     * Cadastra uma nova oferta de disciplina com diário SUAP e turma base opcional.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da oferta de disciplina.
     * @return ResponseEntity contendo a oferta cadastrada (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<OfertaDisciplinaGetResponseDto> save(
            @RequestBody @Valid OfertaDisciplinaPostRequestDto dto) {
        OfertaDisciplina salva = ofertaDisciplinaService.save(
                objectMapperUtil.map(dto, OfertaDisciplina.class));
        Map<Long, Disciplina> disciplinasPorId = salva.getDisciplinaId() != null
                ? ofertaDisciplinaService.buscarDisciplinasPorIds(List.of(salva.getDisciplinaId()))
                : Map.of();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(enriquecerDto(salva, disciplinasPorId));
    }

    private OfertaDisciplinaGetResponseDto enriquecerDto(
            OfertaDisciplina oferta, Map<Long, Disciplina> disciplinasPorId) {
        OfertaDisciplinaGetResponseDto dto = objectMapperUtil.map(oferta, OfertaDisciplinaGetResponseDto.class);
        Disciplina disciplina = oferta.getDisciplinaId() != null
                ? disciplinasPorId.get(oferta.getDisciplinaId())
                : null;
        if (disciplina != null) {
            dto.setCodigoDisciplina(disciplina.getCodigo());
            dto.setSiglaDisciplina(disciplina.getSigla());
            dto.setNomeDisciplina(disciplina.getNome());
        }
        return dto;
    }

    /**
     * Atualiza uma oferta de disciplina existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da oferta de disciplina.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid OfertaDisciplinaPutRequestDto dto) {
        ofertaDisciplinaService.update(objectMapperUtil.map(dto, OfertaDisciplina.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma oferta de disciplina pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da oferta de disciplina.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        ofertaDisciplinaService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Gera automaticamente todas as sessões de aula (SessaoAula) da oferta ao longo do período letivo,
     * respeitando feriados/recessos de DiaCalendarioBase e substituições de SabadoReferencia.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (idempotente para sessões já geradas na mesma data e faixa horária)
     * @param ofertaId Identificador único da oferta de disciplina.
     * @return ResponseEntity contendo resumo e lista das sessões geradas (201 Created).
     */
    @PostMapping(path = "/gerar-sessoes/{ofertaId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GeracaoSessoesResponseDto> gerarSessoes(@PathVariable Long ofertaId) {
        GeracaoSessoesResultado resultado = ofertaDisciplinaService.gerarSessoes(ofertaId);
        List<SessaoAulaGetResponseDto> sessoesDto = objectMapperUtil.mapAll(
                resultado.sessoesGeradas(), SessaoAulaGetResponseDto.class);

        GeracaoSessoesResponseDto response = new GeracaoSessoesResponseDto(
                resultado.ofertaId(),
                resultado.periodoLetivoId(),
                sessoesDto.size(),
                resultado.totalSessoesIgnoradasExistentes(),
                sessoesDto
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
