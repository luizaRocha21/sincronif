import { useEffect, useState } from "react";
import { AlertCircle, RefreshCw, Search, UserPlus, Users } from "lucide-react";
import { listarUsuarios } from "../services/api.js";
import PaginacaoControles from "./PaginacaoControles.jsx";

const ROTULOS_PAPEL = {
  SUPER_ADMIN: "Super Administrador",
  ADMIN_CURSO: "Admin. de Curso",
  DOCENTE: "Docente",
  REPRESENTANTE_TURMA: "Representante de Turma",
  MEMBRO_DA: "Membro DA",
  ESTUDANTE: "Estudante",
};

function formatarPapel(papel) {
  return ROTULOS_PAPEL[papel] || papel || "Não informado";
}

function obterIniciais(nomeCompleto) {
  if (!nomeCompleto) {
    return "IF";
  }
  const partes = nomeCompleto.trim().split(/\s+/);
  if (partes.length === 1) {
    return partes[0].slice(0, 2).toUpperCase();
  }
  return `${partes[0][0]}${partes[partes.length - 1][0]}`.toUpperCase();
}

/**
 * Listagem paginada de usuários integrada ao endpoint GET /usuarios/findall.
 * Lê data.content e metadados de paginação Spring Data, com layout mobile-first.
 */
