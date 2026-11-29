import { Injectable, signal } from '@angular/core';
import { UtilisateurResponse } from '../utilisateur/utilisateur.service';

const CLE_UTILISATEUR = 'utilisateur';
const CLE_TOKEN = 'token';

@Injectable({ providedIn: 'root' })
export class SessionService {

  private readonly _utilisateur = signal<UtilisateurResponse | null>(this.lireUtilisateur());
  readonly utilisateur = this._utilisateur.asReadonly();

  private _token: string = this.lireToken();

  get token(): string {
    return this._token;
  }

  enregistrer(utilisateur: UtilisateurResponse, token: string = this._token): void {
    this._utilisateur.set(utilisateur);
    this._token = token;
    try {
      sessionStorage.setItem(CLE_UTILISATEUR, JSON.stringify(utilisateur));
      if (token) {
        sessionStorage.setItem(CLE_TOKEN, token);
      }
    } catch { /* stockage indisponible */ }
  }

  effacer(): void {
    this._utilisateur.set(null);
    this._token = '';
    try {
      sessionStorage.removeItem(CLE_UTILISATEUR);
      sessionStorage.removeItem(CLE_TOKEN);
    } catch { /* idem */ }
  }

  private lireUtilisateur(): UtilisateurResponse | null {
    try {
      const brut = sessionStorage.getItem(CLE_UTILISATEUR);
      return brut ? JSON.parse(brut) : null;
    } catch {
      return null;
    }
  }

  private lireToken(): string {
    try {
      return sessionStorage.getItem(CLE_TOKEN) ?? '';
    } catch {
      return '';
    }
  }
}