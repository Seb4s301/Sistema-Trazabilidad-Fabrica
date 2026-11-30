import { Injectable } from '@angular/core';
import { CanActivate, CanActivateChild, ActivatedRouteSnapshot, UrlTree, Router } from '@angular/router';
import { Observable, map, take } from 'rxjs';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class AuthGuard implements CanActivate, CanActivateChild {

  constructor(private authService: AuthService, private router: Router) {}

  canActivateChild(route: ActivatedRouteSnapshot): boolean | UrlTree {
    if (!this.authService.tieneToken()) return this.router.createUrlTree(['/login']);
    // La sección es el primer segmento de la ruta (ordenes/nueva → ordenes).
    const seccion = (route.routeConfig?.path || '').split('/')[0];
    if (seccion && !this.authService.puedeVer(seccion)) {
      const inicio = this.authService.rutaInicial();
      return this.router.createUrlTree([inicio === '/' + seccion ? '/login' : inicio]);
    }
    if (['ordenes/nueva', 'ordenes/:numero/editar'].includes(route.routeConfig?.path || '') && !this.authService.puedeCrearOrden()) return this.router.createUrlTree(['/ordenes']);
    return true;
  }

  canActivate(): Observable<boolean | UrlTree> | Promise<boolean | UrlTree> | boolean | UrlTree {
    return this.authService.isAuthenticated$.pipe(
      take(1),
      map(isAuthenticated => {
        if (isAuthenticated && this.authService.tieneToken()) {
          return true;
        }
        return this.router.createUrlTree(['/login']);
      })
    );
  }
}
