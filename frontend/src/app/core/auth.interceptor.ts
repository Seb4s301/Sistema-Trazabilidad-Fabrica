import { Injectable } from '@angular/core';
import { HttpInterceptor, HttpRequest, HttpHandler, HttpEvent, HttpErrorResponse } from '@angular/common/http';
import { Observable, catchError, switchMap, throwError } from 'rxjs';
import { API_BASE } from './api.config';
import { AuthService } from './auth.service';

/**
 * Adjunta el access token a las llamadas a la API. A-02: ante un 401 intenta una sola
 * vez renovar la sesión con el refresh token y repite la petición; si no se puede,
 * cierra la sesión local.
 */
@Injectable()
export class AuthInterceptor implements HttpInterceptor {

  constructor(private authService: AuthService) {}

  intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    if (!this.esApi(req.url)) return next.handle(req);
    // login y refresh son públicos: no llevan Authorization ni disparan renovación.
    if (this.esRuta(req.url, '/auth/login') || this.esRuta(req.url, '/auth/refresh')) return next.handle(req);
    // logout ya trae su propio Authorization (capturado antes de limpiar la sesión).
    if (this.esRuta(req.url, '/auth/logout')) return next.handle(req);

    return next.handle(this.firmar(req, this.authService.getToken())).pipe(catchError(err => {
      if (!(err instanceof HttpErrorResponse) || err.status !== 401) return throwError(() => err);
      if (!this.authService.getRefreshToken()) {
        this.authService.cerrarSesionLocal();
        return throwError(() => err);
      }
      return this.authService.refrescar().pipe(
        catchError(e => { this.authService.cerrarSesionLocal(); return throwError(() => e); }),
        switchMap(token => next.handle(this.firmar(req, token)).pipe(catchError(e2 => {
          if (e2 instanceof HttpErrorResponse && e2.status === 401) this.authService.cerrarSesionLocal();
          return throwError(() => e2);
        })))
      );
    }));
  }

  private firmar(req: HttpRequest<any>, token: string | null): HttpRequest<any> {
    return token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  }

  private esApi(url: string): boolean {
    return url === API_BASE || url.startsWith(API_BASE + '/');
  }

  private esRuta(url: string, ruta: string): boolean {
    return url.split('?')[0].endsWith(ruta);
  }
}
