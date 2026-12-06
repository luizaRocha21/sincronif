package br.com.ifba.material.controller;

import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.material.dto.MaterialBuscaSemanticaResponseDto;
import br.com.ifba.material.dto.MaterialClassroomGetResponseDto;
import br.com.ifba.material.dto.MaterialClassroomPostRequestDto;
import br.com.ifba.material.dto.MaterialClassroomPutRequestDto;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.service.MaterialClassroomIService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST para gerenciamento de materiais sincronizados do Google Classroom
 * ({@code /materiais-classroom}) e busca semântica nativa pgvector com operador {@code <->}
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/materiais-classroom")
@RequiredArgsConstructor
public class MaterialClassroomController {

    private final MaterialClassroomIService materialClassroomService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista materiais do Classroom de forma paginada, com filtros opcionais por oferta de disciplina
     * e tipo de material.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param ofertaDisciplinaId Identificador opcional da oferta de disciplina.
     * @param tipoMaterial Tipo opcional do material (AVISO, ATIVIDADE, MATERIAL_APOIO etc.).
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de MaterialClassroomGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<MaterialClassroomGetResponseDto>> findAll(
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId,
            @RequestParam(name = "tipoMaterial", required = false) TipoMaterialClassroomEnum tipoMaterial,
            Pageable pageable) {
        Page<MaterialClassroom> materiaisPage;
        if (ofertaDisciplinaId != null && tipoMaterial != null) {
            materiaisPage = materialClassroomService
                    .findByOfertaDisciplinaIdAndTipoMaterial(ofertaDisciplinaId, tipoMaterial, pageable);
        } else if (ofertaDisciplinaId != null) {
            materiaisPage = materialClassroomService.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
        } else if (tipoMaterial != null) {
            materiaisPage = materialClassroomService.findByTipoMaterial(tipoMaterial, pageable);
        } else {
            materiaisPage = materialClassroomService.findAll(pageable);
        }

        Page<MaterialClassroomGetResponseDto> page = materiaisPage
                .map(material -> objectMapperUtil.map(material, MaterialClassroomGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um material do Classroom pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do material.
     * @return ResponseEntity contendo MaterialClassroomGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MaterialClassroomGetResponseDto> findById(@PathVariable Long id) {
        MaterialClassroom material = materialClassroomService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(material, MaterialClassroomGetResponseDto.class));
    }

    /**
     * Cadastra um novo material vinculado a uma oferta de disciplina, validando deduplicação
     * por {@code (oferta_disciplina_id, external_activity_id)} e permissão via JWT.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (requer JWT de SUPER_ADMIN, ADMIN_CURSO ou DOCENTE no curso)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados de entrada do material.
     * @return ResponseEntity contendo o material cadastrado (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MaterialClassroomGetResponseDto> save(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid MaterialClassroomPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        MaterialClassroom salvo = materialClassroomService.save(
                objectMapperUtil.map(dto, MaterialClassroom.class), usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, MaterialClassroomGetResponseDto.class));
    }

    /**
     * Atualiza os metadados e o conteúdo extraído de um material existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (requer JWT de SUPER_ADMIN, ADMIN_CURSO ou DOCENTE no curso)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados atualizados do material.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid MaterialClassroomPutRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        materialClassroomService.update(
                objectMapperUtil.map(dto, MaterialClassroom.class), usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um material do Classroom pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (requer JWT de SUPER_ADMIN, ADMIN_CURSO ou DOCENTE no curso)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único do material.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        materialClassroomService.delete(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Executa busca semântica nativa pgvector utilizando o operador {@code <->} (distância L2)
     * sobre embeddings de 768 dimensões, opcionalmente filtrada por oferta de disciplina.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (busca RAG vetorial parametrizada via Gemini embedContent 768d + pgvector)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param consulta Texto natural para busca semântica.
     * @param ofertaDisciplinaId Identificador opcional da oferta de disciplina.
     * @param limite Quantidade máxima de itens retornados (1 a 50; padrão 10).
     * @return ResponseEntity contendo lista ordenada por menor distância L2 (200 OK).
     */
    @GetMapping(path = "/busca-semantica", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<MaterialBuscaSemanticaResponseDto>> buscarSemantica(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "consulta") String consulta,
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId,
            @RequestParam(name = "limite", required = false) Integer limite) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        List<MaterialBuscaSemanticaResponseDto> resultados = materialClassroomService
                .buscarSemantica(consulta, ofertaDisciplinaId, limite, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(resultados);
    }

    /**
     * Indexa o embedding vetorial de 768 dimensões do material caso ainda não tenha sido indexado
     * para sua oferta de disciplina ({@code embedding_vetorial IS NULL}).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (operação idempotente: nunca re-indexa material já vetorizado)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único do material.
     * @return ResponseEntity contendo MaterialClassroomGetResponseDto (200 OK).
     */
    @PostMapping(path = "/{id}/indexar-embedding", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MaterialClassroomGetResponseDto> indexarEmbedding(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        MaterialClassroom material = materialClassroomService.indexarEmbeddingSeAusente(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(material, MaterialClassroomGetResponseDto.class));
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}
