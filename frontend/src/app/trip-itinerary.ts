import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';

interface Activity {
  id: number;
  activityDate: string;
  activityTime: string | null;
  title: string;
  notes: string | null;
}

@Component({
  selector: 'app-trip-itinerary',
  imports: [FormsModule],
  template: `
    <section>
      <h3>Itinerary</h3>

      <form #activityForm="ngForm" (ngSubmit)="saveActivity()">
        <p>
          <label for="activity-date">Date</label><br>
          <input id="activity-date" name="date" type="date" required
                 [min]="startDate()" [max]="endDate()" [(ngModel)]="date">
        </p>
        <p>
          <label for="activity-time">Time (optional)</label><br>
          <input id="activity-time" name="time" type="time" [(ngModel)]="time" step="1">
        </p>
        <p>
          <label for="activity-title">Activity</label><br>
          <input id="activity-title" name="title" required maxlength="150"
                 [(ngModel)]="title">
        </p>
        <p>
          <label for="activity-notes">Notes (optional)</label><br>
          <textarea id="activity-notes" name="notes" maxlength="500"
                    [(ngModel)]="notes"></textarea>
        </p>

        <button type="submit" [disabled]="activityForm.invalid || saving()">
  {{ saving() ? 'Working…' : editingId() === null ? 'Add activity' : 'Save changes' }}
</button>

@if (editingId() !== null) {
  <button type="button" (click)="cancelEdit()" [disabled]="saving()">
    Cancel edit
  </button>
}
      </form>

      @if (saveError()) {
        <p role="alert">{{ saveError() }}</p>
      }

      @if (loading()) {
        <p role="status">Loading activities…</p>
      } @else if (loadError()) {
        <p role="alert">{{ loadError() }}</p>
      } @else {
        @for (day of days(); track day.date) {
          <h4>{{ day.date }}</h4>
          <ul>
            @for (activity of day.activities; track activity.id) {
              <li>
                @if (activity.activityTime) {
                  {{ activity.activityTime.slice(0, 5) }} ·
                }
                <strong>{{ activity.title }}</strong>
                @if (activity.notes) {
                  <p>{{ activity.notes }}</p>
                }
                  <button type="button" (click)="startEdit(activity)" [disabled]="saving()">
  Edit
</button>
<button type="button" (click)="deleteActivity(activity)" [disabled]="saving()">
  Delete
</button>
              </li>
            }
          </ul>
        } @empty {
          <p>No activities yet.</p>
        }
      }
    </section>
  `,
})
export class TripItinerary {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  private readonly activities = signal<Activity[]>([]);
  private readonly reload = signal(0);

  readonly tripId = input.required<number>();
  readonly token = input.required<string>();
  readonly startDate = input.required<string>();
  readonly endDate = input.required<string>();

  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly loadError = signal('');
  readonly saveError = signal('');
  readonly editingId = signal<number | null>(null);

  date = '';
  time = '';
  title = '';
  notes = '';

  readonly days = computed(() => {
    const grouped = new Map<string, Activity[]>();

    for (const activity of this.activities()) {
      const day = grouped.get(activity.activityDate) ?? [];
      day.push(activity);
      grouped.set(activity.activityDate, day);
    }

    return Array.from(grouped, ([date, activities]) => ({ date, activities }));
  });

  constructor() {
    effect((onCleanup) => {
      this.reload();
      this.loading.set(true);
      this.loadError.set('');

      const request = this.http.get<Activity[]>(this.url(), this.options()).subscribe({
        next: (activities) => {
          this.activities.set(activities);
          this.loading.set(false);
        },
        error: (response: HttpErrorResponse) => {
          this.loadError.set(response.status === 401
            ? 'Your session has expired. Please sign in again.'
            : 'Could not load the itinerary.');
          this.loading.set(false);
        },
      });

      onCleanup(() => request.unsubscribe());
    });
  }

  startEdit(activity: Activity): void {
  this.editingId.set(activity.id);
  this.date = activity.activityDate;
  this.time = activity.activityTime ?? '';
  this.title = activity.title;
  this.notes = activity.notes ?? '';
  this.saveError.set('');
}

cancelEdit(): void {
  this.resetForm();
  this.saveError.set('');
}

saveActivity(): void {
  this.saveError.set('');

  const title = this.title.trim();
  if (!title || !this.date || this.date < this.startDate() || this.date > this.endDate()) {
    this.saveError.set('Enter an activity title and a date within the trip.');
    return;
  }

  const body = {
    activityDate: this.date,
    activityTime: this.time || null,
    title,
    notes: this.notes.trim() || null,
  };

  const id = this.editingId();
  const request = id === null
    ? this.http.post<Activity>(this.url(), body, this.options())
    : this.http.put<Activity>(`${this.url()}/${id}`, body, this.options());

  this.saving.set(true);
  request.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
    next: () => {
      this.resetForm();
      this.saving.set(false);
      this.reload.update((count) => count + 1);
    },
    error: (response: HttpErrorResponse) => {
      this.showSaveError(response, 'Could not save the activity.');
    },
  });
}

deleteActivity(activity: Activity): void {
  if (!window.confirm(`Delete "${activity.title}" from this itinerary?`)) {
    return;
  }

  this.saveError.set('');
  this.saving.set(true);

  this.http.delete<void>(`${this.url()}/${activity.id}`, this.options())
    .pipe(takeUntilDestroyed(this.destroyRef))
    .subscribe({
      next: () => {
        if (this.editingId() === activity.id) {
          this.resetForm();
        }
        this.saving.set(false);
        this.reload.update((count) => count + 1);
      },
      error: (response: HttpErrorResponse) => {
        this.showSaveError(response, 'Could not delete the activity.');
      },
    });
}

private resetForm(): void {
  this.editingId.set(null);
  this.date = '';
  this.time = '';
  this.title = '';
  this.notes = '';
}

private showSaveError(response: HttpErrorResponse, fallback: string): void {
  this.saveError.set(response.status === 401
    ? 'Your session has expired. Please sign in again.'
    : response.error?.message || fallback);
  this.saving.set(false);
}

  private url(): string {
    return `/api/trips/${this.tripId()}/itinerary`;
  }

  private options() {
    return { headers: { Authorization: `Bearer ${this.token()}` } };
  }
}