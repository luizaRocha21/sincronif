package br.com.ifba.curso.service;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação das regras de negócio para Curso (padrão PRG04).
 * Garante unicidade da sigla e do código, integridade da modalidade vinculada
 * e isolamento de cursos por {@code docentes_cursos} para o perfil {@code DOCENTE}.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class CursoService implements CursoIService {

    private final CursoRepository cursoRepository;
    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final DocenteCursoRepository docenteCursoRepository;

    @Override
    public Page<Curso> findAll(Pageable pageable) {
        log.info("Listando cursos paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        Optional<Set<Long>> cursosDocenteOpt = resolverCursosPermitidosDocenteAutenticado();
        if (cursosDocenteOpt.isPresent()) {
            Set<Long> cursosPermitidos = cursosDocenteOpt.get();
            if (cursosPermitidos.isEmpty()) {
                return Page.empty(pageable);
            }
            List<Curso> filtrados = cursoRepository.findAllById(cursosPermitidos).stream()
                    .sorted(Comparator.comparing(Curso::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
            return paginar(filtrados, pageable);
        }
        return cursoRepository.findAll(pageable);
    }

    @Override
    public Page<Curso> findByModalidadeId(Long modalidadeId, Pageable pageable) {
        validarModalidadeExistente(modalidadeId);
        log.info("Listando cursos da modalidade ID: {} - página: {}, tamanho: {}",
                modalidadeId, pageable.getPageNumber(), pageable.getPageSize());
        Optional<Set<Long>> cursosDocenteOpt = resolverCursosPermitidosDocenteAutenticado();
        if (cursosDocenteOpt.isPresent()) {
            Set<Long> cursosPermitidos = cursosDocenteOpt.get();
            if (cursosPermitidos.isEmpty()) {
                return Page.empty(pageable);
            }
            List<Curso> filtrados = cursoRepository.findAllById(cursosPermitidos).stream()
                    .filter(curso -> modalidadeId.equals(curso.getModalidadeId()))
                    .sorted(Comparator.comparing(Curso::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
            return paginar(filtrados, pageable);
        }
        return cursoRepository.findByModalidadeId(modalidadeId, pageable);
    }

    @Override
    public Curso findById(Long id) {
        return cursoRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Curso não encontrado para o ID: " + id));
    }

    @Override
    @Transactional
    public Curso save(Curso curso) {
        normalizarCampos(curso);
        validarModalidadeExistente(curso.getModalidadeId());

        if (cursoRepository.existsBySiglaIgnoreCase(curso.getSigla())) {
            throw new BusinessException(
                    "Já existe um curso cadastrado com a sigla: " + curso.getSigla());
        }

        if (cursoRepository.existsByCodigoIgnoreCase(curso.getCodigo())) {
            throw new BusinessException(
                    "Já existe um curso cadastrado com o código: " + curso.getCodigo());
        }

        log.info("Salvando novo curso: {} ({})", curso.getSigla(), curso.getCodigo());
        return cursoRepository.save(curso);
    }

    @Override
    @Transactional
    public Curso update(Curso curso) {
        Curso existente = findById(curso.getId());
        normalizarCampos(curso);
        validarModalidadeExistente(curso.getModalidadeId());

        if (cursoRepository.existsBySiglaIgnoreCaseAndIdNot(curso.getSigla(), curso.getId())) {
            throw new BusinessException(
                    "Já existe outro curso cadastrado com a sigla: " + curso.getSigla());
        }

        if (cursoRepository.existsByCodigoIgnoreCaseAndIdNot(curso.getCodigo(), curso.getId())) {
            throw new BusinessException(
                    "Já existe outro curso cadastrado com o código: " + curso.getCodigo());
        }

        curso.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando curso ID: {}", curso.getId());
        return cursoRepository.save(curso);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Curso existente = findById(id);
        log.info("Removendo curso ID: {}", id);
        cursoRepository.delete(existente);
    }

    private void validarModalidadeExistente(Long modalidadeId) {
        if (modalidadeId == null || !modalidadeEnsinoRepository.existsById(modalidadeId)) {
            throw new BusinessException(
                    "Modalidade de ensino não encontrada para o ID: " + modalidadeId);
        }
    }

    private void normalizarCampos(Curso curso) {
        if (curso.getCodigo() != null) {
            curso.setCodigo(curso.getCodigo().trim().toUpperCase());
        }
        if (curso.getSigla() != null) {
            curso.setSigla(curso.getSigla().trim().toUpperCase());
        }
        if (curso.getNome() != null) {
            curso.setNome(curso.getNome().trim());
        }
        if (curso.getCorTemaHex() == null || curso.getCorTemaHex().isBlank()) {
            curso.setCorTemaHex("#1B5E3A");
        } else {
            curso.setCorTemaHex(curso.getCorTemaHex().trim().toUpperCase());
        }
    }

    private Optional<Set<Long>> resolverCursosPermitidosDocenteAutenticado() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Optional.empty();
        }
        Optional<Usuario> usuarioOpt = usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()));
        if (usuarioOpt.isEmpty() || usuarioOpt.get().getPapelPrincipal() != PapelUsuarioEnum.DOCENTE) {
            return Optional.empty();
        }
        Optional<PerfilDocente> perfilOpt = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()));
        if (perfilOpt.isEmpty()) {
            return Optional.of(Set.of());
        }
        Set<Long> cursoIds = docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(perfilOpt.get().getId())
                .stream()
                .map(DocenteCurso::getCursoId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return Optional.of(cursoIds);
    }

    private Page<Curso> paginar(List<Curso> itens, Pageable pageable) {
        if (itens == null || itens.isEmpty()) {
            return Page.empty(pageable);
        }
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(itens, Pageable.unpaged(), itens.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), itens.size());
        int fim = Math.min(inicio + pageable.getPageSize(), itens.size());
        return new PageImpl<>(itens.subList(inicio, fim), pageable, itens.size());
    }
}
