import { useEffect } from "react";
import { AlertTriangle, Loader2, Trash2, X } from "lucide-react";

/**
 * Modal padronizado de confirmação de exclusão do SincronIF.
 * Adaptado aos 3 temas (Claro com paleta por curso, Escuro e Alto Contraste)
 * exclusivamente via variáveis CSS semânticas.
 */
export default function ConfirmDeleteModal({
  isOpen,
  title = "Confirmar exclusão",
  message = "Esta ação não poderá ser desfeita. Deseja realmente excluir este item?",
  itemName = "",
  confirmLabel = "Excluir",
  cancelLabel = "Cancelar",
  loading = false,
  onConfirm,
  onCancel,
}) {
  useEffect(() => {
    if (!isOpen) {
      return undefined;
    }

    function handleKeyDown(evento) {
      if (evento.key === "Escape" && !loading && typeof onCancel === "function") {
        onCancel();
      }
    }

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [isOpen, loading, onCancel]);

  if (!isOpen) {
    return null;
  }

  function handleBackdropClick() {
    if (!loading && typeof onCancel === "function") {
      onCancel();
    }
  }

  function handleConfirmClick() {
    if (!loading && typeof onConfirm === "function") {
      onConfirm();
    }
  }

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="confirm-delete-modal-title"
      aria-describedby="confirm-delete-modal-desc"
      onClick={handleBackdropClick}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4 backdrop-blur-[2px]"
    >
      <div
        onClick={(evento) => evento.stopPropagation()}
        className="w-full max-w-md rounded-2xl border border-[var(--border-strong)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-popover)] sm:p-6"
      >
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-start gap-3">
            <span
              aria-hidden="true"
              className="mt-0.5 inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-[var(--color-danger)]"
            >
              <AlertTriangle className="h-5 w-5" />
            </span>
            <div className="min-w-0">
              <h3
                id="confirm-delete-modal-title"
                className="font-[var(--font-display)] text-base font-bold text-[var(--text-primary)]"
              >
                {title}
              </h3>
              <p
                id="confirm-delete-modal-desc"
                className="mt-1 text-sm leading-relaxed text-[var(--text-secondary)]"
              >
                {message}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={handleBackdropClick}
            disabled={loading}
            aria-label="Fechar janela de confirmação"
            className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-transparent text-[var(--text-muted)] transition-colors hover:border-[var(--border-subtle)] hover:bg-[var(--bg-surface-alt)] hover:text-[var(--text-primary)] disabled:cursor-not-allowed disabled:opacity-50"
          >
            <X aria-hidden="true" className="h-4 w-4" />
          </button>
        </div>

        {itemName && (
          <div className="mt-4 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3.5 py-2.5">
            <p className="text-[11px] font-semibold uppercase tracking-wide text-[var(--text-muted)]">
              Item selecionado
            </p>
            <p className="mt-0.5 break-words text-sm font-semibold text-[var(--text-primary)]">
              {itemName}
            </p>
          </div>
        )}

        <div className="mt-5 flex flex-wrap items-center justify-end gap-2.5">
          <button
            type="button"
            onClick={handleBackdropClick}
            disabled={loading}
            className="inline-flex min-h-[42px] items-center justify-center rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface-alt)] px-4 py-2 text-sm font-medium text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-surface-hover)] disabled:cursor-not-allowed disabled:opacity-50"
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            onClick={handleConfirmClick}
            disabled={loading}
            className="inline-flex min-h-[42px] items-center justify-center gap-2 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger)] px-4 py-2 text-sm font-semibold text-white transition-opacity hover:opacity-90 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loading ? (
              <>
                <Loader2 aria-hidden="true" className="h-4 w-4 animate-spin" />
                <span>Excluindo...</span>
              </>
            ) : (
              <>
                <Trash2 aria-hidden="true" className="h-4 w-4" />
                <span>{confirmLabel}</span>
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
