package br.com.ifba.material.service;

import br.com.ifba.client.GeminiWebClient;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.dto.MaterialBuscaSemanticaResponseDto;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.material.repository.MaterialSimilaridadeProjection;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de regras de negócio para {@link MaterialClassroom},
 * garantindo unicidade por {@code (oferta_disciplina_id, external_activity_id)},
 * indexação vetorial única (768d) por oferta de disciplina e busca semântica nativa
 * pgvector via operador {@code <->} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class MaterialClassroomService implements MaterialClassroomIService {

    private static final int LIMITE_BUSCA_PADRAO = 10;
    private static final int LIMITE_BUSCA_MAXIMO = 50;
    private static final int MAX_TAMANHO_CONSULTA = 1000;
    private static final int MAX_TEXTO_EMBEDDING = 8000;
    private static final Set<PapelUsuarioEnum> PAPEIS_ESCRITA_MATERIAL = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO,
            PapelUsuarioEnum.DOCENTE
    );
    private static final Pattern STORAGE_BUCKET_PATH_PATTERN =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._/-]{0,254}$");

    private final MaterialClassroomRepository materialClassroomRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MatriculaRepository matriculaRepository;
    private final UsuarioRepository usuarioRepository;
    private final GeminiWebClient geminiWebClient;
    private final ScopedRbacService scopedRbacService;

    @Override
    @Transactional(readOnly = true)
    public Page<MaterialClassroom> findAll(Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        log.info("Listando materiais do Classroom paginados: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            Page<MaterialClassroom> page = materialClassroomRepository.findAll(pageable);
            enriquecerStatusEmbedding(page.getContent());
            return page;
        }

        if (ehSomenteEstudante(usuario)) {
            final Set<Long> ofertasCursando = obterOfertasCursandoDoEstudante(usuarioAutenticadoId);
            if (ofertasCursando.isEmpty()) {
                return Page.empty(pageable);
            }
            List<MaterialClassroom> todos = materialClassroomRepository.findAll(pageable.getSort());
            Page<MaterialClassroom> page = filtrarEPaginarPorOfertas(todos, ofertasCursando, pageable);
            enriquecerStatusEmbedding(page.getContent());
            return page;
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<MaterialClassroom> todos = materialClassroomRepository.findAll(pageable.getSort());
        Page<MaterialClassroom> page = filtrarEPaginarPorCursos(todos, cursosPermitidos, pageable);
        enriquecerStatusEmbedding(page.getContent());
        return page;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MaterialClassroom> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        OfertaDisciplina oferta = obterOfertaExistente(ofertaDisciplinaId);
        validarPermissaoLeituraOferta(usuario, oferta);

        log.info("Listando materiais do Classroom por ofertaDisciplinaId={}", ofertaDisciplinaId);
        Page<MaterialClassroom> page = materialClassroomRepository.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
        enriquecerStatusEmbedding(page.getContent());
        return page;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MaterialClassroom> findByTipoMaterial(TipoMaterialClassroomEnum tipoMaterial, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        log.info("Listando materiais do Classroom por tipoMaterial={}", tipoMaterial);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            Page<MaterialClassroom> page = materialClassroomRepository.findByTipoMaterial(tipoMaterial, pageable);
            enriquecerStatusEmbedding(page.getContent());
            return page;
        }

        if (ehSomenteEstudante(usuario)) {
            final Set<Long> ofertasCursando = obterOfertasCursandoDoEstudante(usuarioAutenticadoId);
            if (ofertasCursando.isEmpty()) {
                return Page.empty(pageable);
            }
            List<MaterialClassroom> todos = materialClassroomRepository
                    .findByTipoMaterial(tipoMaterial, Pageable.unpaged())
                    .getContent();
            Page<MaterialClassroom> page = filtrarEPaginarPorOfertas(todos, ofertasCursando, pageable);
            enriquecerStatusEmbedding(page.getContent());
            return page;
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<MaterialClassroom> todos = materialClassroomRepository
                .findByTipoMaterial(tipoMaterial, Pageable.unpaged())
                .getContent();
        Page<MaterialClassroom> page = filtrarEPaginarPorCursos(todos, cursosPermitidos, pageable);
        enriquecerStatusEmbedding(page.getContent());
        return page;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MaterialClassroom> findByOfertaDisciplinaIdAndTipoMaterial(
            Long ofertaDisciplinaId, TipoMaterialClassroomEnum tipoMaterial, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        OfertaDisciplina oferta = obterOfertaExistente(ofertaDisciplinaId);
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, oferta.getCursoId());

        log.info("Listando materiais do Classroom por ofertaDisciplinaId={} e tipoMaterial={}",
                ofertaDisciplinaId, tipoMaterial);
        Page<MaterialClassroom> page = materialClassroomRepository
                .findByOfertaDisciplinaIdAndTipoMaterial(ofertaDisciplinaId, tipoMaterial, pageable);
        enriquecerStatusEmbedding(page.getContent());
        return page;
    }

    @Override
    @Transactional(readOnly = true)
    public MaterialClassroom findById(Long id) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        log.info("Buscando material do Classroom por id={}", id);
        MaterialClassroom material = materialClassroomRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Material do Classroom não encontrado para o id: " + id));

        OfertaDisciplina oferta = obterOfertaExistente(material.getOfertaDisciplinaId());
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, oferta.getCursoId());

        material.setEmbeddingIndexado(Boolean.TRUE.equals(
                materialClassroomRepository.possuiEmbeddingIndexado(material.getId())));
        return material;
    }

    @Override
    @Transactional
    public MaterialClassroom save(MaterialClassroom material, Long usuarioAutenticadoId) {
        OfertaDisciplina oferta = obterOfertaExistente(material.getOfertaDisciplinaId());
        scopedRbacService.validarPapelEEscopoCurso(
                usuarioAutenticadoId, PAPEIS_ESCRITA_MATERIAL, oferta.getCursoId());

        normalizarEValidar(material, false);
        log.info("Salvando material do Classroom ofertaId={} externalActivityId={}",
                material.getOfertaDisciplinaId(), material.getExternalActivityId());
        MaterialClassroom salvo = materialClassroomRepository.save(material);
        salvo.setEmbeddingIndexado(Boolean.FALSE);
        return salvo;
    }

    @Override
    @Transactional
    public void update(MaterialClassroom material, Long usuarioAutenticadoId) {
        if (material.getId() == null) {
            throw new BusinessException("O identificador do material é obrigatório para atualização.");
        }
        MaterialClassroom existente = materialClassroomRepository.findById(material.getId())
                .orElseThrow(() -> new BusinessException(
                        "Material do Classroom não encontrado para o id: " + material.getId()));

        OfertaDisciplina ofertaExistente = obterOfertaExistente(existente.getOfertaDisciplinaId());
        scopedRbacService.validarPapelEEscopoCurso(
                usuarioAutenticadoId, PAPEIS_ESCRITA_MATERIAL, ofertaExistente.getCursoId());

        OfertaDisciplina novaOferta = obterOfertaExistente(material.getOfertaDisciplinaId());
        if (!novaOferta.getId().equals(ofertaExistente.getId())) {
            scopedRbacService.validarPapelEEscopoCurso(
                    usuarioAutenticadoId, PAPEIS_ESCRITA_MATERIAL, novaOferta.getCursoId());
        }

        normalizarEValidar(material, true);
        material.setSincronizadoEm(existente.getSincronizadoEm());
        log.info("Atualizando material do Classroom id={}", material.getId());
        materialClassroomRepository.save(material);
    }

    @Override
    @Transactional
    public void delete(Long id, Long usuarioAutenticadoId) {
        MaterialClassroom existente = materialClassroomRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Material do Classroom não encontrado para o id: " + id));

        OfertaDisciplina oferta = obterOfertaExistente(existente.getOfertaDisciplinaId());
        scopedRbacService.validarPapelEEscopoCurso(
                usuarioAutenticadoId, PAPEIS_ESCRITA_MATERIAL, oferta.getCursoId());

        log.info("Removendo material do Classroom id={}", existente.getId());
        materialClassroomRepository.delete(existente);
    }

    @Override
    @Transactional
    public MaterialClassroom indexarEmbeddingSeAusente(Long materialId, Long usuarioAutenticadoId) {
        MaterialClassroom material = materialClassroomRepository.findById(materialId)
                .orElseThrow(() -> new BusinessException(
                        "Material do Classroom não encontrado para o id: " + materialId));

        OfertaDisciplina oferta = obterOfertaExistente(material.getOfertaDisciplinaId());
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, oferta.getCursoId());

        if (Boolean.TRUE.equals(materialClassroomRepository.possuiEmbeddingIndexado(material.getId()))) {
            log.info("Embedding já indexado para materialId={} ofertaId={}; ignorando re-indexação redundante.",
                    material.getId(), material.getOfertaDisciplinaId());
            material.setEmbeddingIndexado(Boolean.TRUE);
            return material;
        }

        String textoParaVetorizar = montarTextoParaEmbedding(material);
        List<Double> vetor = geminiWebClient.embedContent(textoParaVetorizar, "RETRIEVAL_DOCUMENT").block();
        String vetorPg = geminiWebClient.formatarPgVector(vetor);

        int atualizados = materialClassroomRepository.indexarEmbeddingSeAusente(material.getId(), vetorPg);
        log.info("Indexação vetorial concluída para materialId={} ofertaId={} gravadoAgora={}",
                material.getId(), material.getOfertaDisciplinaId(), atualizados > 0);
        material.setEmbeddingIndexado(Boolean.TRUE);
        return material;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaterialBuscaSemanticaResponseDto> buscarSemantica(
            String consulta, Long ofertaDisciplinaId, Integer limite, Long usuarioAutenticadoId) {
        if (consulta == null || consulta.isBlank()) {
            throw new BusinessException("O texto da consulta semântica é obrigatório.");
        }
        String consultaLimpa = consulta.trim();
        if (consultaLimpa.length() > MAX_TAMANHO_CONSULTA) {
            throw new BusinessException(
                    "A consulta semântica excede o limite máximo de " + MAX_TAMANHO_CONSULTA + " caracteres.");
        }

        int limiteEfetivo = normalizarLimite(limite);
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        List<MaterialSimilaridadeProjection> resultados;

        if (ofertaDisciplinaId != null) {
            OfertaDisciplina oferta = obterOfertaExistente(ofertaDisciplinaId);
            validarPermissaoLeituraOferta(usuario, oferta);

            List<Double> vetorConsulta = geminiWebClient.embedContent(consultaLimpa, "RETRIEVAL_QUERY").block();
            String vetorPg = geminiWebClient.formatarPgVector(vetorConsulta);
            resultados = materialClassroomRepository.buscarSemanticaPorOferta(
                    ofertaDisciplinaId, vetorPg, limiteEfetivo);
        } else {
            if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
                List<Double> vetorConsulta = geminiWebClient.embedContent(consultaLimpa, "RETRIEVAL_QUERY").block();
                String vetorPg = geminiWebClient.formatarPgVector(vetorConsulta);
                resultados = materialClassroomRepository.buscarSemanticaGlobal(vetorPg, limiteEfetivo);
            } else if (ehSomenteEstudante(usuario)) {
                Set<Long> ofertasCursando = obterOfertasCursandoDoEstudante(usuarioAutenticadoId);
                if (ofertasCursando.isEmpty()) {
                    return List.of();
                }
                List<Double> vetorConsulta = geminiWebClient.embedContent(consultaLimpa, "RETRIEVAL_QUERY").block();
                String vetorPg = geminiWebClient.formatarPgVector(vetorConsulta);
                resultados = materialClassroomRepository.buscarSemanticaPorOfertas(
                        ofertasCursando, vetorPg, limiteEfetivo);
            } else {
                Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
                if (cursosPermitidos.isEmpty()) {
                    return List.of();
                }
                List<Double> vetorConsulta = geminiWebClient.embedContent(consultaLimpa, "RETRIEVAL_QUERY").block();
                String vetorPg = geminiWebClient.formatarPgVector(vetorConsulta);
                resultados = materialClassroomRepository.buscarSemanticaPorCursos(
                        cursosPermitidos, vetorPg, limiteEfetivo);
            }
        }

        log.info("Busca semântica pgvector (<->) executada: ofertaId={} limite={} encontrados={}",
                ofertaDisciplinaId, limiteEfetivo, resultados.size());

        return resultados.stream()
                .map(this::toBuscaSemanticaDto)
                .toList();
    }

    /**
     * Monta o texto canônico utilizado na geração de embeddings (768d) para um material.
     *
     * @param material Material de origem.
     * @return Texto consolidado e limitado para vetorização.
     */
    public String montarTextoParaEmbedding(MaterialClassroom material) {
        StringBuilder sb = new StringBuilder();
        if (material.getTipoMaterial() != null) {
            sb.append('[').append(material.getTipoMaterial().name()).append("] ");
        }
        if (material.getTitulo() != null && !material.getTitulo().isBlank()) {
            sb.append(material.getTitulo().trim()).append('\n');
        }
        if (material.getConteudoExtraido() != null && !material.getConteudoExtraido().isBlank()) {
            sb.append(material.getConteudoExtraido().trim());
        }
        if (material.getResumoIa() != null && !material.getResumoIa().isBlank()) {
            sb.append("\nResumo: ").append(material.getResumoIa().trim());
        }
        String texto = sb.toString().trim();
        if (texto.isEmpty()) {
            throw new BusinessException("Conteúdo insuficiente para gerar embedding vetorial do material.");
        }
        return texto.length() > MAX_TEXTO_EMBEDDING ? texto.substring(0, MAX_TEXTO_EMBEDDING) : texto;
    }

    private void normalizarEValidar(MaterialClassroom material, boolean isUpdate) {
        obterOfertaExistente(material.getOfertaDisciplinaId());

        if (material.getExternalActivityId() == null || material.getExternalActivityId().isBlank()) {
            throw new BusinessException("O identificador externo (external_activity_id) é obrigatório.");
        }
        material.setExternalActivityId(material.getExternalActivityId().trim());

        if (material.getTitulo() == null || material.getTitulo().isBlank()) {
            throw new BusinessException("O título do material é obrigatório.");
        }
        material.setTitulo(material.getTitulo().trim());

        if (material.getConteudoExtraido() == null || material.getConteudoExtraido().isBlank()) {
            throw new BusinessException("O conteúdo extraído do material é obrigatório.");
        }
        material.setConteudoExtraido(material.getConteudoExtraido().trim());

        if (material.getTipoMaterial() == null) {
            material.setTipoMaterial(TipoMaterialClassroomEnum.MATERIAL_APOIO);
        }

        if (material.getUrlOriginal() != null && !material.getUrlOriginal().isBlank()) {
            material.setUrlOriginal(validarUrlHttpSegura(material.getUrlOriginal()));
        } else {
            material.setUrlOriginal(null);
        }

        if (material.getStorageBucketPath() != null && !material.getStorageBucketPath().isBlank()) {
            material.setStorageBucketPath(validarStorageBucketPath(material.getStorageBucketPath()));
        } else {
            material.setStorageBucketPath(null);
        }

        boolean duplicado = isUpdate
                ? materialClassroomRepository.existsByOfertaDisciplinaIdAndExternalActivityIdAndIdNot(
                        material.getOfertaDisciplinaId(),
                        material.getExternalActivityId(),
                        material.getId())
                : materialClassroomRepository.existsByOfertaDisciplinaIdAndExternalActivityId(
                        material.getOfertaDisciplinaId(),
                        material.getExternalActivityId());

        if (duplicado) {
            throw new BusinessException(
                    "Já existe material cadastrado para esta oferta com o external_activity_id informado.");
        }
    }

    private OfertaDisciplina obterOfertaExistente(Long ofertaDisciplinaId) {
        if (ofertaDisciplinaId == null) {
            throw new BusinessException("O identificador da oferta de disciplina é obrigatório.");
        }
        return ofertaDisciplinaRepository.findById(ofertaDisciplinaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId));
    }

    private Usuario obterUsuarioAtivo(Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado para o id: " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return usuario;
    }

    private String validarUrlHttpSegura(String url) {
        String limpa = url.trim();
        try {
            URI uri = URI.create(limpa);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if (!"https".equals(scheme) && !"http".equals(scheme)) {
                throw new BusinessException("A URL original do material deve utilizar protocolo HTTP ou HTTPS.");
            }
            return limpa;
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("A URL original informada para o material é inválida.");
        }
    }

    private String validarStorageBucketPath(String path) {
        String limpo = path.trim();
        if (limpo.contains("..") || limpo.contains("//")
                || !STORAGE_BUCKET_PATH_PATTERN.matcher(limpo).matches()) {
            throw new BusinessException(
                    "Caminho de storage inválido (storage_bucket_path): utilize apenas caracteres alfanuméricos, '.', '_', '-' e '/', sem '..' ou '//'.");
        }
        return limpo;
    }

    private void validarPermissaoLeituraOferta(Usuario usuario, OfertaDisciplina oferta) {
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        Long usuarioId = usuario.getId();
        if (scopedRbacService.possuiAcessoAoCurso(usuarioId, oferta.getCursoId())) {
            return;
        }
        Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> !Boolean.FALSE.equals(perfil.getAtivo()));
        if (perfilOpt.isPresent()) {
            PerfilEstudante perfil = perfilOpt.get();
            boolean mesmoCurso = oferta.getCursoId() != null && oferta.getCursoId().equals(perfil.getCursoId());
            boolean matriculado = perfil.getId() != null
                    && matriculaRepository.existsByOfertaDisciplinaIdAndPerfilEstudanteId(
                            oferta.getId(), perfil.getId());
            if (mesmoCurso || matriculado) {
                return;
            }
        }
        throw new BusinessException(
                "Acesso negado: usuário não possui matrícula na oferta nem vínculo ativo com o curso da disciplina informada.");
    }

    private boolean ehSomenteEstudante(Usuario usuario) {
        PapelUsuarioEnum papel = usuario.getPapelPrincipal();
        return papel == PapelUsuarioEnum.ESTUDANTE
                || papel == PapelUsuarioEnum.REPRESENTANTE_TURMA
                || papel == PapelUsuarioEnum.MEMBRO_DA;
    }

    private Set<Long> obterOfertasCursandoDoEstudante(Long usuarioId) {
        return perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()))
                .filter(perfil -> perfil.getId() != null)
                .map(perfil -> matriculaRepository
                        .findByPerfilEstudanteIdAndStatus(perfil.getId(), StatusMatriculaEnum.CURSANDO)
                        .stream()
                        .map(Matricula::getOfertaDisciplinaId)
                        .filter(id -> id != null)
                        .collect(Collectors.toSet()))
                .orElse(Set.of());
    }

    private void enriquecerStatusEmbedding(List<MaterialClassroom> materiais) {
        if (materiais == null || materiais.isEmpty()) {
            return;
        }
        List<Long> ids = materiais.stream()
                .map(MaterialClassroom::getId)
                .filter(id -> id != null)
                .toList();
        if (ids.isEmpty()) {
            return;
        }
        Set<Long> indexados = new HashSet<>(materialClassroomRepository.findIdsComEmbeddingIndexado(ids));
        for (MaterialClassroom material : materiais) {
            material.setEmbeddingIndexado(indexados.contains(material.getId()));
        }
    }

    private int normalizarLimite(Integer limite) {
        if (limite == null || limite <= 0) {
            return LIMITE_BUSCA_PADRAO;
        }
        return Math.min(limite, LIMITE_BUSCA_MAXIMO);
    }

    private MaterialBuscaSemanticaResponseDto toBuscaSemanticaDto(MaterialSimilaridadeProjection proj) {
        TipoMaterialClassroomEnum tipo = parseTipoMaterial(proj.getTipoMaterial());
        return new MaterialBuscaSemanticaResponseDto(
                proj.getId(),
                proj.getOfertaDisciplinaId(),
                proj.getExternalActivityId(),
                tipo,
                proj.getTitulo(),
                proj.getConteudoExtraido(),
                proj.getResumoIa(),
                proj.getUrlOriginal(),
                proj.getStorageBucketPath(),
                toOffsetDateTime(proj.getDataPublicacaoOrigem()),
                toOffsetDateTime(proj.getDataEntregaLimite()),
                toOffsetDateTime(proj.getSincronizadoEm()),
                toOffsetDateTime(proj.getAtualizadoEm()),
                proj.getDistancia()
        );
    }

    private TipoMaterialClassroomEnum parseTipoMaterial(String valor) {
        if (valor == null || valor.isBlank()) {
            return TipoMaterialClassroomEnum.MATERIAL_APOIO;
        }
        try {
            return TipoMaterialClassroomEnum.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return TipoMaterialClassroomEnum.MATERIAL_APOIO;
        }
    }

    private Page<MaterialClassroom> filtrarEPaginarPorCursos(
            List<MaterialClassroom> materiais, Set<Long> cursosPermitidos, Pageable pageable) {
        if (materiais == null || materiais.isEmpty() || cursosPermitidos == null || cursosPermitidos.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        final Set<Long> cursosAutorizados = Set.copyOf(cursosPermitidos);
        final Set<Long> ofertasIds = materiais.stream()
                .map(MaterialClassroom::getOfertaDisciplinaId)
                .filter(ofertaId -> ofertaId != null)
                .collect(Collectors.toSet());

        final Map<Long, Long> cursoPorOfertaId = ofertaDisciplinaRepository.findAllById(ofertasIds).stream()
                .filter(oferta -> oferta.getId() != null && oferta.getCursoId() != null)
                .collect(Collectors.toMap(OfertaDisciplina::getId, OfertaDisciplina::getCursoId));

        List<MaterialClassroom> filtrados = materiais.stream()
                .filter(m -> {
                    final Long cursoId = cursoPorOfertaId.get(m.getOfertaDisciplinaId());
                    return cursoId != null && cursosAutorizados.contains(cursoId);
                })
                .toList();

        if (pageable.isUnpaged()) {
            return new PageImpl<>(filtrados, pageable, filtrados.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), filtrados.size());
        int fim = Math.min(inicio + pageable.getPageSize(), filtrados.size());
        return new PageImpl<>(filtrados.subList(inicio, fim), pageable, filtrados.size());
    }

    private Page<MaterialClassroom> filtrarEPaginarPorOfertas(
            List<MaterialClassroom> materiais, Set<Long> ofertasPermitidas, Pageable pageable) {
        if (materiais == null || materiais.isEmpty() || ofertasPermitidas == null || ofertasPermitidas.isEmpty()) {
            return Page.empty(pageable);
        }
        final Set<Long> ofertasAutorizadas = Set.copyOf(ofertasPermitidas);
        List<MaterialClassroom> filtrados = materiais.stream()
                .filter(m -> m.getOfertaDisciplinaId() != null
                        && ofertasAutorizadas.contains(m.getOfertaDisciplinaId()))
                .toList();
        if (filtrados.isEmpty()) {
            return Page.empty(pageable);
        }
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(filtrados, Pageable.unpaged(), filtrados.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), filtrados.size());
        int fim = Math.min(inicio + pageable.getPageSize(), filtrados.size());
        return new PageImpl<>(filtrados.subList(inicio, fim), pageable, filtrados.size());
    }

    private OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant != null ? OffsetDateTime.ofInstant(instant, ZoneOffset.UTC) : null;
    }
}
