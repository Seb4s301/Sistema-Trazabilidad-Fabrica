import { NgModule, inject, provideAppInitializer } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { BrowserAnimationsModule } from '@angular/platform-browser/animations';
import { HTTP_INTERCEPTORS, provideHttpClient, withInterceptorsFromDi, withXhr } from '@angular/common/http';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { AppRoutingModule } from './app-routing.module';
import { AppComponent } from './app.component';
import { AuthInterceptor } from './core/auth.interceptor';

/* Layouts */
import { LayoutComponent } from './layouts/layout.component';
import { SidebarComponent } from './layouts/sidebar/sidebar.component';
import { HeaderComponent } from './layouts/header/header.component';
import { FooterComponent } from './layouts/footer/footer.component';

/* Features */
import { LoginComponent } from './features/login/login.component';

/* Core */
import { AuthService } from './core/auth.service';

@NgModule({ declarations: [
        AppComponent,
        LayoutComponent,
        SidebarComponent,
        HeaderComponent,
        FooterComponent,
        LoginComponent
    ],
    bootstrap: [AppComponent], imports: [BrowserModule,
        BrowserAnimationsModule,
        FormsModule,
        ReactiveFormsModule,
        AppRoutingModule], providers: [
        AuthService,
        // M-06: antes de enrutar, recupera la sesión desde la cookie HttpOnly (el token vive solo en memoria).
        provideAppInitializer(() => inject(AuthService).restaurarSesion()),
        { provide: HTTP_INTERCEPTORS, useClass: AuthInterceptor, multi: true },
        provideHttpClient(withXhr(), withInterceptorsFromDi())
    ] })
export class AppModule { }
