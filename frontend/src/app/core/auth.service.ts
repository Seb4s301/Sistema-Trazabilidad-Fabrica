import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, catchError, finalize, map, of, shareReplay, switchMap, tap, throwError, timeout } from 'rxjs';
import { Router } from '@angular/router';
import { environment } from '../../environments/environment';

export interface Usuario {
  id?: string;
  nombre: string;
  correo: string;
  rol: string;
  turno?: string;
  activo?: boolean;
}

export interface AuthResponse {
  token: string;
  /** A-02: token de larga duración para renovar el access token sin pedir la contraseña. */
  refreshToken?: string;
  /** Vida del access token en segundos. */
  expiraEn?: number;
  tipo: string;
  correo: string;
  rol: string;
  nombre: string;
}

export interface AuthRequest {
  correo: string;
  password: string;
}

const CLAVES = ['token', 'refreshToken', 'usuario'] as const;

@Injectable({ providedIn: 'root' })
export class AuthService {

  private apiUrl = `${environment.apiBaseUrl}/auth`;
  private currentUserSubject = new BehaviorSubject<Usuario | null>(this.getUsuario());
  public currentUser$ = this.currentUserSubject.asObservable();

  private isAuthenticatedSubject = new BehaviorSubject<boolean>(this.tieneToken());
  public isAuthenticated$ = this.isAuthenticatedSubject.asObservable();

  /** Refresco en curso compartido: varias peticiones con 401 simultáneo provocan un único /refresh. */
  private refresco$: Observable<string> | null = null;

  constructor(private http: HttpClient, private router: Router) {}

  login(request: AuthRequest, recordar = false): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/login`, request).pipe(
      tap(response => this.guardarSesion(response, recordar ? localStorage : sessionStorage))
    );
  }

  /**
   * A-02: logout real. Primero dispara la revocación en el backend (sube token_version y
   * con ello invalida access y refresh tokens en todos los dispositivos) y después limpia
   * el almacenamiento local. La revocación usa los tokens capturados, de modo que la UI
   * sale al instante aunque la red tarde; si el access token ya venció, se renueva con el
   * refresh token solo para poder revocarlo.
   */
  logout(): void {
    const access = this.getToken();
    const refresh = this.getRefreshToken();
    const revocar$: Observable<string | null> = access && this.vigente(access)
      ? of(access)
      : refresh && this.vigente(refresh)
        ? this.http.post<AuthResponse>(`${this.apiUrl}/refresh`, { refreshToken: refresh }).pipe(map(r => r.token))
        : of(null);
    revocar$.pipe(
      switchMap((token): Observable<unknown> => token
        ? this.http.post<void>(`${this.apiUrl}/logout`, {}, { headers: { Authorization: `Bearer ${token}` } })
        : of(null)),
      timeout(10000),
      catchError(() => of(null))
    ).subscribe();
    this.cerrarSesionLocal();
  }

  /** Limpia la sesión del navegador sin llamar al backend (p. ej. cuando el servidor ya respondió 401). */
  cerrarSesionLocal(): void {
    for (const storage of [localStorage, sessionStorage]) CLAVES.forEach(k => storage.removeItem(k));
    this.refresco$ = null;
    this.currentUserSubject.next(null);
    this.isAuthenticatedSubject.next(false);
    this.router.navigate(['/login']);
  }

  /**
   * A-02: canjea el refresh token por un par nuevo (rotación) y devuelve el access token nuevo.
   * Si el backend lo rechaza (revocado, vencido, usuario inactivo) el observable falla.
   */
  refrescar(): Observable<string> {
    const refreshToken = this.getRefreshToken();
    if (!refreshToken || !this.vigente(refreshToken)) return throwError(() => new Error('Sesión expirada'));
    if (!this.refresco$) {
      const storage = localStorage.getItem('refreshToken') ? localStorage : sessionStorage;
      this.refresco$ = this.http.post<AuthResponse>(`${this.apiUrl}/refresh`, { refreshToken }).pipe(
        tap(response => this.guardarSesion(response, storage)),
        map(response => response.token),
        finalize(() => { this.refresco$ = null; }),
        shareReplay(1)
      );
    }
    return this.refresco$;
  }

  getToken(): string | null {
    return sessionStorage.getItem('token') || localStorage.getItem('token');
  }

  getRefreshToken(): string | null {
    return sessionStorage.getItem('refreshToken') || localStorage.getItem('refreshToken');
  }

  getUsuario(): Usuario | null {
    const u = sessionStorage.getItem('usuario') || localStorage.getItem('usuario');
    try { return u ? JSON.parse(u) : null; } catch { return null; }
  }

  /** Hay sesión si el access token sigue vigente o si aún se puede renovar con el refresh token. */
  tieneToken(): boolean {
    const token = this.getToken();
    const refresh = this.getRefreshToken();
    return (!!token && this.vigente(token)) || (!!refresh && this.vigente(refresh));
  }

  private guardarSesion(response: AuthResponse, storage: Storage): void {
    for (const s of [localStorage, sessionStorage]) CLAVES.forEach(k => s.removeItem(k));
    const usuario: Usuario = {
      nombre: response.nombre,
      correo: response.correo,
      rol: response.rol,
      turno: this.turnoDelToken(response.token)
    };
    storage.setItem('token', response.token);
    if (response.refreshToken) storage.setItem('refreshToken', response.refreshToken);
    storage.setItem('usuario', JSON.stringify(usuario));
    this.currentUserSubject.next(usuario);
    this.isAuthenticatedSubject.next(true);
  }

  private payload(token: string): any {
    return JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0))));
  }

  private vigente(token: string): boolean {
    try { return this.payload(token).exp * 1000 > Date.now(); } catch { return false; }
  }

  private turnoDelToken(token: string): string | undefined {
    try { return this.payload(token).turno; } catch { return undefined; }
  }

  puedeCrearOrden(): boolean {
    return ['gerente', 'supervisora', 'vendedora'].includes(this.getUsuario()?.rol ?? '');
  }

  puedeRegistrarAvance(): boolean {
    return ['gerente', 'supervisora', 'encargado_area'].includes(this.getUsuario()?.rol ?? '');
  }

  puedeAdministrar(): boolean { return ['gerente', 'supervisora'].includes(this.getUsuario()?.rol ?? ''); }

  puedeVerComisiones(): boolean {
    const usuario = this.getUsuario();
    return ['gerente', 'supervisora', 'contabilidad', 'caja_chica'].includes(usuario?.rol ?? '');
  }

  puedeGestionarDespacho(): boolean {
    const usuario = this.getUsuario();
    return ['gerente', 'supervisora', 'conductor'].includes(usuario?.rol ?? '');
  }
}
