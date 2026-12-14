import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-register',
  imports: [FormsModule],
  template: `
    <details>
      <summary>Create an account</summary>

      <form #registerForm="ngForm" (ngSubmit)="register()">
        <p>
          <label for="register-name">Full name</label><br>
          <input id="register-name" name="fullName" autocomplete="name"
                 required maxlength="100" [(ngModel)]="fullName">
        </p>

        <p>
          <label for="register-email">Email</label><br>
          <input id="register-email" name="email" type="email"
                 autocomplete="email" required email [(ngModel)]="email">
        </p>

        <p>
          <label for="register-password">Password</label><br>
          <input id="register-password" name="password" type="password"
                 autocomplete="new-password" required minlength="8"
                 [(ngModel)]="password">
        </p>

        <button type="submit" [disabled]="registerForm.invalid || busy()">
          {{ busy() ? 'Creating account…' : 'Register' }}
        </button>
      </form>

      @if (error()) {
        <p role="alert">{{ error() }}</p>
      }

      @if (success()) {
        <p role="status">Account created. You can now sign in above.</p>
      }
    </details>
  `,
})
export class Register {
  private readonly http = inject(HttpClient);

  fullName = '';
  email = '';
  password = '';

  readonly busy = signal(false);
  readonly error = signal('');
  readonly success = signal(false);

  register(): void {
    this.busy.set(true);
    this.error.set('');
    this.success.set(false);

    this.http.post('/api/auth/register', {
      fullName: this.fullName.trim(),
      email: this.email.trim(),
      password: this.password,
    }).subscribe({
      next: () => {
        this.password = '';
        this.success.set(true);
        this.busy.set(false);
      },
      error: (response: HttpErrorResponse) => {
        this.error.set(response.error?.message ?? 'Could not create the account. Try again.');
        this.busy.set(false);
      },
    });
  }
}