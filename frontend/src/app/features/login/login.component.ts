import { Component, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService, AuthRequest } from '../../core/auth.service';

@Component({
    selector: 'app-login',
    templateUrl: './login.component.html',
    styleUrls: ['./login.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class LoginComponent {

  form: FormGroup;
  loading = false;
  errorMessage = '';
  mostrarPassword = false;
  mostrarAyuda = false;

  constructor(private fb: FormBuilder, private authService: AuthService, private router: Router) {
    this.form = this.fb.group({
      correo: ['', [Validators.required, Validators.email]],
      password: ['', Validators.required],
      recordar: [false]
    });
  }

  togglePassword(): void {
    this.mostrarPassword = !this.mostrarPassword;
  }

  onSubmit(): void {
    if (this.loading) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.loading = true;
    this.errorMessage = '';

    const request: AuthRequest = {
      correo: this.form.value.correo,
      password: this.form.value.password
    };

    this.authService.login(request, !!this.form.value.recordar).subscribe({
      next: () => {
        this.loading = false;
        this.router.navigateByUrl(this.authService.rutaInicial());
      },
      error: (err) => {
        this.loading = false;
        // M-05: tras varios intentos fallidos el backend responde 429 con el tiempo de espera.
        const especifico = err?.status === 429 || (err?.status === 401 && err?.error?.codigo === 'USUARIO_INACTIVO');
        this.errorMessage = especifico
          ? (err.error?.mensaje || 'Demasiados intentos. Espera unos minutos e inténtalo de nuevo.')
          : 'Credenciales inválidas. Verifica tu correo y contraseña.';
      }
    });
  }
}
