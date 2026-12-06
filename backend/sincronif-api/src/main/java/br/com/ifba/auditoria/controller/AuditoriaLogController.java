package br.com.ifba.auditoria.controller;

import br.com.ifba.auditoria.dto.AuditoriaLogGetResponseDto;
import br.com.ifba.auditoria.entity.AuditoriaLog;
import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST estritamente somente leitura para consulta paginada dos logs de auditoria (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/auditoria")
@RequiredArgsConstructor
public class AuditoriaLogController {

    private final AuditoriaLogIService auditoriaLogService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista logs de auditoria de forma paginada (somente leitura), com filtros opcionais.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (somente leitura, sem operações de escrita/exclusão via HTTP)
     * @param usuarioId Identificador opcional do usuário autor da ação.
     * @param cursoId Identificador opcional do curso afetado.
     * @param acao Tipo opcional de ação auditada.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de AuditoriaLogGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<AuditoriaLogGetResponseDto>> findAll(
            @RequestParam(name = "usuarioId", required = false) Long usuarioId,
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "acao", required = false) AcaoAuditoriaEnum acao,
            Pageable pageable) {
        Page<AuditoriaLog> logsPage;
        if (usuarioId != null) {
            logsPage = auditoriaLogService.findByUsuarioId(usuarioId, pageable);
        } else if (cursoId != null) {
            logsPage = auditoriaLogService.findByCursoId(cursoId, pageable);
        } else if (acao != null) {
            logsPage = auditoriaLogService.findByAcao(acao, pageable);
        } else {
            logsPage = auditoriaLogService.findAll(pageable);
        }

        Page<AuditoriaLogGetResponseDto> page = logsPage
                .map(registro -> objectMapperUtil.map(registro, AuditoriaLogGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Consulta um registro específico da trilha de auditoria pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (somente leitura)
     * @param id Identificador único do log de auditoria.
     * @return ResponseEntity contendo AuditoriaLogGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuditoriaLogGetResponseDto> findById(@PathVariable Long id) {
        AuditoriaLog registro = auditoriaLogService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(registro, AuditoriaLogGetResponseDto.class));
    }
}
