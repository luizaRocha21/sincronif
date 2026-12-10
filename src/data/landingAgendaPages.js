/**
 * Dados estruturados das 3 folhas da Grande Agenda Interativa do SincronIF:
 * Início, Rotina e Acessar.
 */

export const LANDING_AGENDA_PAGES = [
  {
    id: "inicio",
    numero: 1,
    aba: "Início",
    corAbaChave: "mandacaru",
    selo: "IFBA Campus Irecê · ADS & MIND",
    titulo: "Esteja sincronizado com os eventos do IFBA",
    subtitulo:
      "Acompanhe aulas confirmadas, avaliações, prazos do calendário e avisos do Campus Irecê (ADS e MIND) em uma agenda institucional clara e acessível.",
    destaques: [
      {
        titulo: "Tempo real",
        descricao: "Confirmações e avisos atualizados ao longo do dia.",
      },
      {
        titulo: "Multi-curso",
        descricao: "Organizado por curso e turma para ADS e MIND.",
      },
      {
        titulo: "Gratuito",
        descricao: "Acesso institucional aberto para a comunidade do campus.",
      },
    ],
  },
  {
    id: "rotina",
    numero: 2,
    aba: "Rotina",
    corAbaChave: "primary",
    selo: "Transporte Intermunicipal · Cutoff",
    titulo: "Saiba antes de sair de casa",
    subtitulo:
      "Pensado para quem pega estrada entre cidades da região de Irecê: visualize o status real de cada aula antes do horário limite de embarque.",
    notaTransporte:
      "Alerta calculado com base no seu horário de saída intermunicipal.",
    cartoesStatus: [
      {
        id: "confirmada",
        tom: "success",
        etiquetaStatus: "Confirmada",
        horario: "18h40 · Lab. 02",
        disciplina: "Programação Web (ADS)",
        docente: "Prof. Responsável confirmou às 15h10",
        detalheTransporte:
          "Aula presencial confirmada. Pode seguir para o embarque com tranquilidade.",
      },
      {
        id: "cutoff",
        tom: "warning",
        etiquetaStatus: "Aviso de Cutoff · Prova",
        horario: "20h20 · Sala 07",
        disciplina: "Banco de Dados II (ADS)",
        docente: "Avaliação parcial · Cutoff de saída às 17h30",
        detalheTransporte:
          "Faltam 25 min para o limite do seu ônibus. Verifique recados antes de embarcar.",
      },
      {
        id: "cancelada",
        tom: "danger",
        etiquetaStatus: "Cancelada · Assíncrona",
        horario: "19h00 · Bloco B",
        disciplina: "Gestão de Projetos (MIND)",
        docente: "Alteração registrada às 14h45",
        detalheTransporte:
          "Sem encontro presencial hoje. Atividade assíncrona disponível no Classroom.",
      },
    ],
  },
  {
    id: "acessar",
    numero: 3,
    aba: "Acessar",
    corAbaChave: "sol",
    selo: "Comece Agora · ADS & MIND",
    titulo: "Sua agenda acadêmica pronta para começar",
    subtitulo:
      "Explore imediatamente os eventos públicos do mês do IFBA Campus Irecê ou entre com sua conta para personalizar sua rotina acadêmica.",
    caminhosAcesso: [
      {
        id: "publico",
        selo: "Sem login",
        titulo: "Agenda Pública do Mês (ADS e MIND)",
        descricao:
          "Consulte o calendário institucional oficial, feriados, eventos do campus e agenda do DA em modo somente leitura, 100% compatível com a LGPD.",
        pontos: [
          "Filtro rápido por curso (ADS ou MIND)",
          "Navegação mensal leve e responsiva",
          "Zero exposição de dados pessoais",
        ],
      },
      {
        id: "institucional",
        selo: "Conta SincronIF",
        titulo: "Login ou Cadastro Institucional",
        descricao:
          "Crie sua conta de estudante em segundos ou acesse com Google para desbloquear sua agenda diária, alertas de transporte e painel do seu perfil.",
        pontos: [
          "Entrada por e-mail ou conta Google",
          "Painel ajustado ao seu papel no campus",
          "Suporte completo aos temas Claro, Escuro e Alto Contraste",
        ],
      },
    ],
  },
];

export default LANDING_AGENDA_PAGES;
