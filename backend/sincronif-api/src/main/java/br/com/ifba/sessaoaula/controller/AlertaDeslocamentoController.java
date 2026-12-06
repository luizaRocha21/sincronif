package br.com.ifba.sessaoaula.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.sessaoaula.dto.AlertaDeslocamentoGetResponseDto;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.service.AlertaDeslocamentoIService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Controlador REST somente leitura para consulta dos alertas agregados de deslocamento (1:1 com SessaoAula),
 * expondo exclusivamente contagens agregadas e menor horário de saída conforme a LGPD (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/alertas-deslocamento")
@RequiredArgsConstructor
public class AlertaDeslocamentoController {

    private final AlertaDeslocamentoIService alertaDeslocamentoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista alertas agregados de deslocamento de forma paginada, com filtros opcionais por cursoId e dataReferencia.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (LGPD: retorna somente contagens agregadas e menor horário de saída)
     * @param cursoId Identificador opcional do curso.
     * @param dataReferencia Data opcional de referência (ISO yyyy-MM-dd).
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de AlertaDeslocamentoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<AlertaDeslocamentoGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "dataReferencia", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataReferencia,
            Pageable pageable) {
        Page<AlertaDeslocamento> alertasPage;
        if (cursoId != null && dataReferencia != null) {
            alertasPage = alertaDeslocamentoService.findByCursoIdAndDataReferencia(
                    cursoId, dataReferencia, pageable);
        } else if (cursoId != null) {
            alertasPage = alertaDeslocamentoService.findByCursoId(cursoId, pageable);
        } else if (dataReferencia != null) {
            alertasPage = alertaDeslocamentoService.findByDataReferencia(dataReferencia, pageable);
        } else {
            alertasPage = alertaDeslocamentoService.findAll(pageable);
        }

        Page<AlertaDeslocamentoGetResponseDto> page = alertasPage
                .map(alerta -> objectMapperUtil.map(alerta, AlertaDeslocamentoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um alerta agregado de deslocamento pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do alerta de deslocamento.
     * @return ResponseEntity contendo AlertaDeslocamentoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AlertaDeslocamentoGetResponseDto> findById(@PathVariable Long id) {
        AlertaDeslocamento alerta = alertaDeslocamentoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(alerta, AlertaDeslocamentoGetResponseDto.class));
    }

    /**
     * Busca o alerta agregado de deslocamento vinculado (1:1) a uma sessão de aula específica.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param sessaoAulaId Identificador único da sessão de aula.
     * @return ResponseEntity contendo AlertaDeslocamentoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbysessao/{sessaoAulaId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AlertaDeslocamentoGetResponseDto> findBySessaoAulaId(
            @PathVariable Long sessaoAulaId) {
        AlertaDeslocamento alerta = alertaDeslocamentoService.findBySessaoAulaId(sessaoAulaId);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(alerta, AlertaDeslocamentoGetResponseDto.class));
    }
}
