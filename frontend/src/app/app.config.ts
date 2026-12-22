import { ApplicationConfig, provideZoneChangeDetection } from '@angular/core';
import { ICON_PROVIDERS } from './ui/icons.module';
import { provideRouter, withInMemoryScrolling, RouteReuseStrategy } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth.store';
import { RouteReuseAlways } from './route-reuse';

export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
...ICON_PROVIDERS,
    provideRouter(routes, withInMemoryScrolling({ scrollPositionRestoration: 'top' })),
    { provide: RouteReuseStrategy, useClass: RouteReuseAlways },
    provideHttpClient(withInterceptors([authInterceptor])),
  ],
};