export default function ListaUsuarios({ chaveAtualizacao = 0, onNovoUsuario }) {
  const [usuarios, setUsuarios] = useState([]);
  const [paginaAtual, setPaginaAtual] = useState(0);
  const [tamanhoPagina, setTamanhoPagina] = useState(10);
  const [totalPaginas, setTotalPaginas] = useState(0);
  const [totalElementos, setTotalElementos] = useState(0);
  const [termoBusca, setTermoBusca] = useState("");
  const [filtroPapel, setFiltroPapel] = useState("TODOS");
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState("");
  const [gatilhoRecarga, setGatilhoRecarga] = useState(0);

  useEffect(() => {
    let ativo = true;

    async function carregarUsuarios() {
      setCarregando(true);
      setErro("");

      try {
        const data = await listarUsuarios({
          page: paginaAtual,
          size: tamanhoPagina,
          sort: "nomeCompleto,asc",
        });

        if (!ativo) {
          return;
        }

        const lista = Array.isArray(data?.content) ? data.content : [];
        setUsuarios(lista);
        setTotalPaginas(typeof data?.totalPages === "number" ? data.totalPages : 0);
        setTotalElementos(
          typeof data?.totalElements === "number" ? data.totalElements : lista.length
        );
      } catch (error) {
        if (!ativo) {
          return;
        }
        setUsuarios([]);
        setErro(
          error?.message || "Não foi possível carregar a lista de usuários."
        );
      } finally {
        if (ativo) {
          setCarregando(false);
        }
      }
    }

    carregarUsuarios();

    return () => {
      ativo = false;
    };
  }, [paginaAtual, tamanhoPagina, chaveAtualizacao, gatilhoRecarga]);

  function handleMudarBusca(event) {
    setTermoBusca(event.target.value);
  }

  function handleMudarFiltroPapel(event) {
    setFiltroPapel(event.target.value);
  }

  function handleMudarPagina(novaPagina) {
    setPaginaAtual(novaPagina);
  }

  function handleMudarTamanho(novoTamanho) {
    setTamanhoPagina(novoTamanho);
    setPaginaAtual(0);
  }

  function handleAtualizarLista() {
    setGatilhoRecarga((anterior) => anterior + 1);
  }

  function handleAbrirCadastro() {
    if (onNovoUsuario) {
      onNovoUsuario();
    }
  }

  const termoNormalizado = termoBusca.trim().toLowerCase();
  const usuariosFiltrados = usuarios.filter((usuario) => {
    const correspondePapel =
      filtroPapel === "TODOS" || usuario.papelPrincipal === filtroPapel;

    if (!correspondePapel) {
      return false;
    }

    if (!termoNormalizado) {
      return true;
    }

    const alvo = [
      usuario.nomeCompleto,
      usuario.nomeExibicao,
      usuario.login,
      usuario.email,
      formatarPapel(usuario.papelPrincipal),
    ]
      .filter(Boolean)
      .join(" ")
      .toLowerCase();

    return alvo.includes(termoNormalizado);
  });

  return (
    <section
      aria-labelledby="titulo-lista-usuarios"
      className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)]"
    >
      {/* Cabeçalho da listagem e barra de filtros */}
      <div className="flex flex-col gap-4 pb-5 border-b border-[var(--border-subtle)]">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div>
            <h2
              id="titulo-lista-usuarios"
              className="text-lg sm:text-xl font-semibold text-[var(--text-primary)] tracking-tight"
            >
              Usuários cadastrados
            </h2>
            <p className="mt-1 text-sm text-[var(--text-secondary)] tabular-nums">
              {carregando
                ? "Consultando registros no servidor..."
                : `${totalElementos} ${totalElementos === 1 ? "conta registrada" : "contas registradas"} no campus`}
            </p>
          </div>

          <button
            type="button"
            onClick={handleAtualizarLista}
            disabled={carregando}
            className="min-h-[44px] px-3.5 py-2 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] text-sm font-medium text-[var(--text-primary)] inline-flex items-center justify-center gap-2 hover:bg-[var(--bg-surface-hover)] disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer self-start sm:self-auto"
          >
            <RefreshCw
              className={`w-4 h-4 ${carregando ? "animate-spin" : ""}`}
              aria-hidden="true"
            />
            <span>Atualizar</span>
          </button>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-12 gap-3">
          <div className="relative sm:col-span-8">
            <Search
              className="w-4 h-4 text-[var(--text-muted)] absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none"
              aria-hidden="true"
            />
            <input
              type="search"
              value={termoBusca}
              onChange={handleMudarBusca}
              placeholder="Filtrar nesta página por nome, login ou e-mail..."
              aria-label="Filtrar usuários na página atual"
              className="w-full min-h-[44px] rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] pl-10 pr-3.5 py-2 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
            />
          </div>

          <div className="sm:col-span-4">
            <select
              value={filtroPapel}
              onChange={handleMudarFiltroPapel}
              aria-label="Filtrar por papel principal"
              className="w-full min-h-[44px] rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3.5 py-2 text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
            >
              <option value="TODOS">Todos os papéis</option>
              {Object.entries(ROTULOS_PAPEL).map(([valor, rotulo]) => (
                <option key={valor} value={valor}>
                  {rotulo}
                </option>
              ))}
            </select>
          </div>
        </div>
      </div>

      {/* Estado de erro */}
      {erro && !carregando && (
        <div
          role="alert"
          className="mt-5 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3"
        >
          <div className="flex items-start gap-2.5 text-sm text-[var(--text-primary)]">
            <AlertCircle className="w-5 h-5 shrink-0 mt-0.5 text-[var(--color-danger)]" aria-hidden="true" />
            <div>
              <p className="font-semibold text-[var(--text-primary)]">
                Falha ao carregar usuários
              </p>
              <p className="mt-0.5 text-[var(--text-secondary)]">{erro}</p>
            </div>
          </div>

          <button
            type="button"
            onClick={handleAtualizarLista}
            className="min-h-[40px] px-3.5 py-2 rounded-xl border border-[var(--color-danger)] bg-[var(--bg-surface)] text-sm font-medium text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] transition-colors whitespace-nowrap shrink-0 cursor-pointer self-start sm:self-auto"
          >
            Tentar novamente
          </button>
        </div>
      )}

      {/* Estado de carregamento (Skeleton) */}
      {carregando && (
        <div className="mt-5 divide-y divide-[var(--border-subtle)]" aria-busy="true">
          {[0, 1, 2, 3, 4].map((indice) => (
            <div
              key={indice}
              className="py-4 flex items-center justify-between gap-4 animate-pulse"
            >
              <div className="flex items-center gap-3 min-w-0 flex-1">
                <div className="w-10 h-10 rounded-full bg-[var(--bg-surface-muted)] shrink-0" />
                <div className="space-y-2 flex-1 max-w-md">
                  <div className="h-4 w-48 bg-[var(--bg-surface-muted)] rounded" />
                  <div className="h-3 w-64 bg-[var(--bg-surface-muted)] rounded" />
                </div>
              </div>
              <div className="hidden md:block h-3.5 w-28 bg-[var(--bg-surface-muted)] rounded" />
            </div>
          ))}
        </div>
      )}

      {/* Estado vazio */}
      {!carregando && !erro && usuariosFiltrados.length === 0 && (
        <div className="py-12 px-4 text-center">
          <div className="w-12 h-12 rounded-full border border-[var(--border-subtle)] bg-[var(--color-sage-soft)] text-[var(--text-primary)] mx-auto flex items-center justify-center">
            <Users className="w-6 h-6" aria-hidden="true" />
          </div>
          <h3 className="mt-4 text-base font-semibold text-[var(--text-primary)]">
            {usuarios.length === 0
              ? "Nenhum usuário cadastrado"
              : "Nenhum resultado para o filtro aplicado"}
          </h3>
          <p className="mt-1.5 text-sm text-[var(--text-secondary)] max-w-md mx-auto">
            {usuarios.length === 0
              ? "Os usuários cadastrados no SincronIF aparecerão aqui assim que o primeiro registro for salvo."
              : "Limpe a busca ou selecione outro papel para visualizar os usuários desta página."}
          </p>
          {usuarios.length === 0 && onNovoUsuario && (
            <button
              type="button"
              onClick={handleAbrirCadastro}
              className="mt-5 min-h-[44px] px-4 py-2.5 rounded-xl bg-[var(--color-primary)] text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] transition-colors cursor-pointer"
            >
              <UserPlus className="w-4 h-4" aria-hidden="true" />
              <span>Cadastrar primeiro usuário</span>
            </button>
          )}
        </div>
      )}

      {/* Lista responsiva (Mobile-first) */}
      {!carregando && !erro && usuariosFiltrados.length > 0 && (
        <>
          <ul className="mt-2 divide-y divide-[var(--border-subtle)] md:hidden">
            {usuariosFiltrados.map((usuario) => (
              <li key={usuario.id ?? usuario.login} className="py-4 flex items-start gap-3.5">
                <div
                  aria-hidden="true"
                  className="w-10 h-10 rounded-full border border-[var(--border-subtle)] bg-[var(--color-sage-soft)] text-[var(--text-primary)] text-xs font-semibold flex items-center justify-center shrink-0 mt-0.5"
                >
                  {obterIniciais(usuario.nomeCompleto)}
                </div>

                <div className="min-w-0 flex-1">
                  <div className="flex items-baseline justify-between gap-2">
                    <p className="text-sm font-semibold text-[var(--text-primary)] truncate">
                      {usuario.nomeCompleto}
                    </p>
                    <span className="text-xs font-mono text-[var(--text-muted)] tabular-nums shrink-0">
                      #{usuario.id}
                    </span>
                  </div>

                  <p className="mt-0.5 text-xs text-[var(--text-secondary)] truncate">
                    {usuario.email}
                  </p>

                  <div className="mt-1.5 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-[var(--text-muted)]">
                    <span className="font-medium text-[var(--text-secondary)]">
                      {formatarPapel(usuario.papelPrincipal)}
                    </span>
                    <span aria-hidden="true">·</span>
                    <span className="font-mono">{usuario.login}</span>
                    <span aria-hidden="true">·</span>
                    <span
                      className={
                        usuario.ativo === false
                          ? "text-[var(--text-muted)] font-medium"
                          : "text-[var(--color-success)] font-semibold"
                      }
                    >
                      {usuario.ativo === false ? "Inativo" : "Ativo"}
                    </span>
                  </div>
                </div>
              </li>
            ))}
          </ul>

          {/* Tabela estruturada (Desktop md+) */}
          <div className="hidden md:block mt-4 overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-muted)]">
                  <th scope="col" className="py-3 pr-4">
                    Usuário
                  </th>
                  <th scope="col" className="py-3 px-4">
                    Login
                  </th>
                  <th scope="col" className="py-3 px-4">
                    Papel principal
                  </th>
                  <th scope="col" className="py-3 px-4">
                    Contato
                  </th>
                  <th scope="col" className="py-3 pl-4 text-right">
                    Situação
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                {usuariosFiltrados.map((usuario) => (
                  <tr
                    key={usuario.id ?? usuario.login}
                    className="hover:bg-[var(--bg-surface-hover)] transition-colors duration-150"
                  >
                    <td className="py-3.5 pr-4">
                      <div className="flex items-center gap-3 min-w-0">
                        <div
                          aria-hidden="true"
                          className="w-9 h-9 rounded-full border border-[var(--border-subtle)] bg-[var(--color-sage-soft)] text-[var(--text-primary)] text-xs font-semibold flex items-center justify-center shrink-0"
                        >
                          {obterIniciais(usuario.nomeCompleto)}
                        </div>
                        <div className="min-w-0">
                          <p className="font-medium text-[var(--text-primary)] truncate">
                            {usuario.nomeCompleto}
                          </p>
                          <p className="text-xs text-[var(--text-muted)] truncate">
                            {usuario.email}
                          </p>
                        </div>
                      </div>
                    </td>
                    <td className="py-3.5 px-4 font-mono text-xs text-[var(--text-secondary)] whitespace-nowrap">
                      {usuario.login}
                    </td>
                    <td className="py-3.5 px-4 text-[var(--text-secondary)] whitespace-nowrap">
                      {formatarPapel(usuario.papelPrincipal)}
                    </td>
                    <td className="py-3.5 px-4 text-[var(--text-muted)] tabular-nums whitespace-nowrap">
                      {usuario.telefoneWhatsapp || "—"}
                    </td>
                    <td className="py-3.5 pl-4 text-right whitespace-nowrap">
                      <span
                        className={`text-xs font-semibold ${
                          usuario.ativo === false
                            ? "text-[var(--text-muted)]"
                            : "text-[var(--color-success)]"
                        }`}
                      >
                        {usuario.ativo === false ? "Inativo" : "Ativo"}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}

      {/* Paginação */}
      <div className="mt-5">
        <PaginacaoControles
          paginaAtual={paginaAtual}
          totalPaginas={totalPaginas}
          totalElementos={totalElementos}
          tamanhoPagina={tamanhoPagina}
          carregando={carregando}
          onMudarPagina={handleMudarPagina}
          onMudarTamanho={handleMudarTamanho}
        />
      </div>
    </section>
  );
}
