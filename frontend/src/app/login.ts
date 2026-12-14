import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

interface LoginResponse {
  accessToken: string;
}

@Component({
  selector: 'app-login',
  imports: [FormsModule],
  template: `
    <section aria-labelledby="login-heading">
      <h2 id="login-heading">Sign in to TripNest</h2>

      <form #loginForm="ngForm" (ngSubmit)="signIn()">
        <p>
          <label for="login-email">Email</label><br>
          <input id="login-email" name="email" type="email"
                 autocomplete="username" required email [(ngModel)]="email">
        </p>

        <p>
          <label for="login-password">Password</label><br>
          <input id="login-password" name="password" type="password"
                 autocomplete="current-password" required [(ngModel)]="password">
        </p>

        <button type="submit" [disabled]="loginForm.invalid || busy()">
          {{ busy() ? 'Signing in…' : 'Sign in' }}
        </button>
      </form>

      @if (error()) {
        <p role="alert">{{ error() }}</p>
      }

      @if (signedIn()) {
        <p role="status">Signed in successfully.</p>
      }
    </section>
  `,
})
export class Login {
  private readonly http = inject(HttpClient);
  readonly tokenChanged = output<string | null>();

  email = '';
  password = '';

  readonly busy = signal(false);
  readonly error = signal('');
  readonly signedIn = signal(false);

  signIn(): void {
    this.busy.set(true);
    this.error.set('');
    this.signedIn.set(false);
    sessionStorage.removeItem('tripnest.accessToken');
    this.tokenChanged.emit(null);

    this.http.post<LoginResponse>('/api/auth/login', {
      email: this.email.trim(),
      password: this.password,
    }).subscribe({
      next: ({ accessToken }) => {
        sessionStorage.setItem('tripnest.accessToken', accessToken);
        this.tokenChanged.emit(accessToken);
        this.password = '';
        this.signedIn.set(true);
        this.busy.set(false);
      },
      error: (response: HttpErrorResponse) => {
        this.error.set(response.status === 401
          ? 'Invalid email or password.'
          : 'Could not sign in. Please try again.');
        this.busy.set(false);
      },
    });
  }
}