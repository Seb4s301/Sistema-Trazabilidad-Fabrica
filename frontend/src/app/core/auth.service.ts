import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { BehaviorSubject, Observable, catchError, finalize, map, of, shareReplay, tap, timeout } from 'rxjs';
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

/** Claves que versiones anteriores guardaban en el navegador; se borran al arrancar. */
const CLAVES_LEGADAS = ['token', 'refreshToken', 'usuario'];

/**
 * M-06: ningún token se guarda en localStorage/sessionStorage.
 * - Access token (1 h): solo en memoria de esta pestaña.
 * - Refresh token: cookie HttpOnly; Secure; SameSite=Strict que pone el backend y que
 *   JavaScript no puede leer. Al recargar la página, {@link restaurarSesion} la canjea
 *   por un access token nuevo.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {

  private apiUrl = `${environment.apiBaseUrl}/auth`;
  private token: string | null = null;

  private currentUserSubject = new BehaviorSubject<Usuario | null>(null);
  public currentUser$ = this.currentUserSubject.asObservable();

  private isAuthenticatedSubject = new BehaviorSubject<boolean>(false);
  public isAuthenticated$ = this.isAuthenticatedSubject.asObservable();

  /** Refresco en curso compartido: varios 401 simultáneos provocan un único /refresh. */
  private refresco$: Observable<string> | null = null;

  /** Cabecera anti-CSRF que el backend exige en refresh/logout (fuerza preflight CORS). */
  private readonly ajax = new HttpHeaders({ 'X-Requested-With': 'XMLHttpRequest' });

  constructor(private http: HttpClient, private router: Router) {
    for (const storage of [localStorage, sessionStorage]) CLAVES_LEGADAS.forEach(k => storage.removeItem(k));
  }

  login(request: AuthRequest, recordar = false): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/login`, { ...request, recordar }, { withCredentials: true }).pipe(
      tap(response => this.guardarSesion(response))
    );
  }

  /**
   * Se ejecuta al iniciar la app: si el navegador tiene la cookie de refresh vigente,
   * recupera la sesión sin pedir la contraseña. Nunca falla (devuelve false si no hay sesión).
   */
  restaurarSesion(): Observable<boolean> {
    return this.refrescar().pipe(map(() => true), timeout(10000), catchError(() => of(false)));
  }

  /**
   * A-02 / M-06: logout real. Primero dispara la revocación en el backend (sube token_version,
   * invalidando access y refresh tokens en todos los dispositivos, y borra la cookie) y después
   * limpia la sesión local. Si el access token ya venció, el backend revoca usando la cookie.
   */
  logout(): void {
    const token = this.token;
    const headers = token ? this.ajax.set('Authorization', `Bearer ${token}`) : this.ajax;
    this.http.post<void>(`${this.apiUrl}/logout`, {}, { headers, withCredentials: true })
      .pipe(timeout(10000), catchError(() => of(null)))
      .subscribe();
    this.cerrarSesionLocal();
  }

  /** Limpia la sesión en memoria sin llamar al backend (p. ej. cuando el servidor ya respondió 401). */
  cerrarSesionLocal(): void {
    this.token = null;
    this.refresco$ = null;
    this.currentUserSubject.next(null);
    this.isAuthenticatedSubject.next(false);
    this.router.navigate(['/login']);
  }

  /**
   * Canjea la cookie de refresh por un access token nuevo (el backend rota la cookie).
   * Si el backend la rechaza (revocada, vencida, usuario inactivo) el observable falla.
   */
  refrescar(): Observable<string> {
    if (!this.refresco$) {
      this.refresco$ = this.http.post<AuthResponse>(`${this.apiUrl}/refresh`, {}, { headers: this.ajax, withCredentials: true }).pipe(
        tap(response => this.guardarSesion(response)),
        map(response => response.token),
        finalize(() => { this.refresco$ = null; }),
        shareReplay(1)
      );
    }
    return this.refresco$;
  }

  getToken(): string | null {
    return this.token;
  }

  getUsuario(): Usuario | null {
    return this.currentUserSubject.value;
  }

  /** Hay sesión si existe un access token en memoria (si venció, el interceptor lo renueva). */
  tieneToken(): boolean {
    return !!this.token;
  }

  private guardarSesion(response: AuthResponse): void {
    this.token = response.token;
    this.currentUserSubject.next({
      nombre: response.nombre,
      correo: response.correo,
      rol: response.rol,
      turno: this.turnoDelToken(response.token)
    });
    this.isAuthenticatedSubject.next(true);
  }

  private turnoDelToken(token: string): string | undefined {
    try {
      return JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0)))).turno;
    } catch { return undefined; }
  }

  /**
   * Qué secciones ve cada rol (misma matriz que SecurityConfig en el backend).
   * El orden define la página de inicio: la primera sección permitida.
   */
  static readonly ACCESO: Record<string, string[]> = {
    resumen: ['gerente', 'supervisora'],
    ordenes: ['gerente', 'supervisora', 'vendedora', 'encargado_area', 'contabilidad', 'caja_chica'],
    produccion: ['gerente', 'supervisora', 'encargado_area', 'vendedora', 'contabilidad', 'caja_chica'],
    cabeceras: ['gerente', 'supervisora', 'encargado_area', 'contabilidad', 'caja_chica'],
    comisiones: ['gerente', 'supervisora', 'contabilidad', 'caja_chica'],
    despacho: ['gerente', 'supervisora', 'conductor', 'vendedora', 'contabilidad', 'caja_chica'],
    administracion: ['gerente', 'supervisora']
  };

  puedeVer(seccion: string): boolean {
    return (AuthService.ACCESO[seccion] ?? []).includes(this.getUsuario()?.rol ?? '');
  }

  /** Primera sección que el rol puede ver (p. ej. el conductor entra directo a Despacho). */
  rutaInicial(): string {
    const seccion = Object.keys(AuthService.ACCESO).find(s => this.puedeVer(s));
    return seccion ? '/' + seccion : '/login';
  }

  puedeCrearOrden(): boolean {
    return ['gerente', 'supervisora', 'vendedora'].includes(this.getUsuario()?.rol ?? '');
  }

  puedeRegistrarAvance(): boolean {
    return ['gerente', 'supervisora', 'encargado_area'].includes(this.getUsuario()?.rol ?? '');
  }

  /** Tablero de cabeceras: quien asigna, quien verifica y quien paga (mismo criterio que el backend). */
  puedeVerCabeceras(): boolean {
    return ['gerente', 'supervisora', 'encargado_area', 'contabilidad', 'caja_chica'].includes(this.getUsuario()?.rol ?? '');
  }
  puedeAsignarCabeceras(): boolean { return ['gerente', 'supervisora', 'encargado_area'].includes(this.getUsuario()?.rol ?? ''); }
  puedeVerificarCabeceras(): boolean { return ['gerente', 'supervisora'].includes(this.getUsuario()?.rol ?? ''); }

  puedeAdministrar(): boolean { return ['gerente', 'supervisora'].includes(this.getUsuario()?.rol ?? ''); }

  puedeVerComisiones(): boolean {
    const usuario = this.getUsuario();
    return ['gerente', 'supervisora', 'contabilidad', 'caja_chica'].includes(usuario?.rol ?? '');
  }

  puedeGestionarDespacho(): boolean {
    const usuario = this.getUsuario();
    return ['gerente', 'supervisora', 'conductor'].includes(usuario?.rol ?? '');
  }

  /** M-01: la guía de remisión solo la descargan gerencia y despacho (mismo criterio que el backend). */
  puedeVerGuiaRemision(): boolean {
    return this.puedeGestionarDespacho();
  }
}
