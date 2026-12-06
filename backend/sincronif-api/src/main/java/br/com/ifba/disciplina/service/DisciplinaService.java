package br.com.ifba.disciplina.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.entity.DisciplinaPreRequisito;
import br.com.ifba.disciplina.repository.DisciplinaPreRequisitoRepository;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de regras de negócio da entidade Disciplina com pré-requisitos N:N (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class DisciplinaService implements DisciplinaIService {

    private final DisciplinaRepository disciplinaRepository;
    private final DisciplinaPreRequisitoRepository preRequisitoRepository;
    private final CursoRepository cursoRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<Disciplina> findAll(Pageable pageable) {
        log.info("Listando disciplinas paginadas: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        Page<Disciplina> page = disciplinaRepository.findAll(pageable);
        carregarPreRequisitos(page.getContent());
        return page;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Disciplina> findByCursoId(Long cursoId, Pageable pageable) {
        if (cursoId == null) {
            throw new BusinessException("O identificador do curso é obrigatório para filtragem.");
        }
        if (!cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o id: " + cursoId);
        }
        log.info("Listando disciplinas do curso id={}", cursoId);
        Page<Disciplina> page = disciplinaRepository.findByCursoId(cursoId, pageable);
        carregarPreRequisitos(page.getContent());
        return page;
    }

    @Override
    @Transactional(readOnly = true)
    public Disciplina findById(Long id) {
        log.info("Buscando disciplina por id={}", id);
        Disciplina disciplina = disciplinaRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Disciplina não encontrada para o id: " + id));
        carregarPreRequisitos(List.of(disciplina));
        return disciplina;
    }

    @Override
    @Transactional
    public Disciplina save(Disciplina disciplina) {
        normalizarCampos(disciplina);
        validarRegrasNegocio(disciplina, false);

        Set<Long> preRequisitosSolicitados = copiarPreRequisitos(disciplina.getPreRequisitosIds());
        validarPreRequisitos(null, disciplina.getCursoId(), preRequisitosSolicitados);

        log.info("Salvando nova disciplina codigo={} para cursoId={}",
                disciplina.getCodigo(), disciplina.getCursoId());
        Disciplina salva = disciplinaRepository.save(disciplina);
        sincronizarPreRequisitos(salva.getId(), salva.getCursoId(), preRequisitosSolicitados);
        salva.setPreRequisitosIds(preRequisitosSolicitados);
        return salva;
    }

    @Override
    @Transactional
    public void update(Disciplina disciplina) {
        if (disciplina.getId() == null) {
            throw new BusinessException("O identificador da disciplina é obrigatório para atualização.");
        }
        Disciplina existente = disciplinaRepository.findById(disciplina.getId())
                .orElseThrow(() -> new BusinessException(
                        "Disciplina não encontrada para o id: " + disciplina.getId()));

        normalizarCampos(disciplina);
        validarRegrasNegocio(disciplina, true);

        Set<Long> preRequisitosSolicitados = copiarPreRequisitos(disciplina.getPreRequisitosIds());
        validarPreRequisitos(disciplina.getId(), disciplina.getCursoId(), preRequisitosSolicitados);

        disciplina.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando disciplina id={} codigo={}", disciplina.getId(), disciplina.getCodigo());
        disciplinaRepository.save(disciplina);
        sincronizarPreRequisitos(disciplina.getId(), disciplina.getCursoId(), preRequisitosSolicitados);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Disciplina existente = disciplinaRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Disciplina não encontrada para o id: " + id));
        log.info("Removendo disciplina id={} codigo={}", existente.getId(), existente.getCodigo());
        preRequisitoRepository.deleteByDisciplinaId(id);
        preRequisitoRepository.deleteByPrerequisitoId(id);
        disciplinaRepository.delete(existente);
    }

    private void normalizarCampos(Disciplina disciplina) {
        if (disciplina.getCodigo() != null) {
            disciplina.setCodigo(disciplina.getCodigo().trim().toUpperCase());
        }
        if (disciplina.getSigla() != null) {
            disciplina.setSigla(disciplina.getSigla().trim().toUpperCase());
        }
        if (disciplina.getNome() != null) {
            disciplina.setNome(disciplina.getNome().trim());
        }
        if (disciplina.getCargaHorariaTeorica() == null) {
            disciplina.setCargaHorariaTeorica(0);
        }
        if (disciplina.getCargaHorariaPratica() == null) {
            disciplina.setCargaHorariaPratica(0);
        }
    }

    private void validarRegrasNegocio(Disciplina disciplina, boolean isUpdate) {
        if (disciplina.getCursoId() == null || !cursoRepository.existsById(disciplina.getCursoId())) {
            throw new BusinessException("Curso não encontrado para o id: " + disciplina.getCursoId());
        }

        if (disciplina.getCargaHorariaTeorica() + disciplina.getCargaHorariaPratica() > disciplina.getCargaHorariaTotal()) {
            throw new BusinessException(
                    "A soma das cargas horárias teórica e prática não pode exceder a carga horária total.");
        }

        boolean codigoDuplicado = isUpdate
                ? disciplinaRepository.existsByCodigoIgnoreCaseAndIdNot(disciplina.getCodigo(), disciplina.getId())
                : disciplinaRepository.existsByCodigoIgnoreCase(disciplina.getCodigo());

        if (codigoDuplicado) {
            throw new BusinessException("Já existe disciplina cadastrada com o código: " + disciplina.getCodigo());
        }
    }

    private Set<Long> copiarPreRequisitos(Set<Long> preRequisitosIds) {
        Set<Long> resultado = new LinkedHashSet<>();
        if (preRequisitosIds != null) {
            for (Long preId : preRequisitosIds) {
                if (preId != null) {
                    resultado.add(preId);
                }
            }
        }
        return resultado;
    }

    private void validarPreRequisitos(Long disciplinaId, Long cursoId, Set<Long> preRequisitosIds) {
        for (Long preId : preRequisitosIds) {
            if (disciplinaId != null && disciplinaId.equals(preId)) {
                throw new BusinessException("Uma disciplina não pode ser pré-requisito de si mesma.");
            }
            Disciplina pre = disciplinaRepository.findById(preId)
                    .orElseThrow(() -> new BusinessException(
                            "Disciplina pré-requisito não encontrada para o id: " + preId));
            if (!cursoId.equals(pre.getCursoId())) {
                throw new BusinessException(
                        "A disciplina pré-requisito id=" + preId + " pertence a outro curso.");
            }
            if (disciplinaId != null && preRequisitoRepository.existsByDisciplinaIdAndPrerequisitoId(preId, disciplinaId)) {
                throw new BusinessException(
                        "Dependência circular detectada entre as disciplinas id=" + disciplinaId + " e id=" + preId + ".");
            }
        }
    }

    private void sincronizarPreRequisitos(Long disciplinaId, Long cursoId, Set<Long> preRequisitosIds) {
        preRequisitoRepository.deleteByDisciplinaId(disciplinaId);
        for (Long preId : preRequisitosIds) {
            DisciplinaPreRequisito vinculo = new DisciplinaPreRequisito();
            vinculo.setCursoId(cursoId);
            vinculo.setDisciplinaId(disciplinaId);
            vinculo.setPrerequisitoId(preId);
            vinculo.setEhCorequisito(Boolean.FALSE);
            vinculo.setObrigatorio(Boolean.TRUE);
            preRequisitoRepository.save(vinculo);
        }
    }

    private void carregarPreRequisitos(List<Disciplina> disciplinas) {
        if (disciplinas == null || disciplinas.isEmpty()) {
            return;
        }
        List<Long> ids = disciplinas.stream()
                .map(Disciplina::getId)
                .filter(id -> id != null)
                .toList();
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, Set<Long>> mapa = preRequisitoRepository.findByDisciplinaIdIn(ids).stream()
                .collect(Collectors.groupingBy(
                        DisciplinaPreRequisito::getDisciplinaId,
                        Collectors.mapping(DisciplinaPreRequisito::getPrerequisitoId, Collectors.toCollection(LinkedHashSet::new))
                ));
        for (Disciplina d : disciplinas) {
            d.setPreRequisitosIds(mapa.getOrDefault(d.getId(), new LinkedHashSet<>()));
        }
    }
}
