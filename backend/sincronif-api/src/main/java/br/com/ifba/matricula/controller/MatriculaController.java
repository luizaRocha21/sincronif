package br.com.ifba.matricula.controller;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.matricula.dto.ImportacaoLoteMatriculaRequestDto;
import br.com.ifba.matricula.dto.ImportacaoLoteMatriculaResponseDto;
import br.com.ifba.matricula.dto.MatriculaGetResponseDto;
import br.com.ifba.matricula.dto.MatriculaPostRequestDto;
import br.com.ifba.matricula.dto.MatriculaPutRequestDto;
import br.com.ifba.matricula.dto.MinhaMatriculaResponseDto;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.service.ImportacaoLoteMatriculaResultado;
import br.com.ifba.matricula.service.MatriculaIService;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Controlador REST para gerenciamento de matrículas N:N e importação transacional em lote
 * via CSV SUAP (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/matriculas")
@RequiredArgsConstructor
public class MatriculaController {

    private static final long MAX_ARQUIVO_CSV_BYTES = 2L * 1024L * 1024L;

    private final MatriculaIService matriculaService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista matrículas paginadas, permitindo filtragem opcional por ofertaDisciplinaId ou perfilEstudanteId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param ofertaDisciplinaId Identificador opcional da oferta de disciplina.
     * @param perfilEstudanteId Identificador opcional do perfil do estudante.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de MatriculaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<MatriculaGetResponseDto>> findAll(
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId,
            @RequestParam(name = "perfilEstudanteId", required = false) Long perfilEstudanteId,
            Pageable pageable) {
        Page<Matricula> matriculasPage;
        if (ofertaDisciplinaId != null) {
            matriculasPage = matriculaService.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
        } else if (perfilEstudanteId != null) {
            matriculasPage = matriculaService.findByPerfilEstudanteId(perfilEstudanteId, pageable);
        } else {
            matriculasPage = matriculaService.findAll(pageable);
        }

        Set<Long> ofertaIds = matriculasPage.getContent().stream()
                .map(Matricula::getOfertaDisciplinaId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, MatriculaIService.ResumoOfertaDisciplina> resumoPorOferta =
                matriculaService.buscarResumoDisciplinasPorOfertaIds(ofertaIds);

        Page<MatriculaGetResponseDto> page = matriculasPage
                .map(matricula -> mapearParaDtoEnriquecido(matricula, resumoPorOferta.get(matricula.getOfertaDisciplinaId())));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Lista as matrículas do estudante autenticado (derivado exclusivamente do JWT) enriquecidas
     * com {@code ofertaDisciplinaId}, {@code codigoDisciplina}, {@code nomeDisciplina} e {@code diarioSuap}.
     *
     * @author Equipe SincronIF
     * @apiNote Endpoint de autoatendimento para Materiais & IA e grade pessoal do estudante.
     * @return ResponseEntity contendo lista de MinhaMatriculaResponseDto (200 OK).
     */
    @GetMapping(path = "/minhas", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<MinhaMatriculaResponseDto>> listarMinhasMatriculas() {
        List<MinhaMatriculaResponseDto> minhas = matriculaService.listarMinhasMatriculas();
        return ResponseEntity.status(HttpStatus.OK).body(minhas);
    }

    /**
     * Busca uma matrícula pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da matrícula.
     * @return ResponseEntity contendo MatriculaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MatriculaGetResponseDto> findById(@PathVariable Long id) {
        Matricula matricula = matriculaService.findById(id);
        MatriculaIService.ResumoOfertaDisciplina resumo = matricula.getOfertaDisciplinaId() != null
                ? matriculaService.buscarResumoDisciplinasPorOfertaIds(List.of(matricula.getOfertaDisciplinaId()))
                        .get(matricula.getOfertaDisciplinaId())
                : null;
        return ResponseEntity.status(HttpStatus.OK).body(mapearParaDtoEnriquecido(matricula, resumo));
    }

    /**
     * Cadastra uma nova matrícula vinculando estudante e oferta de disciplina.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da matrícula.
     * @return ResponseEntity contendo a matrícula cadastrada (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MatriculaGetResponseDto> save(@RequestBody @Valid MatriculaPostRequestDto dto) {
        Matricula salva = matriculaService.save(objectMapperUtil.map(dto, Matricula.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, MatriculaGetResponseDto.class));
    }

    /**
     * Atualiza uma matrícula existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da matrícula.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid MatriculaPutRequestDto dto) {
        matriculaService.update(objectMapperUtil.map(dto, Matricula.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma matrícula pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da matrícula.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        matriculaService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Importa matrículas em lote de forma transacional a partir de arquivo CSV enviado via multipart/form-data
     * com colunas diario_suap,matricula_suap,nome,email.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (rollback atômico em caso de erro em qualquer linha)
     * @param arquivo Arquivo CSV UTF-8 enviado no campo 'arquivo'.
     * @return ResponseEntity contendo o resumo da importação (201 Created).
     */
    @PostMapping(
            path = "/importar-lote",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ImportacaoLoteMatriculaResponseDto> importarLoteArquivo(
            @RequestParam("arquivo") MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new BusinessException("O arquivo CSV é obrigatório para importação em lote.");
        }
        if (arquivo.getSize() > MAX_ARQUIVO_CSV_BYTES) {
            throw new BusinessException("O arquivo CSV excede o limite máximo permitido de 2 MB.");
        }
        try {
            String conteudo = new String(arquivo.getBytes(), StandardCharsets.UTF_8);
            return montarRespostaImportacao(matriculaService.importarLoteCsv(conteudo));
        } catch (IOException ex) {
            throw new BusinessException("Não foi possível ler o arquivo CSV enviado.");
        }
    }

    /**
     * Importa matrículas em lote de forma transacional a partir de payload JSON contendo o texto CSV
     * com colunas diario_suap,matricula_suap,nome,email.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (rollback atômico em caso de erro em qualquer linha)
     * @param dto Payload JSON contendo o campo csv_conteudo.
     * @return ResponseEntity contendo o resumo da importação (201 Created).
     */
    @PostMapping(
            path = "/importar-lote",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ImportacaoLoteMatriculaResponseDto> importarLoteJson(
            @RequestBody @Valid ImportacaoLoteMatriculaRequestDto dto) {
        return montarRespostaImportacao(matriculaService.importarLoteCsv(dto.getCsvConteudo()));
    }

    /**
     * Importa matrículas em lote de forma transacional a partir de corpo text/csv ou text/plain
     * com colunas diario_suap,matricula_suap,nome,email.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (rollback atômico em caso de erro em qualquer linha)
     * @param csvConteudo Conteúdo CSV bruto.
     * @return ResponseEntity contendo o resumo da importação (201 Created).
     */
    @PostMapping(
            path = "/importar-lote",
            consumes = {MediaType.TEXT_PLAIN_VALUE, "text/csv"},
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ImportacaoLoteMatriculaResponseDto> importarLoteTexto(
            @RequestBody String csvConteudo) {
        return montarRespostaImportacao(matriculaService.importarLoteCsv(csvConteudo));
    }

    private ResponseEntity<ImportacaoLoteMatriculaResponseDto> montarRespostaImportacao(
            ImportacaoLoteMatriculaResultado resultado) {
        ImportacaoLoteMatriculaResponseDto response = new ImportacaoLoteMatriculaResponseDto(
                resultado.totalLinhasProcessadas(),
                resultado.totalMatriculasCriadas(),
                resultado.totalMatriculasJaExistentes(),
                resultado.totalUsuariosProvisionados(),
                resultado.totalPerfisEstudanteProvisionados()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    private MatriculaGetResponseDto mapearParaDtoEnriquecido(
            Matricula matricula,
            MatriculaIService.ResumoOfertaDisciplina resumo) {
        MatriculaGetResponseDto dto = objectMapperUtil.map(matricula, MatriculaGetResponseDto.class);
        if (resumo != null) {
            dto.setCodigoDisciplina(resumo.codigoDisciplina());
            dto.setNomeDisciplina(resumo.nomeDisciplina());
            dto.setDiarioSuap(resumo.diarioSuap());
        } else {
            dto.setNomeDisciplina(matricula.getDisciplinaNomeLocal());
            dto.setDiarioSuap(matricula.getDiarioSuapLocal());
        }
        return dto;
    }
}
