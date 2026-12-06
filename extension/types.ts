export type TipoMaterialClassroom =
  | "AVISO"
  | "ATIVIDADE"
  | "MATERIAL_APOIO"
  | "PLANO_ENSINO"
  | "EMENTA"
  | "SLIDE"
  | "LISTA_EXERCICIO";

export interface ItemExtensaoClassroomDto {
  external_activity_id: string;
  tipo_material: TipoMaterialClassroom;
  titulo: string;
  conteudo_extraido: string;
  resumo_ia?: string | null;
  url_original?: string | null;
  storage_bucket_path?: string | null;
  data_publicacao_origem?: string | null;
  data_entrega_limite?: string | null;
}

export interface SyncClassroomExtensaoRequestDto {
  oferta_disciplina_id?: number | null;
  classroom_course_id?: string | null;
  itens: ItemExtensaoClassroomDto[];
}

export interface SyncClassroomResponseDto {
  oferta_disciplina_id: number | null;
  classroom_course_id: string | null;
  canal_sincronizacao: string;
  total_itens_recebidos: number;
  total_materiais_novos: number;
  total_materiais_deduplicados: number;
  total_materiais_atualizados: number;
  total_embeddings_indexados: number;
  total_embeddings_reaproveitados: number;
  total_embeddings_pendentes: number;
  avisos?: string[];
}

export interface ClassroomTurmaDetectada {
  classroom_course_id: string;
  nome: string;
  secao?: string;
  url?: string;
}

export interface ClassroomDomSnapshot {
  url_pagina: string;
  turma_atual: ClassroomTurmaDetectada | null;
  turmas_visiveis: ClassroomTurmaDetectada[];
  itens: ItemExtensaoClassroomDto[];
}

export interface OfertaResumoDto {
  id: number;
  disciplinaNome?: string;
  disciplina_nome?: string;
  codigoDiarioSuap?: string;
  codigo_diario_suap?: string;
  classroomCourseId?: string;
  classroom_course_id?: string;
}

export interface SessaoUsuarioExtensao {
  token: string;
  usuarioId: number | null;
  login: string;
  nomeCompleto: string;
  papelPrincipal: string;
}

export type MensagemExtensao =
  | { tipo: "INSPECIONAR_CLASSROOM" }
  | {
      tipo: "SINCRONIZAR_CLASSROOM";
      apiUrl: string;
      token: string;
      ofertaDisciplinaId: number | null;
      classroomCourseIdOverride?: string | null;
    };

export interface RespostaInspecaoClassroom {
  ok: boolean;
  snapshot?: ClassroomDomSnapshot;
  erro?: string;
}

export interface RespostaSincronizacaoClassroom {
  ok: boolean;
  status?: number;
  resultado?: SyncClassroomResponseDto;
  snapshot?: ClassroomDomSnapshot;
  erro?: string;
  fields?: Record<string, string>;
}

declare global {
  interface ChromeStorageArea {
    get(
      keys?: string | string[] | Record<string, unknown> | null
    ): Promise<Record<string, unknown>>;
    set(items: Record<string, unknown>): Promise<void>;
    remove(keys: string | string[]): Promise<void>;
  }

  interface ChromeTab {
    id?: number;
    url?: string;
    title?: string;
  }

  interface ChromeMessageSender {
    id?: string;
    url?: string;
    tab?: ChromeTab;
  }

  interface ChromeRuntimeNamespace {
    lastError?: { message?: string };
    onMessage: {
      addListener(
        callback: (
          message: unknown,
          sender: ChromeMessageSender,
          sendResponse: (response?: unknown) => void
        ) => boolean | void
      ): void;
    };
  }

  interface ChromeTabsNamespace {
    query(queryInfo: {
      active?: boolean;
      currentWindow?: boolean;
    }): Promise<ChromeTab[]>;
    sendMessage<T = unknown>(tabId: number, message: unknown): Promise<T>;
  }

  interface ChromeApi {
    runtime: ChromeRuntimeNamespace;
    tabs: ChromeTabsNamespace;
    storage: {
      local: ChromeStorageArea;
      session?: ChromeStorageArea;
    };
  }

  const chrome: ChromeApi;
}
