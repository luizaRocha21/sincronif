-- =============================================================================
-- SincronIF - Sistema de Gestão Acadêmica Multi-Curso (IFBA Campus Irecê)
-- Script DML: Seed Inicial (Modalidades de Ensino, Cursos e Faixas Noturnas)
-- =============================================================================

BEGIN;

-- =============================================================================
-- 1. MODALIDADES DE ENSINO
-- SUPERIOR (ativa), TECNICO_INTEGRADO (inativa) e PROEJA (inativa)
-- =============================================================================
INSERT INTO modalidades_ensino (
    codigo,
    nome,
    nivel_ensino,
    regime_padrao,
    ativa
) VALUES
    ('SUPERIOR', 'Ensino Superior de Graduação', 'GRADUACAO', 'SEMESTRAL', TRUE),
    ('TECNICO_INTEGRADO', 'Ensino Técnico Integrado ao Ensino Médio', 'MEDIO_TECNICO', 'ANUAL', FALSE),
    ('PROEJA', 'Educação Profissional Integrada à Educação de Jovens e Adultos', 'EJA_TECNICO', 'SEMESTRAL', FALSE)
ON CONFLICT (codigo) DO UPDATE SET
    nome = EXCLUDED.nome,
    nivel_ensino = EXCLUDED.nivel_ensino,
    regime_padrao = EXCLUDED.regime_padrao,
    ativa = EXCLUDED.ativa,
    atualizado_em = NOW();

-- =============================================================================
-- 2. CURSOS DO CAMPUS IRECÊ (Vinculados à modalidade SUPERIOR)
-- ADS: 6 períodos, 2400h, 200h estágio, 100h AC, exige_tcc=true, #1B5E3A
-- MIND: #0F4C5C
-- =============================================================================
INSERT INTO cursos (
    modalidade_id,
    codigo,
    sigla,
    nome,
    turno_padrao,
    total_periodos,
    carga_horaria_total,
    carga_horaria_estagio,
    carga_horaria_atividades_complementares,
    exige_tcc,
    cor_tema_hex,
    ativo
) VALUES
    (
        (SELECT id FROM modalidades_ensino WHERE codigo = 'SUPERIOR'),
        'SUP-ADS',
        'ADS',
        'Tecnologia em Análise e Desenvolvimento de Sistemas',
        'NOTURNO',
        6,
        2400,
        200,
        100,
        TRUE,
        '#1B5E3A',
        TRUE
    ),
    (
        (SELECT id FROM modalidades_ensino WHERE codigo = 'SUPERIOR'),
        'SUP-MIND',
        'MIND',
        'Tecnologia em Manutenção Industrial',
        'NOTURNO',
        6,
        2400,
        200,
        100,
        TRUE,
        '#0F4C5C',
        TRUE
    )
ON CONFLICT (codigo) DO UPDATE SET
    modalidade_id = EXCLUDED.modalidade_id,
    sigla = EXCLUDED.sigla,
    nome = EXCLUDED.nome,
    turno_padrao = EXCLUDED.turno_padrao,
    total_periodos = EXCLUDED.total_periodos,
    carga_horaria_total = EXCLUDED.carga_horaria_total,
    carga_horaria_estagio = EXCLUDED.carga_horaria_estagio,
    carga_horaria_atividades_complementares = EXCLUDED.carga_horaria_atividades_complementares,
    exige_tcc = EXCLUDED.exige_tcc,
    cor_tema_hex = EXCLUDED.cor_tema_hex,
    ativo = EXCLUDED.ativo,
    atualizado_em = NOW();

-- =============================================================================
-- 3. FAIXAS DE HORÁRIO NOTURNAS DO CAMPUS IRECÊ
-- N12 (17:20-18:50), N34 (18:50-20:20) e N56 (20:30-22:00)
-- =============================================================================
INSERT INTO faixas_horario_campus (
    codigo,
    turno,
    ordem,
    hora_inicio,
    hora_fim,
    quantidade_tempos,
    descricao,
    ativa
) VALUES
    ('N12', 'NOTURNO', 1, '17:20:00', '18:50:00', 2, '1º e 2º tempos noturnos (17:20 às 18:50)', TRUE),
    ('N34', 'NOTURNO', 2, '18:50:00', '20:20:00', 2, '3º e 4º tempos noturnos (18:50 às 20:20)', TRUE),
    ('N56', 'NOTURNO', 3, '20:30:00', '22:00:00', 2, '5º e 6º tempos noturnos (20:30 às 22:00 - após intervalo)', TRUE)
ON CONFLICT (codigo) DO UPDATE SET
    turno = EXCLUDED.turno,
    ordem = EXCLUDED.ordem,
    hora_inicio = EXCLUDED.hora_inicio,
    hora_fim = EXCLUDED.hora_fim,
    quantidade_tempos = EXCLUDED.quantidade_tempos,
    descricao = EXCLUDED.descricao,
    ativa = EXCLUDED.ativa,
    atualizado_em = NOW();

COMMIT;
