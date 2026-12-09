/**
 * Service Worker do SincronIF (IFBA Campus Irecê).
 * - Mantém cache offline do shell da aplicação e da grade diária de aulas
 *   (estratégia Network-First com fallback para cache offline).
 * - Processa eventos Web Push com alertas de confirmação/cutoff do SincronIF.
 * - Nunca armazena em cache rotas de autenticação (/auth/*) ou mutações (POST/PUT/DELETE).
 */

const CACHE_SHELL = "sincronif-shell-v1";
const CACHE_GRADE_DIA = "sincronif-grade-dia-v2";
const CACHES_ATIVOS = [CACHE_SHELL, CACHE_GRADE_DIA];

const RECURSOS_SHELL = ["/", "/index.html", "/manifest.json", "/icon.svg"];

const ROTAS_SENSIVEIS = [
  "/auth/",
  "/alertas-deslocamento",
  "/sessoes-aula",
  "/estudantes",
];

const ROTAS_GRADE_DIARIA = [
  "/faixas-horario/findall",
  "/ofertas-disciplina/findall",
  "/disciplinas/findall",
  "/cursos/findall",
];

function ehRotaSensivel(urlString) {
  try {
    const parsed = new URL(urlString);
    return ROTAS_SENSIVEIS.some((rota) =>
      rota.endsWith("/")
        ? parsed.pathname.startsWith(rota)
        : parsed.pathname === rota || parsed.pathname.startsWith(`${rota}/`)
    );
  } catch {
    return true;
  }
}

function ehRotaGradeDiaria(urlString) {
  if (ehRotaSensivel(urlString)) {
    return false;
  }
  try {
    const parsed = new URL(urlString);
    return ROTAS_GRADE_DIARIA.some((rota) => parsed.pathname.endsWith(rota));
  } catch {
    return false;
  }
}

function respostaPermiteCache(resposta) {
  if (!resposta || !resposta.ok) {
    return false;
  }
  const cacheControl = (resposta.headers.get("Cache-Control") || "").toLowerCase();
  if (cacheControl.includes("no-store") || cacheControl.includes("private")) {
    return false;
  }
  return true;
}

function sanitizarDestinoNotificacao(urlBruta) {
  if (typeof urlBruta !== "string" || !urlBruta.trim()) {
    return "/";
  }
  const limpa = urlBruta.trim();
  if (limpa.startsWith("/") && !limpa.startsWith("//")) {
    return limpa;
  }
  return "/";
}

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(CACHE_SHELL)
      .then((cache) => cache.addAll(RECURSOS_SHELL))
      .catch(() => undefined)
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((nomes) =>
        Promise.all(
          nomes
            .filter((nome) => !CACHES_ATIVOS.includes(nome))
            .map((nome) => caches.delete(nome))
        )
      )
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  const { request } = event;
  if (request.method !== "GET" || ehRotaSensivel(request.url)) {
    return;
  }

  // 1. Rotas da grade do dia: Network-First com fallback para cache offline
  if (ehRotaGradeDiaria(request.url)) {
    event.respondWith(
      fetch(request)
        .then((resposta) => {
          if (respostaPermiteCache(resposta)) {
            const copia = resposta.clone();
            caches
              .open(CACHE_GRADE_DIA)
              .then((cache) => cache.put(request, copia))
              .catch(() => undefined);
          }
          return resposta;
        })
        .catch(() =>
          caches.open(CACHE_GRADE_DIA).then((cache) =>
            cache.match(request).then((emCache) => {
              if (emCache) {
                return emCache;
              }
              return new Response(
                JSON.stringify({
                  content: [],
                  offline: true,
                  message: "Sem conexão com a internet e sem grade em cache para esta consulta.",
                }),
                {
                  status: 503,
                  headers: { "Content-Type": "application/json; charset=utf-8" },
                }
              );
            })
          )
        )
    );
    return;
  }

  // 2. Navegação SPA (mesma origem): Network-First com fallback para /index.html em cache
  const mesmaOrigem = request.url.startsWith(self.location.origin);
  if (mesmaOrigem && request.mode === "navigate") {
    event.respondWith(
      fetch(request)
        .then((resposta) => {
          if (respostaPermiteCache(resposta)) {
            const copia = resposta.clone();
            caches
              .open(CACHE_SHELL)
              .then((cache) => cache.put("/index.html", copia))
              .catch(() => undefined);
          }
          return resposta;
        })
        .catch(() =>
          caches
            .open(CACHE_SHELL)
            .then((cache) => cache.match("/index.html") || cache.match("/"))
        )
    );
  }
});

self.addEventListener("push", (event) => {
  let dados = {
    titulo: "SincronIF — Atualização do cronograma",
    mensagem: "Há uma atualização importante na grade de aulas de hoje.",
    tag: "sincronif-alerta",
    url: "/",
    sessao_aula_id: null,
  };

  if (event.data) {
    try {
      const json = event.data.json();
      dados = {
        titulo:
          typeof json.titulo === "string" && json.titulo.trim()
            ? json.titulo.trim()
            : dados.titulo,
        mensagem:
          typeof json.mensagem === "string" && json.mensagem.trim()
            ? json.mensagem.trim()
            : dados.mensagem,
        tag:
          typeof json.tag === "string" && json.tag.trim()
            ? json.tag.trim()
            : dados.tag,
        url: sanitizarDestinoNotificacao(json.url),
        sessao_aula_id: json.sessao_aula_id ?? null,
      };
    } catch {
      const texto = event.data.text();
      if (texto && texto.trim()) {
        dados.mensagem = texto.trim();
      }
    }
  }

  const opcoesNotificacao = {
    body: dados.mensagem,
    icon: "/icon.svg",
    badge: "/icon.svg",
    tag: dados.tag,
    renotify: true,
    data: {
      url: dados.url,
      sessaoAulaId: dados.sessao_aula_id,
    },
  };

  event.waitUntil(
    self.registration.showNotification(dados.titulo, opcoesNotificacao)
  );
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const destino = sanitizarDestinoNotificacao(event.notification?.data?.url);

  event.waitUntil(
    self.clients
      .matchAll({ type: "window", includeUncontrolled: true })
      .then((janelas) => {
        for (const janela of janelas) {
          if (janela.url.startsWith(self.location.origin) && "focus" in janela) {
            return janela.focus();
          }
        }
        if (self.clients.openWindow) {
          return self.clients.openWindow(destino);
        }
        return undefined;
      })
  );
});

self.addEventListener("message", (event) => {
  if (event.data?.type === "SKIP_WAITING") {
    self.skipWaiting();
  } else if (event.data?.type === "LIMPAR_CACHE_GRADE") {
    event.waitUntil(caches.delete(CACHE_GRADE_DIA));
  }
});
