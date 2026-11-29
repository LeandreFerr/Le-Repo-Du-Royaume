import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface UtilisateurResponse {
  id: number;
  pseudo: string;
  email: string;
  online: boolean;
  admin: boolean;
  royaumeId: number | null;
  royaumeNom: string | null;
}

export interface AuthResponse {
  token: string;
  utilisateur: UtilisateurResponse;
}

export interface InscriptionRequest {
  pseudo: string;
  email: string;
  password: string;
}

@Injectable({ providedIn: 'root' })
export class UtilisateurService {

  private apiUrl = '/api/utilisateurs';
  private authUrl = '/api/auth';

  constructor(private http: HttpClient) { }

  login(pseudo: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(this.authUrl, { pseudo, password });
  }

  inscrire(request: InscriptionRequest): Observable<UtilisateurResponse> {
    return this.http.post<UtilisateurResponse>(this.apiUrl, request);
  }

  logout(id: number): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/${id}/logout`, {});
  }

  getUtilisateurById(id: number): Observable<UtilisateurResponse> {
    return this.http.get<UtilisateurResponse>(`${this.apiUrl}/${id}`);
  }
}