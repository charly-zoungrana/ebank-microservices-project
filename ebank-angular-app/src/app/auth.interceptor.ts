import { HttpInterceptorFn } from '@angular/common/http';
import { from, switchMap } from 'rxjs';
import { keycloak } from '../main';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/') || !keycloak.authenticated) return next(request);
  return from(keycloak.updateToken(30)).pipe(switchMap(() => next(request.clone({ setHeaders: { Authorization: `Bearer ${keycloak.token}` } }))));
};
