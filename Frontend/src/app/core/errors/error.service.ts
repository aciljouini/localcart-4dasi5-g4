import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { ToastService } from '../toast/toast.service';

/** Message propre à un écran pour un statut HTTP donné, prioritaire sur le message générique. */
export type ErrorMessages = Partial<Record<number, string>>;

const GENERIC: ErrorMessages = {
  400: 'Requête invalide : vérifiez les champs saisis.',
  401: 'Votre session a expiré. Reconnectez-vous.',
  403: "Vous n'avez pas le droit d'effectuer cette action.",
  404: 'Élément introuvable.',
  409: "Action impossible dans l'état actuel.",
  503: 'Service momentanément indisponible. Réessayez dans quelques instants.',
};

/** Traduit une erreur HTTP en message clair, quel que soit le format d'erreur du microservice. */
@Injectable({ providedIn: 'root' })
export class ErrorService {
  private readonly toasts = inject(ToastService);

  notify(error: unknown, custom: ErrorMessages = {}): void {
    this.toasts.error(this.message(error, custom));
  }

  message(error: unknown, custom: ErrorMessages = {}): string {
    if (!(error instanceof HttpErrorResponse)) {
      console.error(error);
      return "Une erreur inattendue s'est produite.";
    }
    const override = custom[error.status];
    if (override) {
      return override;
    }
    if (error.status === 0) {
      return "Impossible de joindre l'API Gateway. Vérifiez qu'elle est démarrée et qu'elle autorise cet appel (CORS).";
    }
    const generic = GENERIC[error.status] ?? `Erreur du serveur (${error.status}). Réessayez plus tard.`;
    const detail = [400, 403, 404, 409].includes(error.status) ? this.serverDetail(error.error) : '';
    return detail ? `${generic} ${detail}` : generic;
  }

  /**
   * Les services n'ont pas tous le même corps d'erreur :
   * - user-service : ProblemDetail { title, detail, errors: string[] }
   * - catalog, delivery, order : { error, message, validationErrors? }
   * - review : { error: <message>, details? }
   * - custom-order : { message, errors? }
   */
  private serverDetail(body: unknown): string {
    if (!body || typeof body !== 'object') {
      return '';
    }
    const b = body as Record<string, unknown>;
    const fields = b['errors'] ?? b['validationErrors'] ?? b['details'];
    if (Array.isArray(fields) && fields.length) {
      return fields.join(' ; ');
    }
    if (fields && typeof fields === 'object' && Object.keys(fields).length) {
      return Object.values(fields).join(' ; ');
    }
    // Corps d'erreur par défaut de Spring ({ error: 'Not Found', path }) : rien d'utile à afficher.
    const text = b['detail'] ?? b['message'] ?? ('path' in b ? '' : b['error']);
    return typeof text === 'string' ? text : '';
  }
}
