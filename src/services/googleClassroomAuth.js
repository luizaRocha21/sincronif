const GOOGLE_CLIENT_ID = (import.meta.env.VITE_GOOGLE_CLIENT_ID || "").trim();
const GOOGLE_GSI_SCRIPT_URL = "https://accounts.google.com/gsi/client";
const GOOGLE_GSI_SCRIPT_ID = "sincronif-google-gsi-script";

const GOOGLE_CLASSROOM_SCOPES = [
  "https://www.googleapis.com/auth/classroom.courses.readonly",
  "https://www.googleapis.com/auth/classroom.coursework.me.readonly",
  "https://www.googleapis.com/auth/classroom.courseworkmaterials.readonly",
].join(" ");

function criarErroCancelado() {
  const erro = new Error("");
  erro.cancelado = true;
  return erro;
}

function carregarScriptGoogleGsi() {
  return new Promise((resolve, reject) => {
    if (typeof window === "undefined" || typeof document === "undefined") {
      reject(new Error("Não foi possível iniciar a conexão com o Google neste dispositivo."));
      return;
    }

    if (window.google?.accounts?.oauth2?.initTokenClient) {
      resolve(window.google);
      return;
    }

    const scriptExistente = document.getElementById(GOOGLE_GSI_SCRIPT_ID);

    function tratarSucesso() {
      if (window.google?.accounts?.oauth2?.initTokenClient) {
        resolve(window.google);
      } else {
        reject(new Error("Não foi possível carregar a janela de conexão do Google."));
      }
    }

    function tratarFalha() {
      reject(new Error("Não foi possível carregar a janela de conexão do Google."));
    }

    if (scriptExistente) {
      scriptExistente.addEventListener("load", tratarSucesso, { once: true });
      scriptExistente.addEventListener("error", tratarFalha, { once: true });
      return;
    }

    const script = document.createElement("script");
    script.id = GOOGLE_GSI_SCRIPT_ID;
    script.src = GOOGLE_GSI_SCRIPT_URL;
    script.async = true;
    script.defer = true;
    script.addEventListener("load", tratarSucesso, { once: true });
    script.addEventListener("error", tratarFalha, { once: true });
    document.head.appendChild(script);
  });
}

/**
 * Solicita autorização de leitura ao Google Classroom via Google Identity Services
 * e retorna o access_token concedido. Caso o usuário feche o popup ou cancele,
 * rejeita silenciosamente com erro.cancelado = true.
 */
export async function solicitarTokenGoogleClassroom() {
  if (!GOOGLE_CLIENT_ID) {
    throw new Error("A sincronização com o Google Classroom está temporariamente indisponível.");
  }

  const google = await carregarScriptGoogleGsi();

  return new Promise((resolve, reject) => {
    let finalizado = false;

    function concluirSucesso(token) {
      if (finalizado) {
        return;
      }
      finalizado = true;
      resolve(token);
    }

    function concluirErro(erro) {
      if (finalizado) {
        return;
      }
      finalizado = true;
      reject(erro);
    }

    try {
      const tokenClient = google.accounts.oauth2.initTokenClient({
        client_id: GOOGLE_CLIENT_ID,
        scope: GOOGLE_CLASSROOM_SCOPES,
        callback: (resposta) => {
          if (resposta?.access_token) {
            concluirSucesso(resposta.access_token);
            return;
          }

          if (
            !resposta ||
            resposta.error === "access_denied" ||
            resposta.error === "popup_closed" ||
            resposta.error === "interaction_required"
          ) {
            concluirErro(criarErroCancelado());
            return;
          }

          concluirErro(
            new Error("Não foi possível concluir a conexão com o Google Classroom.")
          );
        },
        error_callback: (erroPopup) => {
          if (
            erroPopup?.type === "popup_closed" ||
            erroPopup?.type === "popup_failed_to_open"
          ) {
            concluirErro(criarErroCancelado());
            return;
          }
          concluirErro(criarErroCancelado());
        },
      });

      tokenClient.requestAccessToken({ prompt: "consent" });
    } catch {
      concluirErro(
        new Error("Não foi possível abrir a janela de conexão do Google Classroom.")
      );
    }
  });
}

export default solicitarTokenGoogleClassroom;
