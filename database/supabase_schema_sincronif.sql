-- =============================================================================
-- SincronIF - Sistema de Gestão Acadêmica Multi-Curso (IFBA Campus Irecê)
-- Script DDL: Extensões, 12 ENUMs de Domínio, 25 Tabelas e Índices
-- =============================================================================

-- 1. HABILITAÇÃO DO PGVECTOR (Para busca semântica RAG com embeddings de 768 dimensões)
CREATE EXTENSION IF NOT EXISTS vector;

-- =============================================================================
-- 2. ENUMS DE DOMÍNIO (12 Tipos Enumerados)
-- =============================================================================

DO $$ BEGIN
    -- 1. Papel principal de acesso no sistema (RBAC)
    CREATE TYPE papel_usuario_enum AS ENUM (
        'SUPER_ADMIN',
        'ADMIN_CURSO',
        'DOCENTE',
        'REPRESENTANTE_TURMA',
        'MEMBRO_DA',
        'ESTUDANTE'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 2. Turnos de funcionamento do campus
    CREATE TYPE turno_enum AS ENUM (
        'MATUTINO',
        'VESPERTINO',
        'NOTURNO',
        'INTEGRAL'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 3. Tipos de dia no calendário acadêmico base
    CREATE TYPE tipo_dia_calendario_enum AS ENUM (
        'LETIVO',
        'SABADO_LETIVO',
        'FERIADO_NACIONAL',
        'FERIADO_ESTADUAL',
        'FERIADO_MUNICIPAL',
        'PONTO_FACULTATIVO',
        'RECESSO_ACADEMICO',
        'CONSELHO_CLASSE',
        'EVENTO_INSTITUCIONAL'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 4. Dia da semana para grade de horários e referência de sábados letivos
    CREATE TYPE dia_semana_enum AS ENUM (
        'SEGUNDA',
        'TERCA',
        'QUARTA',
        'QUINTA',
        'SEXTA',
        'SABADO'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 5. Status da matrícula do estudante em uma oferta de disciplina
    CREATE TYPE status_matricula_enum AS ENUM (
        'CURSANDO',
        'APROVADO',
        'REPROVADO_NOTA',
        'REPROVADO_FALTA',
        'TRANCADO',
        'DISPENSADO'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 6. Tipo de material sincronizado via Google Classroom / RAG
    CREATE TYPE tipo_material_classroom_enum AS ENUM (
        'AVISO',
        'ATIVIDADE',
        'MATERIAL_APOIO',
        'PLANO_ENSINO',
        'EMENTA',
        'SLIDE',
        'LISTA_EXERCICIO'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 7. Status operacional de uma sessão de aula
    CREATE TYPE status_sessao_aula_enum AS ENUM (
        'CONFIRMADA',
        'CANCELADA_DOCENTE',
        'CANCELADA_INSTITUCIONAL',
        'REPOSICAO',
        'ANTECIPACAO',
        'LIBERADA_ACORDO',
        'ASSINCRONA'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 8. Nível de risco/impacto do alerta de deslocamento intermunicipal
    CREATE TYPE nivel_alerta_deslocamento_enum AS ENUM (
        'NORMAL',
        'ATENCAO_AULA_UNICA',
        'RISCO_JANELA_VAGA',
        'VIAGEM_CANCELADA_TOTAL'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 9. Status de fluxo de solicitações de reposição ou acordos de liberação
    CREATE TYPE status_fluxo_aprovacao_enum AS ENUM (
        'PENDENTE_TURMA',
        'PENDENTE_DOCENTE',
        'PENDENTE_COORDENACAO',
        'APROVADA',
        'REJEITADA',
        'CANCELADA'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 10. Categoria de eventos acadêmicos (avaliações, entregas, palestras)
    CREATE TYPE tipo_evento_academico_enum AS ENUM (
        'PROVA_PRESENCIAL',
        'ENTREGA_TRABALHO',
        'SEMINARIO',
        'AULA_CAMPO',
        'DEFESA_TCC',
        'EVENTO_CURSO',
        'REUNIAO_COLEGIADO'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 11. Status de negociação de conflito de avaliações/eventos no mesmo dia
    CREATE TYPE status_negociacao_conflito_enum AS ENUM (
        'ABERTA',
        'EM_DIALOGO',
        'ACORDO_ESTABELECIDO',
        'ESCALADA_COORDENACAO',
        'RESOLVIDA',
        'ENCERRADA_SEM_ACORDO'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    -- 12. Tipo de operação registrada na trilha de auditoria
    CREATE TYPE acao_auditoria_enum AS ENUM (
        'CREATE',
        'UPDATE',
        'SOFT_DELETE',
        'LOGIN',
        'APROVACAO_FLUXO',
        'REJEICAO_FLUXO',
        'SINCRONIZACAO_CLASSROOM',
        'ALERTA_DESLOCAMENTO_EMITIDO'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;


-- =============================================================================
-- 3. BLOCO INSTITUCIONAL (8 Tabelas)
-- =============================================================================

-- 3.1. Modalidades de Ensino (Superior, Técnico Integrado, PROEJA)
CREATE TABLE IF NOT EXISTS modalidades_ensino (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    codigo VARCHAR(40) NOT NULL UNIQUE,
    nome VARCHAR(120) NOT NULL,
    nivel_ensino VARCHAR(60) NOT NULL,
    regime_padrao VARCHAR(40) NOT NULL DEFAULT 'SEMESTRAL',
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3.2. Cursos (ADS, MIND, etc.)
CREATE TABLE IF NOT EXISTS cursos (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    modalidade_id BIGINT NOT NULL REFERENCES modalidades_ensino(id) ON DELETE RESTRICT,
    codigo VARCHAR(30) NOT NULL UNIQUE,
    sigla VARCHAR(20) NOT NULL UNIQUE,
    nome VARCHAR(160) NOT NULL,
    turno_padrao turno_enum NOT NULL DEFAULT 'NOTURNO',
    total_periodos INTEGER NOT NULL DEFAULT 6,
    carga_horaria_total INTEGER NOT NULL DEFAULT 2400,
    carga_horaria_estagio INTEGER NOT NULL DEFAULT 0,
    carga_horaria_atividades_complementares INTEGER NOT NULL DEFAULT 0,
    exige_tcc BOOLEAN NOT NULL DEFAULT FALSE,
    cor_tema_hex VARCHAR(7) NOT NULL DEFAULT '#1B5E3A',
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3.3. Períodos Letivos (ex.: 2026.1, Ano Letivo 2026)
CREATE TABLE IF NOT EXISTS periodos_letivos (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    modalidade_id BIGINT NOT NULL REFERENCES modalidades_ensino(id) ON DELETE RESTRICT,
    codigo VARCHAR(25) NOT NULL,
    ano INTEGER NOT NULL,
    semestre INTEGER,
    data_inicio DATE NOT NULL,
    data_fim DATE NOT NULL,
    em_andamento BOOLEAN NOT NULL DEFAULT FALSE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_periodo_modalidade_codigo UNIQUE (modalidade_id, codigo)
);

-- 3.4. Subperíodos Letivos (Unidades, Bimestres, Etapas dentro de um período letivo)
CREATE TABLE IF NOT EXISTS subperiodos_letivos (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    periodo_letivo_id BIGINT NOT NULL REFERENCES periodos_letivos(id) ON DELETE CASCADE,
    nome VARCHAR(80) NOT NULL,
    ordem INTEGER NOT NULL,
    data_inicio DATE NOT NULL,
    data_fim DATE NOT NULL,
    data_limite_fechamento_notas DATE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_subperiodo_ordem UNIQUE (periodo_letivo_id, ordem)
);

-- 3.5. Dias do Calendário Base Institucional
CREATE TABLE IF NOT EXISTS dias_calendario_base (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    periodo_letivo_id BIGINT NOT NULL REFERENCES periodos_letivos(id) ON DELETE CASCADE,
    modalidade_id BIGINT NOT NULL REFERENCES modalidades_ensino(id) ON DELETE RESTRICT,
    data_referencia DATE NOT NULL,
    tipo_dia tipo_dia_calendario_enum NOT NULL DEFAULT 'LETIVO',
    titulo VARCHAR(160),
    descricao TEXT,
    eh_dia_letivo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_dia_calendario_periodo_data UNIQUE (periodo_letivo_id, data_referencia)
);

-- 3.6. Sábados Letivos com Referência de Dia da Semana
CREATE TABLE IF NOT EXISTS sabados_referencia (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    periodo_letivo_id BIGINT NOT NULL REFERENCES periodos_letivos(id) ON DELETE CASCADE,
    modalidade_id BIGINT NOT NULL REFERENCES modalidades_ensino(id) ON DELETE RESTRICT,
    dia_calendario_id BIGINT REFERENCES dias_calendario_base(id) ON DELETE SET NULL,
    data_sabado DATE NOT NULL,
    dia_semana_referencia dia_semana_enum NOT NULL,
    observacao VARCHAR(255),
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_sabado_referencia_periodo_data UNIQUE (periodo_letivo_id, data_sabado)
);

-- 3.7. Faixas de Horário do Campus (ex.: N12 17:20-18:50, N34 18:50-20:20, N56 20:30-22:00)
CREATE TABLE IF NOT EXISTS faixas_horario_campus (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    codigo VARCHAR(15) NOT NULL UNIQUE,
    turno turno_enum NOT NULL,
    ordem INTEGER NOT NULL,
    hora_inicio TIME NOT NULL,
    hora_fim TIME NOT NULL,
    quantidade_tempos INTEGER NOT NULL DEFAULT 2,
    descricao VARCHAR(100),
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3.8. Turmas Base por Curso e Período Letivo
CREATE TABLE IF NOT EXISTS turmas_base (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    periodo_letivo_id BIGINT NOT NULL REFERENCES periodos_letivos(id) ON DELETE RESTRICT,
    codigo VARCHAR(40) NOT NULL UNIQUE,
    nome VARCHAR(120) NOT NULL,
    semestre_referencia INTEGER NOT NULL,
    turno turno_enum NOT NULL DEFAULT 'NOTURNO',
    sala_padrao VARCHAR(60),
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);


-- =============================================================================
-- 4. BLOCO USUÁRIOS E RBAC (6 Tabelas)
-- =============================================================================

-- 4.1. Usuários (Autenticação unificada e controle de acesso)
CREATE TABLE IF NOT EXISTS usuarios (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    login VARCHAR(100) NOT NULL UNIQUE,
    email VARCHAR(160) NOT NULL UNIQUE,
    hash_acesso VARCHAR(255) NOT NULL,
    nome_completo VARCHAR(160) NOT NULL,
    nome_exibicao VARCHAR(80),
    papel_principal papel_usuario_enum NOT NULL DEFAULT 'ESTUDANTE',
    telefone_whatsapp VARCHAR(25),
    avatar_url TEXT,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    ultimo_login_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4.2. Vínculos de Administradores/Coordenadores de Curso
CREATE TABLE IF NOT EXISTS vinculos_admin_curso (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    cargo VARCHAR(80) NOT NULL DEFAULT 'COORDENADOR_CURSO',
    portaria_designacao VARCHAR(80),
    data_inicio DATE NOT NULL DEFAULT CURRENT_DATE,
    data_fim DATE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_vinculo_admin_usuario_curso UNIQUE (usuario_id, curso_id)
);

-- 4.3. Perfis de Docente
CREATE TABLE IF NOT EXISTS perfis_docente (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE,
    siape VARCHAR(30) UNIQUE,
    titulacao VARCHAR(60),
    area_atuacao VARCHAR(140),
    regime_trabalho VARCHAR(30) DEFAULT 'DE',
    sala_atendimento VARCHAR(60),
    lattes_url TEXT,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4.4. Vínculo Docentes x Cursos (Multi-Curso)
CREATE TABLE IF NOT EXISTS docentes_cursos (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    perfil_docente_id BIGINT NOT NULL REFERENCES perfis_docente(id) ON DELETE CASCADE,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    atuacao_principal BOOLEAN NOT NULL DEFAULT FALSE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_docente_curso UNIQUE (perfil_docente_id, curso_id)
);

-- 4.5. Perfis de Estudante (Incluindo dados de deslocamento intermunicipal e representação)
CREATE TABLE IF NOT EXISTS perfis_estudante (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    turma_base_id BIGINT REFERENCES turmas_base(id) ON DELETE SET NULL,
    matricula_suap VARCHAR(40) NOT NULL UNIQUE,
    semestre_ingresso VARCHAR(15) NOT NULL,
    semestre_atual INTEGER NOT NULL DEFAULT 1,
    municipio_origem VARCHAR(100) NOT NULL DEFAULT 'Irecê',
    utiliza_transporte_intermunicipal BOOLEAN NOT NULL DEFAULT FALSE,
    tempo_medio_deslocamento_min INTEGER NOT NULL DEFAULT 15,
    horario_saida_transporte TIME,
    eh_representante_turma BOOLEAN NOT NULL DEFAULT FALSE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4.6. Mandatos do Diretório Acadêmico (DA) / Representação Estudantil
CREATE TABLE IF NOT EXISTS mandatos_da (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    perfil_estudante_id BIGINT NOT NULL REFERENCES perfis_estudante(id) ON DELETE CASCADE,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    nome_gestao VARCHAR(120) NOT NULL,
    cargo VARCHAR(80) NOT NULL,
    data_inicio DATE NOT NULL,
    data_fim DATE NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);


-- =============================================================================
-- 5. BLOCO ACADÊMICO E RAG (6 Tabelas)
-- =============================================================================

-- 5.1. Disciplinas da Matriz Curricular
CREATE TABLE IF NOT EXISTS disciplinas (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    codigo VARCHAR(30) NOT NULL UNIQUE,
    sigla VARCHAR(20) NOT NULL,
    nome VARCHAR(160) NOT NULL,
    semestre_ideal INTEGER NOT NULL,
    carga_horaria_total INTEGER NOT NULL,
    carga_horaria_teorica INTEGER NOT NULL DEFAULT 0,
    carga_horaria_pratica INTEGER NOT NULL DEFAULT 0,
    optativa BOOLEAN NOT NULL DEFAULT FALSE,
    ementa TEXT,
    objetivos TEXT,
    bibliografia_basica TEXT,
    bibliografia_complementar TEXT,
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5.2. Pré-requisitos e Co-requisitos entre Disciplinas
CREATE TABLE IF NOT EXISTS disciplinas_prerequisitos (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    disciplina_id BIGINT NOT NULL REFERENCES disciplinas(id) ON DELETE CASCADE,
    prerequisito_id BIGINT NOT NULL REFERENCES disciplinas(id) ON DELETE CASCADE,
    eh_corequisito BOOLEAN NOT NULL DEFAULT FALSE,
    obrigatorio BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_disciplina_prerequisito UNIQUE (disciplina_id, prerequisito_id),
    CONSTRAINT chk_disciplina_nao_autorreferenciada CHECK (disciplina_id <> prerequisito_id)
);

-- 5.3. Ofertas de Disciplina no Período Letivo
CREATE TABLE IF NOT EXISTS ofertas_disciplina (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    periodo_letivo_id BIGINT NOT NULL REFERENCES periodos_letivos(id) ON DELETE RESTRICT,
    disciplina_id BIGINT NOT NULL REFERENCES disciplinas(id) ON DELETE RESTRICT,
    turma_base_id BIGINT REFERENCES turmas_base(id) ON DELETE SET NULL,
    docente_responsavel_id BIGINT NOT NULL REFERENCES perfis_docente(id) ON DELETE RESTRICT,
    docente_apoio_id BIGINT REFERENCES perfis_docente(id) ON DELETE SET NULL,
    codigo_oferta VARCHAR(50) NOT NULL UNIQUE,
    sala_padrao VARCHAR(80),
    classroom_course_id VARCHAR(120),
    classroom_link TEXT,
    vagas_totais INTEGER NOT NULL DEFAULT 40,
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5.4. Grade de Horários Semanais de cada Oferta de Disciplina
CREATE TABLE IF NOT EXISTS horarios_oferta (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    oferta_disciplina_id BIGINT NOT NULL REFERENCES ofertas_disciplina(id) ON DELETE CASCADE,
    faixa_horario_id BIGINT NOT NULL REFERENCES faixas_horario_campus(id) ON DELETE RESTRICT,
    dia_semana dia_semana_enum NOT NULL,
    sala_especifica VARCHAR(80),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_oferta_dia_faixa UNIQUE (oferta_disciplina_id, dia_semana, faixa_horario_id)
);

-- 5.5. Matrículas dos Estudantes nas Ofertas de Disciplina
CREATE TABLE IF NOT EXISTS matriculas (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    oferta_disciplina_id BIGINT NOT NULL REFERENCES ofertas_disciplina(id) ON DELETE CASCADE,
    perfil_estudante_id BIGINT NOT NULL REFERENCES perfis_estudante(id) ON DELETE CASCADE,
    status status_matricula_enum NOT NULL DEFAULT 'CURSANDO',
    media_parcial NUMERIC(4,2),
    total_faltas INTEGER NOT NULL DEFAULT 0,
    percentual_frequencia NUMERIC(5,2) NOT NULL DEFAULT 100.00,
    notificacao_push_ativa BOOLEAN NOT NULL DEFAULT TRUE,
    data_matricula TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_matricula_oferta_estudante UNIQUE (oferta_disciplina_id, perfil_estudante_id)
);

-- 5.6. Materiais Sincronizados do Google Classroom com Embedding Vetorial (RAG 768d)
CREATE TABLE IF NOT EXISTS materiais_classroom (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    oferta_disciplina_id BIGINT NOT NULL REFERENCES ofertas_disciplina(id) ON DELETE CASCADE,
    external_activity_id VARCHAR(140) NOT NULL,
    tipo_material tipo_material_classroom_enum NOT NULL DEFAULT 'MATERIAL_APOIO',
    titulo VARCHAR(255) NOT NULL,
    conteudo_extraido TEXT NOT NULL,
    resumo_ia TEXT,
    url_original TEXT,
    storage_bucket_path TEXT,
    data_publicacao_origem TIMESTAMPTZ,
    data_entrega_limite TIMESTAMPTZ,
    embedding_vetorial VECTOR(768),
    sincronizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_material_oferta_external_activity UNIQUE (oferta_disciplina_id, external_activity_id)
);


-- =============================================================================
-- 6. BLOCO OPERACIONAL (10 Tabelas)
-- =============================================================================

-- 6.1. Sessões de Aula (Execução diária do cronograma, com Soft Delete)
CREATE TABLE IF NOT EXISTS sessoes_aula (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    oferta_disciplina_id BIGINT NOT NULL REFERENCES ofertas_disciplina(id) ON DELETE CASCADE,
    horario_oferta_id BIGINT REFERENCES horarios_oferta(id) ON DELETE SET NULL,
    faixa_horario_id BIGINT NOT NULL REFERENCES faixas_horario_campus(id) ON DELETE RESTRICT,
    docente_efetivo_id BIGINT NOT NULL REFERENCES perfis_docente(id) ON DELETE RESTRICT,
    data_aula DATE NOT NULL,
    status status_sessao_aula_enum NOT NULL DEFAULT 'CONFIRMADA',
    conteudo_programatico VARCHAR(255),
    observacao_estudantes TEXT,
    sala_utilizada VARCHAR(80),
    motivo_alteracao TEXT,
    confirmada_pelo_docente BOOLEAN NOT NULL DEFAULT TRUE,
    excluido_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.2. Alertas de Deslocamento Intermunicipal (Prevenção de viagens perdidas)
CREATE TABLE IF NOT EXISTS alertas_deslocamento (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    turma_base_id BIGINT REFERENCES turmas_base(id) ON DELETE SET NULL,
    sessao_aula_origem_id BIGINT REFERENCES sessoes_aula(id) ON DELETE SET NULL,
    data_referencia DATE NOT NULL,
    nivel_alerta nivel_alerta_deslocamento_enum NOT NULL DEFAULT 'ATENCAO_AULA_UNICA',
    titulo VARCHAR(180) NOT NULL,
    mensagem_detalhada TEXT NOT NULL,
    aulas_confirmadas_no_turno INTEGER NOT NULL DEFAULT 0,
    aulas_canceladas_no_turno INTEGER NOT NULL DEFAULT 0,
    recomendacao_viagem VARCHAR(120) NOT NULL,
    notificacao_disparada BOOLEAN NOT NULL DEFAULT FALSE,
    disparado_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.3. Solicitações de Reposição / Antecipação de Aula
CREATE TABLE IF NOT EXISTS solicitacoes_reposicao (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    oferta_disciplina_id BIGINT NOT NULL REFERENCES ofertas_disciplina(id) ON DELETE CASCADE,
    sessao_aula_perdida_id BIGINT REFERENCES sessoes_aula(id) ON DELETE SET NULL,
    sessao_aula_gerada_id BIGINT REFERENCES sessoes_aula(id) ON DELETE SET NULL,
    docente_solicitante_id BIGINT NOT NULL REFERENCES perfis_docente(id) ON DELETE RESTRICT,
    representante_validador_id BIGINT REFERENCES perfis_estudante(id) ON DELETE SET NULL,
    coordenador_aprovador_id BIGINT REFERENCES usuarios(id) ON DELETE SET NULL,
    data_sugerida DATE NOT NULL,
    faixa_horario_sugerida_id BIGINT NOT NULL REFERENCES faixas_horario_campus(id) ON DELETE RESTRICT,
    justificativa TEXT NOT NULL,
    status status_fluxo_aprovacao_enum NOT NULL DEFAULT 'PENDENTE_TURMA',
    votos_favoraveis_turma INTEGER NOT NULL DEFAULT 0,
    votos_contrarios_turma INTEGER NOT NULL DEFAULT 0,
    parecer_final TEXT,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.4. Acordos de Liberação / Troca de Horário entre Docentes e Turma
CREATE TABLE IF NOT EXISTS acordos_liberacao (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    sessao_aula_id BIGINT NOT NULL REFERENCES sessoes_aula(id) ON DELETE CASCADE,
    docente_cedente_id BIGINT NOT NULL REFERENCES perfis_docente(id) ON DELETE RESTRICT,
    docente_receptor_id BIGINT REFERENCES perfis_docente(id) ON DELETE SET NULL,
    representante_turma_id BIGINT REFERENCES perfis_estudante(id) ON DELETE SET NULL,
    data_acordo DATE NOT NULL,
    tipo_acordo VARCHAR(60) NOT NULL DEFAULT 'LIBERACAO_HORARIO',
    atividade_compensatoria TEXT,
    status status_fluxo_aprovacao_enum NOT NULL DEFAULT 'PENDENTE_TURMA',
    assinado_docente_em TIMESTAMPTZ,
    assinado_representante_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.5. Eventos Acadêmicos (Provas, Trabalhos, Defesas, com Soft Delete)
CREATE TABLE IF NOT EXISTS eventos_academicos (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    oferta_disciplina_id BIGINT REFERENCES ofertas_disciplina(id) ON DELETE CASCADE,
    turma_base_id BIGINT REFERENCES turmas_base(id) ON DELETE SET NULL,
    criado_por_usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE RESTRICT,
    tipo_evento tipo_evento_academico_enum NOT NULL DEFAULT 'PROVA_PRESENCIAL',
    titulo VARCHAR(180) NOT NULL,
    descricao TEXT,
    data_evento DATE NOT NULL,
    faixa_horario_id BIGINT REFERENCES faixas_horario_campus(id) ON DELETE SET NULL,
    peso_nota NUMERIC(4,2),
    local_evento VARCHAR(120),
    possui_conflito_detectado BOOLEAN NOT NULL DEFAULT FALSE,
    excluido_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.6. Negociações de Conflito de Avaliações / Eventos
CREATE TABLE IF NOT EXISTS negociacoes_conflito (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE RESTRICT,
    turma_base_id BIGINT REFERENCES turmas_base(id) ON DELETE SET NULL,
    evento_principal_id BIGINT NOT NULL REFERENCES eventos_academicos(id) ON DELETE CASCADE,
    evento_conflitante_id BIGINT REFERENCES eventos_academicos(id) ON DELETE SET NULL,
    iniciada_por_usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE RESTRICT,
    mediador_usuario_id BIGINT REFERENCES usuarios(id) ON DELETE SET NULL,
    data_conflito DATE NOT NULL,
    nova_data_proposta DATE,
    motivo_conflito TEXT NOT NULL,
    status status_negociacao_conflito_enum NOT NULL DEFAULT 'ABERTA',
    resolvida_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.7. Mensagens de Negociação de Conflito
CREATE TABLE IF NOT EXISTS mensagens_negociacao (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    negociacao_conflito_id BIGINT NOT NULL REFERENCES negociacoes_conflito(id) ON DELETE CASCADE,
    autor_usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE RESTRICT,
    conteudo TEXT NOT NULL,
    data_proposta_alternativa DATE,
    eh_proposta_oficial BOOLEAN NOT NULL DEFAULT FALSE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.8. Eventos Pessoais do Estudante / Docente (Agenda privada sincronizada)
CREATE TABLE IF NOT EXISTS eventos_pessoais (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    titulo VARCHAR(160) NOT NULL,
    descricao TEXT,
    data_evento DATE NOT NULL,
    hora_inicio TIME,
    hora_fim TIME,
    lembrete_minutos_antes INTEGER DEFAULT 30,
    concluido BOOLEAN NOT NULL DEFAULT FALSE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.9. Assinaturas Web Push (PWA Notifications)
CREATE TABLE IF NOT EXISTS assinaturas_push (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    endpoint TEXT NOT NULL UNIQUE,
    p256dh_key TEXT NOT NULL,
    auth_key TEXT NOT NULL,
    user_agent VARCHAR(255),
    dispositivo_apelido VARCHAR(80),
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    ultimo_envio_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6.10. Logs de Auditoria Institucional
CREATE TABLE IF NOT EXISTS auditoria_logs (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT REFERENCES usuarios(id) ON DELETE SET NULL,
    curso_id BIGINT REFERENCES cursos(id) ON DELETE SET NULL,
    modalidade_id BIGINT REFERENCES modalidades_ensino(id) ON DELETE SET NULL,
    acao acao_auditoria_enum NOT NULL,
    entidade_afetada VARCHAR(80) NOT NULL,
    registro_afetado_id BIGINT,
    dados_anteriores JSONB,
    dados_novos JSONB,
    ip_origem VARCHAR(45),
    data_ocorrencia DATE NOT NULL DEFAULT CURRENT_DATE,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);


-- =============================================================================
-- 7. ÍNDICES DE PERFORMANCE (Por curso_id, modalidade_id, data e busca vetorial)
-- =============================================================================

-- Índices por modalidade_id
CREATE INDEX IF NOT EXISTS idx_cursos_modalidade_id ON cursos(modalidade_id);
CREATE INDEX IF NOT EXISTS idx_periodos_letivos_modalidade_id ON periodos_letivos(modalidade_id);
CREATE INDEX IF NOT EXISTS idx_dias_calendario_modalidade_data ON dias_calendario_base(modalidade_id, data_referencia);
CREATE INDEX IF NOT EXISTS idx_sabados_referencia_modalidade_data ON sabados_referencia(modalidade_id, data_sabado);
CREATE INDEX IF NOT EXISTS idx_auditoria_logs_modalidade_data ON auditoria_logs(modalidade_id, data_ocorrencia);

-- Índices por curso_id
CREATE INDEX IF NOT EXISTS idx_turmas_base_curso_id ON turmas_base(curso_id);
CREATE INDEX IF NOT EXISTS idx_vinculos_admin_curso_id ON vinculos_admin_curso(curso_id);
CREATE INDEX IF NOT EXISTS idx_docentes_cursos_curso_id ON docentes_cursos(curso_id);
CREATE INDEX IF NOT EXISTS idx_perfis_estudante_curso_id ON perfis_estudante(curso_id);
CREATE INDEX IF NOT EXISTS idx_mandatos_da_curso_id ON mandatos_da(curso_id);
CREATE INDEX IF NOT EXISTS idx_disciplinas_curso_id ON disciplinas(curso_id);
CREATE INDEX IF NOT EXISTS idx_disciplinas_prereq_curso_id ON disciplinas_prerequisitos(curso_id);
CREATE INDEX IF NOT EXISTS idx_ofertas_disciplina_curso_id ON ofertas_disciplina(curso_id);

-- Índices compostos por curso_id e data (Consultas operacionais de alta frequência)
CREATE INDEX IF NOT EXISTS idx_sessoes_aula_curso_data ON sessoes_aula(curso_id, data_aula) WHERE excluido_em IS NULL;
CREATE INDEX IF NOT EXISTS idx_alertas_deslocamento_curso_data ON alertas_deslocamento(curso_id, data_referencia);
CREATE INDEX IF NOT EXISTS idx_solicitacoes_reposicao_curso_data ON solicitacoes_reposicao(curso_id, data_sugerida);
CREATE INDEX IF NOT EXISTS idx_acordos_liberacao_curso_data ON acordos_liberacao(curso_id, data_acordo);
CREATE INDEX IF NOT EXISTS idx_eventos_academicos_curso_data ON eventos_academicos(curso_id, data_evento) WHERE excluido_em IS NULL;
CREATE INDEX IF NOT EXISTS idx_negociacoes_conflito_curso_data ON negociacoes_conflito(curso_id, data_conflito);
CREATE INDEX IF NOT EXISTS idx_auditoria_logs_curso_data ON auditoria_logs(curso_id, data_ocorrencia);

-- Índices adicionais por data e busca vetorial RAG
CREATE INDEX IF NOT EXISTS idx_periodos_letivos_datas ON periodos_letivos(data_inicio, data_fim);
CREATE INDEX IF NOT EXISTS idx_subperiodos_letivos_datas ON subperiodos_letivos(data_inicio, data_fim);
CREATE INDEX IF NOT EXISTS idx_eventos_pessoais_usuario_data ON eventos_pessoais(usuario_id, data_evento);
CREATE INDEX IF NOT EXISTS idx_materiais_classroom_embedding_hnsw ON materiais_classroom USING hnsw (embedding_vetorial vector_cosine_ops);

-- =============================================================================
-- 10. INTEGRAÇÃO INDIVIDUAL DO ESTUDANTE COM GOOGLE CLASSROOM
-- =============================================================================

CREATE TABLE IF NOT EXISTS classroom_turmas (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    google_course_id VARCHAR(120) NOT NULL,
    nome VARCHAR(255) NOT NULL,
    secao VARCHAR(255),
    sala VARCHAR(160),
    descricao TEXT,
    link_classroom TEXT,
    estado VARCHAR(40) NOT NULL DEFAULT 'ACTIVE',
    sincronizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_classroom_turmas_usuario_course UNIQUE (usuario_id, google_course_id)
);

CREATE TABLE IF NOT EXISTS classroom_atividades (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    turma_id BIGINT NOT NULL REFERENCES classroom_turmas(id) ON DELETE CASCADE,
    google_course_id VARCHAR(120) NOT NULL,
    google_coursework_id VARCHAR(140) NOT NULL,
    titulo VARCHAR(255) NOT NULL,
    descricao TEXT,
    tipo VARCHAR(60) NOT NULL DEFAULT 'ASSIGNMENT',
    data_entrega TIMESTAMPTZ,
    pontuacao_maxima NUMERIC(10, 2),
    status_entrega VARCHAR(30) NOT NULL DEFAULT 'PENDENTE',
    link_classroom TEXT,
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_classroom_atividades_usuario_coursework UNIQUE (usuario_id, google_course_id, google_coursework_id)
);

CREATE INDEX IF NOT EXISTS idx_classroom_turmas_usuario ON classroom_turmas(usuario_id);
CREATE INDEX IF NOT EXISTS idx_classroom_atividades_usuario_status_data ON classroom_atividades(usuario_id, status_entrega, data_entrega);
CREATE INDEX IF NOT EXISTS idx_classroom_atividades_turma ON classroom_atividades(turma_id);

-- =============================================================================
-- 11. ESTUDOS SALVOS PELA IA (RESUMOS ANCORADOS E SIMULADOS INTERATIVOS)
-- =============================================================================

CREATE TABLE IF NOT EXISTS estudos_ia_salvos (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    oferta_disciplina_id BIGINT REFERENCES ofertas_disciplina(id) ON DELETE SET NULL,
    disciplina_nome VARCHAR(180),
    tipo VARCHAR(30) NOT NULL,
    topico_foco VARCHAR(300),
    titulo VARCHAR(255) NOT NULL,
    conteudo_json TEXT NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_estudos_ia_salvos_usuario_criado ON estudos_ia_salvos(usuario_id, criado_em DESC);
CREATE INDEX IF NOT EXISTS idx_estudos_ia_salvos_usuario_tipo_criado ON estudos_ia_salvos(usuario_id, tipo, criado_em DESC);

