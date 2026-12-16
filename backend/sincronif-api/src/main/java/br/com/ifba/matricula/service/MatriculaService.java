package br.com.ifba.matricula.service;

import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.PasswordHashService;
import br.com.ifba.matricula.dto.MinhaMatriculaResponseDto;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.security.SecureRandom;
import java.text.Collator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de regras de negócio da entidade Matricula e importação
 * transacional em lote via CSV SUAP (diario_suap,matricula_suap,nome,email - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class MatriculaService implements MatriculaIService {

    private static final int MAX_LINHAS_CSV = 2000;
    private static final int MAX_BYTES_CSV = 2 * 1024 * 1024;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final MatriculaRepository matriculaRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final UsuarioRepository usuarioRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final PasswordHashService passwordHashService;

    @Override
    @Transactional(readOnly = true)
    public Page<Matricula> findAll(Pageable pageable) {
        log.info("Listando matrículas paginadas: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        return matriculaRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Matricula> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable) {
        if (ofertaDisciplinaId == null || !ofertaDisciplinaRepository.existsById(ofertaDisciplinaId)) {
            throw new BusinessException(
                    "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId);
        }
        log.info("Listando matrículas da oferta de disciplina id={}", ofertaDisciplinaId);
        return matriculaRepository.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Matricula> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable) {
        if (perfilEstudanteId == null || !perfilEstudanteRepository.existsById(perfilEstudanteId)) {
            throw new BusinessException(
                    "Perfil de estudante não encontrado para o id: " + perfilEstudanteId);
        }
        log.info("Listando matrículas do estudante id={}", perfilEstudanteId);
        return matriculaRepository.findByPerfilEstudanteId(perfilEstudanteId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MinhaMatriculaResponseDto> listarMinhasMatriculas() {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuarioId);
        if (perfilOpt.isEmpty()) {
            return List.of();
        }

        List<Matricula> matriculas = matriculaRepository
                .findByPerfilEstudanteId(perfilOpt.get().getId(), Pageable.unpaged())
                .getContent();
        if (matriculas.isEmpty()) {
            return List.of();
        }

        Set<Long> ofertaIds = matriculas.stream()
                .map(Matricula::getOfertaDisciplinaId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        Map<Long, ResumoOfertaDisciplina> resumoPorOfertaId = buscarResumoDisciplinasPorOfertaIds(ofertaIds);

        List<MinhaMatriculaResponseDto> resposta = new ArrayList<>(matriculas.size());
        for (Matricula matricula : matriculas) {
            ResumoOfertaDisciplina resumo = matricula.getOfertaDisciplinaId() != null
                    ? resumoPorOfertaId.get(matricula.getOfertaDisciplinaId())
                    : null;

            String codigoDisciplina = resumo != null ? resumo.codigoDisciplina() : null;
            String siglaDisciplina = resumo != null ? resumo.siglaDisciplina() : null;
            String nomeDisciplina = (resumo != null && resumo.nomeDisciplina() != null && !resumo.nomeDisciplina().isBlank())
                    ? resumo.nomeDisciplina()
                    : matricula.getDisciplinaNomeLocal();
            String diarioSuap = (resumo != null && resumo.diarioSuap() != null && !resumo.diarioSuap().isBlank())
                    ? resumo.diarioSuap()
                    : matricula.getDiarioSuapLocal();

            resposta.add(new MinhaMatriculaResponseDto(
                    matricula.getId(),
                    matricula.getOfertaDisciplinaId(),
                    resumo != null ? resumo.disciplinaId() : null,
                    codigoDisciplina,
                    siglaDisciplina,
                    nomeDisciplina,
                    diarioSuap,
                    resumo != null ? resumo.codigoOferta() : null,
                    resumo != null ? resumo.cursoId() : perfilOpt.get().getCursoId(),
                    resumo != null ? resumo.periodoLetivoId() : null,
                    resumo != null ? resumo.salaPadrao() : null,
                    matricula.getStatus(),
                    matricula.getOrigemMatricula(),
                    matricula.getMediaParcial(),
                    matricula.getTotalFaltas(),
                    matricula.getPercentualFrequencia()
            ));
        }

        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        collator.setStrength(Collator.PRIMARY);
        resposta.sort((a, b) -> collator.compare(
                a.getNomeDisciplina() != null ? a.getNomeDisciplina() : "",
                b.getNomeDisciplina() != null ? b.getNomeDisciplina() : ""
        ));
        return resposta;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ResumoOfertaDisciplina> buscarResumoDisciplinasPorOfertaIds(Collection<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> idsLimpos = ofertaIds.stream()
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        if (idsLimpos.isEmpty()) {
            return Collections.emptyMap();
        }

        List<OfertaDisciplina> ofertas = ofertaDisciplinaRepository.findAllById(idsLimpos);
        if (ofertas.isEmpty()) {
            return Collections.emptyMap();
        }

        Set<Long> disciplinaIds = ofertas.stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());

        Map<Long, Disciplina> disciplinasPorId = new HashMap<>();
        if (!disciplinaIds.isEmpty()) {
            for (Disciplina disciplina : disciplinaRepository.findAllById(disciplinaIds)) {
                disciplinasPorId.put(disciplina.getId(), disciplina);
            }
        }

        Map<Long, ResumoOfertaDisciplina> resultado = new HashMap<>();
        for (OfertaDisciplina oferta : ofertas) {
            Disciplina disciplina = disciplinasPorId.get(oferta.getDisciplinaId());
            resultado.put(oferta.getId(), new ResumoOfertaDisciplina(
                    oferta.getId(),
                    oferta.getDisciplinaId(),
                    disciplina != null ? disciplina.getCodigo() : null,
                    disciplina != null ? disciplina.getSigla() : null,
                    disciplina != null ? disciplina.getNome() : null,
                    oferta.getDiarioSuap(),
                    oferta.getCodigoOferta(),
                    oferta.getCursoId(),
                    oferta.getPeriodoLetivoId(),
                    oferta.getSalaPadrao()
            ));
        }
        return resultado;
    }

    @Override
    @Transactional(readOnly = true)
    public Matricula findById(Long id) {
        log.info("Buscando matrícula por id={}", id);
        return matriculaRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Matrícula não encontrada para o id: " + id));
    }

    @Override
    @Transactional
    public Matricula save(Matricula matricula) {
        validarRegrasNegocio(matricula, false);
        if (matricula.getOrigemMatricula() == null) {
            matricula.setOrigemMatricula(OrigemMatriculaEnum.MANUAL);
        }
        if (matricula.getStatus() == null) {
            matricula.setStatus(StatusMatriculaEnum.CURSANDO);
        }
        log.info("Salvando nova matrícula ofertaId={} perfilEstudanteId={} origem={}",
                matricula.getOfertaDisciplinaId(),
                matricula.getPerfilEstudanteId(),
                matricula.getOrigemMatricula());
        return matriculaRepository.save(matricula);
    }

    @Override
    @Transactional
    public void update(Matricula matricula) {
        if (matricula.getId() == null) {
            throw new BusinessException("O identificador da matrícula é obrigatório para atualização.");
        }
        Matricula existente = matriculaRepository.findById(matricula.getId())
                .orElseThrow(() -> new BusinessException(
                        "Matrícula não encontrada para o id: " + matricula.getId()));

        validarRegrasNegocio(matricula, true);
        matricula.setDataMatricula(existente.getDataMatricula());
        log.info("Atualizando matrícula id={}", matricula.getId());
        matriculaRepository.save(matricula);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Matricula existente = matriculaRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Matrícula não encontrada para o id: " + id));
        log.info("Removendo matrícula id={}", existente.getId());
        matriculaRepository.delete(existente);
    }

    /**
     * Processa um arquivo/texto CSV no formato {@code diario_suap,matricula_suap,nome,email}
     * de forma estritamente transacional (tudo ou nada em caso de inconsistência).
     *
     * @param csvConteudo Conteúdo textual do CSV.
     * @return Resumo quantitativo da importação.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ImportacaoLoteMatriculaResultado importarLoteCsv(String csvConteudo) {
        if (csvConteudo == null || csvConteudo.isBlank()) {
            throw new BusinessException("O conteúdo CSV não pode estar vazio.");
        }
        if (csvConteudo.length() > MAX_BYTES_CSV) {
            throw new BusinessException("O conteúdo CSV excede o limite máximo permitido de 2 MB.");
        }

        String textoLimpo = removerBomUtf8(csvConteudo);
        List<LinhaCsv> linhas = lerEValidarLinhasCsv(textoLimpo);
        if (linhas.isEmpty()) {
            throw new BusinessException("Nenhuma linha de matrícula encontrada no CSV informado.");
        }

        Map<String, OfertaDisciplina> cacheOfertas = new HashMap<>();
        Map<Long, String> cacheCodigoPeriodo = new HashMap<>();

        int matriculasCriadas = 0;
        int matriculasJaExistentes = 0;
        int usuariosProvisionados = 0;
        int perfisProvisionados = 0;

        for (LinhaCsv linha : linhas) {
            OfertaDisciplina oferta = cacheOfertas.computeIfAbsent(
                    linha.diarioSuap().toUpperCase(Locale.ROOT),
                    codigoDiario -> ofertaDisciplinaRepository.findByDiarioSuapIgnoreCase(codigoDiario)
                            .orElseThrow(() -> new BusinessException(
                                    "Linha " + linha.numeroLinha()
                                            + ": oferta não encontrada para o diário SUAP '"
                                            + linha.diarioSuap() + "'."))
            );

            Optional<PerfilEstudante> perfilOpt =
                    perfilEstudanteRepository.findByMatriculaSuapIgnoreCase(linha.matriculaSuap());

            PerfilEstudante perfil;
            if (perfilOpt.isPresent()) {
                perfil = perfilOpt.get();
            } else {
                Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(linha.email());
                if (usuarioOpt.isEmpty()) {
                    usuarioOpt = usuarioRepository.findByLogin(linha.matriculaSuap());
                }

                Usuario usuario;
                if (usuarioOpt.isPresent()) {
                    usuario = usuarioOpt.get();
                } else {
                    usuario = provisionarUsuarioEstudante(linha);
                    usuariosProvisionados++;
                }

                Optional<PerfilEstudante> perfilPorUsuario = perfilEstudanteRepository.findByUsuarioId(usuario.getId());
                if (perfilPorUsuario.isPresent()) {
                    perfil = perfilPorUsuario.get();
                } else {
                    String semestreIngresso = resolverSemestreIngresso(oferta, cacheCodigoPeriodo);
                    perfil = provisionarPerfilEstudante(usuario, oferta, linha.matriculaSuap(), semestreIngresso);
                    perfisProvisionados++;
                }
            }

            boolean jaMatriculado = matriculaRepository.existsByOfertaDisciplinaIdAndPerfilEstudanteId(
                    oferta.getId(), perfil.getId());

            if (jaMatriculado) {
                matriculasJaExistentes++;
            } else {
                Optional<Matricula> localMesclavel = matriculaRepository
                        .findByPerfilEstudanteIdAndDiarioSuapLocalIgnoreCaseAndOrigemMatricula(
                                perfil.getId(), linha.diarioSuap(), OrigemMatriculaEnum.PRINT_SUAP_LOCAL);

                if (localMesclavel.isPresent()) {
                    Matricula mesclada = localMesclavel.get();
                    mesclada.setOfertaDisciplinaId(oferta.getId());
                    mesclada.setOrigemMatricula(OrigemMatriculaEnum.IMPORTACAO_CSV_SUAP);
                    mesclada.setMesclavel(Boolean.FALSE);
                    mesclada.setStatus(StatusMatriculaEnum.CURSANDO);
                    matriculaRepository.save(mesclada);
                    matriculasCriadas++;
                } else {
                    Matricula novaMatricula = new Matricula();
                    novaMatricula.setOfertaDisciplinaId(oferta.getId());
                    novaMatricula.setPerfilEstudanteId(perfil.getId());
                    novaMatricula.setOrigemMatricula(OrigemMatriculaEnum.IMPORTACAO_CSV_SUAP);
                    novaMatricula.setStatus(StatusMatriculaEnum.CURSANDO);
                    novaMatricula.setMesclavel(Boolean.FALSE);
                    matriculaRepository.save(novaMatricula);
                    matriculasCriadas++;
                }
            }
        }

        log.info(
                "Importação CSV em lote concluída: linhas={}, criadas={}, jaExistentes={}, usuarios={}, perfis={}",
                linhas.size(), matriculasCriadas, matriculasJaExistentes, usuariosProvisionados, perfisProvisionados);

        return new ImportacaoLoteMatriculaResultado(
                linhas.size(),
                matriculasCriadas,
                matriculasJaExistentes,
                usuariosProvisionados,
                perfisProvisionados
        );
    }

    private void validarRegrasNegocio(Matricula matricula, boolean isUpdate) {
        if (matricula.getPerfilEstudanteId() == null
                || !perfilEstudanteRepository.existsById(matricula.getPerfilEstudanteId())) {
            throw new BusinessException(
                    "Perfil de estudante não encontrado para o id: " + matricula.getPerfilEstudanteId());
        }

        boolean ehPrintLocal = matricula.getOrigemMatricula() == OrigemMatriculaEnum.PRINT_SUAP_LOCAL
                && matricula.getOfertaDisciplinaId() == null;

        if (!ehPrintLocal) {
            if (matricula.getOfertaDisciplinaId() == null
                    || !ofertaDisciplinaRepository.existsById(matricula.getOfertaDisciplinaId())) {
                throw new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + matricula.getOfertaDisciplinaId());
            }

            boolean duplicada = isUpdate
                    ? matriculaRepository.existsByOfertaDisciplinaIdAndPerfilEstudanteIdAndIdNot(
                            matricula.getOfertaDisciplinaId(),
                            matricula.getPerfilEstudanteId(),
                            matricula.getId())
                    : matriculaRepository.existsByOfertaDisciplinaIdAndPerfilEstudanteId(
                            matricula.getOfertaDisciplinaId(),
                            matricula.getPerfilEstudanteId());

            if (duplicada) {
                throw new BusinessException(
                        "O estudante informado já está matriculado nesta oferta de disciplina.");
            }
        }
    }

    private Usuario provisionarUsuarioEstudante(LinhaCsv linha) {
        Usuario novo = new Usuario();
        novo.setLogin(linha.matriculaSuap());
        novo.setEmail(linha.email());
        novo.setHashAcesso(passwordHashService.gerarHash(gerarCredencialTemporariaSegura()));
        novo.setNomeCompleto(linha.nome());
        novo.setNomeExibicao(extrairNomeExibicao(linha.nome()));
        novo.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        novo.setAtivo(Boolean.TRUE);
        return usuarioRepository.save(novo);
    }

    private PerfilEstudante provisionarPerfilEstudante(
            Usuario usuario,
            OfertaDisciplina oferta,
            String matriculaSuap,
            String semestreIngresso) {
        PerfilEstudante perfil = new PerfilEstudante();
        perfil.setUsuarioId(usuario.getId());
        perfil.setCursoId(oferta.getCursoId());
        perfil.setTurmaBaseId(oferta.getTurmaBaseId());
        perfil.setMatriculaSuap(matriculaSuap);
        perfil.setSemestreIngresso(semestreIngresso);
        perfil.setSemestreAtual(1);
        perfil.setAtivo(Boolean.TRUE);
        return perfilEstudanteRepository.save(perfil);
    }

    private String resolverSemestreIngresso(OfertaDisciplina oferta, Map<Long, String> cacheCodigoPeriodo) {
        return cacheCodigoPeriodo.computeIfAbsent(oferta.getPeriodoLetivoId(), periodoId -> {
            Optional<PeriodoLetivo> periodoOpt = periodoLetivoRepository.findById(periodoId);
            if (periodoOpt.isPresent() && periodoOpt.get().getCodigo() != null) {
                String codigo = periodoOpt.get().getCodigo().trim();
                return codigo.length() > 15 ? codigo.substring(0, 15) : codigo;
            }
            LocalDate hoje = LocalDate.now();
            int semestre = hoje.getMonthValue() <= 6 ? 1 : 2;
            return hoje.getYear() + "." + semestre;
        });
    }

    private List<LinhaCsv> lerEValidarLinhasCsv(String conteudo) {
        List<LinhaCsv> resultado = new ArrayList<>();
        char delimitador = detectarDelimitador(conteudo);

        try (BufferedReader reader = new BufferedReader(new StringReader(conteudo))) {
            String linhaBruta;
            int numeroLinha = 0;
            boolean primeiraLinhaNaoVazia = true;

            while ((linhaBruta = reader.readLine()) != null) {
                numeroLinha++;
                if (linhaBruta.isBlank()) {
                    continue;
                }

                List<String> colunas = separarColunasCsv(linhaBruta, delimitador);
                if (primeiraLinhaNaoVazia) {
                    primeiraLinhaNaoVazia = false;
                    if (ehCabecalhoEsperado(colunas)) {
                        continue;
                    }
                }

                if (resultado.size() >= MAX_LINHAS_CSV) {
                    throw new BusinessException(
                            "O CSV excede o limite máximo de " + MAX_LINHAS_CSV + " registros por importação.");
                }

                if (colunas.size() != 4) {
                    throw new BusinessException(
                            "Linha " + numeroLinha
                                    + ": formato inválido. Esperado exatamente 4 colunas (diario_suap,matricula_suap,nome,email).");
                }

                String diarioSuap = sanitizarTexto(colunas.get(0));
                String matriculaSuap = sanitizarTexto(colunas.get(1));
                String nome = sanitizarTexto(colunas.get(2));
                String email = sanitizarTexto(colunas.get(3)).toLowerCase(Locale.ROOT);

                validarColunasLinha(numeroLinha, diarioSuap, matriculaSuap, nome, email);
                resultado.add(new LinhaCsv(numeroLinha, diarioSuap, matriculaSuap, nome, email));
            }
        } catch (IOException ex) {
            throw new BusinessException("Erro ao processar o conteúdo CSV informado.");
        }

        return resultado;
    }

    private void validarColunasLinha(
            int numeroLinha,
            String diarioSuap,
            String matriculaSuap,
            String nome,
            String email) {
        if (diarioSuap.isBlank() || diarioSuap.length() > 50) {
            throw new BusinessException(
                    "Linha " + numeroLinha + ": 'diario_suap' é obrigatório e deve ter até 50 caracteres.");
        }
        if (matriculaSuap.isBlank() || matriculaSuap.length() > 40) {
            throw new BusinessException(
                    "Linha " + numeroLinha + ": 'matricula_suap' é obrigatória e deve ter até 40 caracteres.");
        }
        if (nome.isBlank() || nome.length() > 160) {
            throw new BusinessException(
                    "Linha " + numeroLinha + ": 'nome' é obrigatório e deve ter até 160 caracteres.");
        }
        if (email.isBlank() || email.length() > 160 || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new BusinessException(
                    "Linha " + numeroLinha + ": 'email' informado é inválido (" + email + ").");
        }
    }

    private char detectarDelimitador(String conteudo) {
        int quebra = conteudo.indexOf('\n');
        String primeiraLinha = quebra >= 0 ? conteudo.substring(0, quebra) : conteudo;
        long virgulas = primeiraLinha.chars().filter(ch -> ch == ',').count();
        long pontoVirgulas = primeiraLinha.chars().filter(ch -> ch == ';').count();
        return pontoVirgulas > virgulas ? ';' : ',';
    }

    private List<String> separarColunasCsv(String linha, char delimitador) {
        List<String> colunas = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean dentroAspas = false;

        for (int i = 0; i < linha.length(); i++) {
            char c = linha.charAt(i);
            if (c == '"') {
                if (dentroAspas && i + 1 < linha.length() && linha.charAt(i + 1) == '"') {
                    atual.append('"');
                    i++;
                } else {
                    dentroAspas = !dentroAspas;
                }
            } else if (c == delimitador && !dentroAspas) {
                colunas.add(atual.toString().trim());
                atual.setLength(0);
            } else {
                atual.append(c);
            }
        }
        colunas.add(atual.toString().trim());
        return colunas;
    }

    private boolean ehCabecalhoEsperado(List<String> colunas) {
        if (colunas.size() != 4) {
            return false;
        }
        return "diario_suap".equalsIgnoreCase(colunas.get(0).trim())
                && "matricula_suap".equalsIgnoreCase(colunas.get(1).trim())
                && "nome".equalsIgnoreCase(colunas.get(2).trim())
                && "email".equalsIgnoreCase(colunas.get(3).trim());
    }

    private String removerBomUtf8(String texto) {
        if (!texto.isEmpty() && texto.charAt(0) == '\uFEFF') {
            return texto.substring(1);
        }
        return texto;
    }

    private String sanitizarTexto(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replaceAll("[\\p{Cntrl}]", "").trim();
    }

    private String extrairNomeExibicao(String nomeCompleto) {
        String[] partes = nomeCompleto.trim().split("\\s+");
        String exibicao = partes.length > 0 ? partes[0] : nomeCompleto;
        return exibicao.length() > 80 ? exibicao.substring(0, 80) : exibicao;
    }

    private String gerarCredencialTemporariaSegura() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private record LinhaCsv(
            int numeroLinha,
            String diarioSuap,
            String matriculaSuap,
            String nome,
            String email
    ) {
    }
}
