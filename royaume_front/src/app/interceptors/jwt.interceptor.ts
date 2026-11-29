import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

import { SessionService } from '../services/session/session.service';

export const jwtInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(SessionService);
  const router = inject(Router);

  const estPublic = req.url.endsWith('/api/auth')
    || (req.method === 'POST' && req.url.endsWith('/api/utilisateurs'));

  if (!session.token || estPublic) {
    return next(req);
  }

  const reqAvecToken = req.clone({
    setHeaders: { Authorization: `Bearer ${session.token}` }
  });

  return next(reqAvecToken).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {          // token expiré ou invalide
        session.effacer();
        router.navigate(['/login']);
      }
      return throwError(() => error);
    })
  );
};