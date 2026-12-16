package br.com.ifba.ia.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.ia.entity.EstudoIASalvo;
import br.com.ifba.ia.repository.EstudoIASalvoRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Implementação do serviço de persistência de resumos ancorados e simulados interativos
 * salvos pela IA ({@code estudos_ia_salvos}), com validação de papel, validação de JSON
 * e isolamento estrito de propriedade por {@code usuarioId} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class EstudoIASalvoService implements EstudoIASalvoIService {

    private static final int MAX_CONTEUDO_JSON_CHARS = 500_000;

    private static final Set<String> TIPOS_VALIDOS = Set.of("RESUMO", "SIMULADO");

    private static final Set<PapelUsuarioEnum> PAPEIS_PERMITIDOS = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO,
            PapelUsuarioEnum.DOCENTE,
            PapelUsuarioEnum.REPRESENTANTE_TURMA,
            PapelUsuarioEnum.MEMBRO_DA,
            PapelUsuarioEnum.ESTUDANTE
    );

    private final EstudoIASalvoRepository estudoIASalvoRepository;
    private final UsuarioRepository usuarioRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final AuditoriaLogIService auditoriaLogService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EstudoIASalvo salvar(EstudoIASalvo estudo, Long usuarioAutenticadoId) {
        Usuario usuario = validarUsuarioAutorizado(usuarioAutenticadoId);
        if (estudo == null) {
            throw new BusinessException("Os dados do estudo salvo são obrigatórios.");
        }

        String tipoNormalizado = validarENormalizarTipo(estudo.getTipo());
        String tituloLimpo = normalizarTextoObrigatorio(estudo.getTitulo(), 255,
                "O título do estudo salvo é obrigatório.");
        String conteudoJsonLimpo = validarConteudoJson(estudo.getConteudoJson());
        String topicoFocoLimpo = normalizarTextoOpcional(estudo.getTopicoFoco(), 300);
        String disciplinaNomeLimpo = normalizarTextoOpcional(estudo.getDisciplinaNome(), 180);

        if (disciplinaNomeLimpo == null && estudo.getOfertaDisciplinaId() != null) {
            disciplinaNomeLimpo = resolverNomeDisciplinaDaOferta(estudo.getOfertaDisciplinaId());
        }

        estudo.setId(null);
        estudo.setUsuarioId(usuario.getId());
        estudo.setTipo(tipoNormalizado);
        estudo.setTitulo(tituloLimpo);
        estudo.setTopicoFoco(topicoFocoLimpo);
        estudo.setDisciplinaNome(disciplinaNomeLimpo);
        estudo.setConteudoJson(conteudoJsonLimpo);

        EstudoIASalvo salvo = estudoIASalvoRepository.save(estudo);

        auditoriaLogService.registrar(
                usuario.getId(),
                null,
                null,
                AcaoAuditoriaEnum.CREATE,
                "ESTUDO_IA_SALVO",
                salvo.getId(),
                null
        );

        log.info("Estudo IA salvo com sucesso - id={} usuarioId={} tipo={} ofertaDisciplinaId={}",
                salvo.getId(), usuario.getId(), salvo.getTipo(), salvo.getOfertaDisciplinaId());

        return salvo;
    }

    @Override
    public List<EstudoIASalvo> listarPorUsuario(Long usuarioAutenticadoId, String tipo) {
        Usuario usuario = validarUsuarioAutorizado(usuarioAutenticadoId);

        if (tipo != null && !tipo.isBlank()) {
            String tipoNormalizado = validarENormalizarTipo(tipo);
            return estudoIASalvoRepository.findByUsuarioIdAndTipoOrderByCriadoEmDesc(
                    usuario.getId(), tipoNormalizado);
        }

        return estudoIASalvoRepository.findByUsuarioIdOrderByCriadoEmDesc(usuario.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void excluir(Long id, Long usuarioAutenticadoId) {
        Usuario usuario = validarUsuarioAutorizado(usuarioAutenticadoId);
        if (id == null) {
            throw new BusinessException("O identificador do estudo salvo é obrigatório para exclusão.");
        }

        EstudoIASalvo existente = estudoIASalvoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Estudo salvo não encontrado para o id: " + id));

        if (!usuario.getId().equals(existente.getUsuarioId())) {
            log.warn("Tentativa de exclusão não autorizada de estudo IA salvo - estudoId={} solicitanteId={}",
                    id, usuario.getId());
            throw new BusinessException(
                    "Acesso negado: você só pode excluir estudos salvos vinculados à sua conta.");
        }

        estudoIASalvoRepository.delete(existente);

        auditoriaLogService.registrar(
                usuario.getId(),
                null,
                null,
                AcaoAuditoriaEnum.SOFT_DELETE,
                "ESTUDO_IA_SALVO",
                id,
                null
        );

        log.info("Estudo IA salvo excluído com sucesso - id={} usuarioId={}", id, usuario.getId());
    }

    private Usuario validarUsuarioAutorizado(Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado para o id: " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        PapelUsuarioEnum papel = usuario.getPapelPrincipal();
        if (papel == null || !PAPEIS_PERMITIDOS.contains(papel)) {
            throw new BusinessException("Acesso negado: perfil sem permissão para gerenciar estudos salvos.");
        }
        return usuario;
    }

    private String validarENormalizarTipo(String tipo) {
        if (tipo == null || tipo.isBlank()) {
            throw new BusinessException("O tipo do estudo salvo é obrigatório (RESUMO ou SIMULADO).");
        }
        String normalizado = tipo.trim().toUpperCase(Locale.ROOT);
        if (!TIPOS_VALIDOS.contains(normalizado)) {
            throw new BusinessException("Tipo de estudo salvo inválido. Utilize RESUMO ou SIMULADO.");
        }
        return normalizado;
    }

    private String validarConteudoJson(String conteudoJson) {
        if (conteudoJson == null || conteudoJson.isBlank()) {
            throw new BusinessException("O conteúdo JSON do estudo salvo é obrigatório.");
        }
        String limpo = conteudoJson.trim();
        if (limpo.length() > MAX_CONTEUDO_JSON_CHARS) {
            throw new BusinessException("O conteúdo JSON do estudo salvo excede o limite máximo permitido.");
        }
        try {
            objectMapper.readTree(limpo);
        } catch (Exception ex) {
            throw new BusinessException("O campo conteudo_json deve conter um JSON válido.");
        }
        return limpo;
    }

    private String resolverNomeDisciplinaDaOferta(Long ofertaDisciplinaId) {
        return ofertaDisciplinaRepository.findById(ofertaDisciplinaId)
                .map(OfertaDisciplina::getDisciplinaId)
                .flatMap(disciplinaRepository::findById)
                .map(this::formatarNomeDisciplina)
                .orElse(null);
    }

    private String formatarNomeDisciplina(Disciplina disc) {
        if (disc == null) {
            return null;
        }
        String prefixo = (disc.getSigla() != null && !disc.getSigla().isBlank())
                ? disc.getSigla().trim()
                : (disc.getCodigo() != null && !disc.getCodigo().isBlank() ? disc.getCodigo().trim() : null);
        String nome = (disc.getNome() != null && !disc.getNome().isBlank()) ? disc.getNome().trim() : null;
        if (prefixo != null && nome != null) {
            if (nome.toUpperCase(Locale.ROOT).startsWith(prefixo.toUpperCase(Locale.ROOT))) {
                return truncar(nome, 180);
            }
            return truncar(prefixo + " · " + nome, 180);
        }
        return nome != null ? truncar(nome, 180) : (prefixo != null ? truncar(prefixo, 180) : null);
    }

    private String normalizarTextoObrigatorio(String valor, int maxLen, String mensagemErro) {
        String limpo = normalizarTextoOpcional(valor, maxLen);
        if (limpo == null) {
            throw new BusinessException(mensagemErro);
        }
        return limpo;
    }

    private String normalizarTextoOpcional(String valor, int maxLen) {
        if (valor == null) {
            return null;
        }
        String limpo = valor.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        if (limpo.isEmpty()) {
            return null;
        }
        return truncar(limpo, maxLen);
    }

    private String truncar(String valor, int maxLen) {
        return valor.length() > maxLen ? valor.substring(0, maxLen) : valor;
    }
}
