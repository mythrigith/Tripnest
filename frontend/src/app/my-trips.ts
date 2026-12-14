import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TripItinerary } from './trip-itinerary';

interface SavedTrip {
  id: number;
  destinationId: number;
  title: string;
  startDate: string;
  endDate: string;
  budget: number;
}

@Component({
  selector: 'app-my-trips',
  imports: [FormsModule, TripItinerary],
  styleUrl: './my-trips.css',
  template: `
    <section aria-labelledby="trips-heading">
      <div class="trips-header">
  <h2 id="trips-heading">My trips</h2>
  @if (!formOpen()) {
    <button type="button" (click)="startCreate()">New trip</button>
  }
</div>
@if (formOpen()) {
      <form #tripForm="ngForm" (ngSubmit)="saveTrip()" class="trip-form">
  <h3>{{ editingTripId() === null ? 'Create a trip' : 'Edit trip' }}</h3>

  <p>
    <label for="trip-destination">Destination</label><br>
    <select id="trip-destination" name="destinationId"
            required [(ngModel)]="destinationId">
      <option [ngValue]="null">Choose a destination</option>
      @for (destination of destinations(); track destination.id) {
        <option [ngValue]="destination.id">{{ destination.name }}</option>
      }
    </select>
  </p>

  <p>
    <label for="trip-title">Trip title</label><br>
    <input id="trip-title" name="title" required maxlength="150" [(ngModel)]="title">
  </p>

  <p>
    <label for="trip-start">Start date</label><br>
    <input id="trip-start" name="startDate" type="date" required [(ngModel)]="startDate">
  </p>

  <p>
    <label for="trip-end">End date</label><br>
    <input id="trip-end" name="endDate" type="date" required [(ngModel)]="endDate">
  </p>

  <p>
    <label for="trip-budget">Budget (₹)</label><br>
    <input id="trip-budget" name="budget" type="number" min="0" step="0.01"
           required [(ngModel)]="budget">
  </p>

  <button type="submit" [disabled]="tripForm.invalid || saving()">
  {{ saving() ? 'Working…' : 'Save trip' }}
</button>

<button type="button" class="edit-button"
        (click)="cancelEdit()" [disabled]="saving()">
  Cancel
</button>
  @if (saveError()) {
    <p role="alert">{{ saveError() }}</p>
  }

  
</form>
}
    @if (saved()) {
      <p role="status">Trip saved.</p>
    }

      @if (loading()) {
        <p role="status">Loading your trips…</p>
      } @else if (error()) {
        <p role="alert">{{ error() }}</p>
      } @else {
        <ul class="trip-grid" role="list">
  @for (trip of trips(); track trip.id) {
    <li class="trip-card">
      <h3>{{ trip.title }}</h3>
      <p class="trip-dates">{{ trip.startDate }} to {{ trip.endDate }}</p>
      <p class="trip-budget">Budget ₹{{ trip.budget }}</p>

      <div class="trip-actions">
        <button
          type="button"
          (click)="toggleItinerary(trip.id)"
          [attr.aria-expanded]="openItineraryId() === trip.id"
        >
          {{ openItineraryId() === trip.id ? 'Close itinerary' : 'Itinerary' }}
        </button>

        <button type="button" class="edit-button"
                (click)="startEdit(trip)" [disabled]="saving()">
          Edit
        </button>

        <button type="button" class="delete-button"
                (click)="deleteTrip(trip)" [disabled]="saving()">
          Delete
        </button>
      </div>

      @if (openItineraryId() === trip.id) {
        <div class="itinerary-panel">
          <app-trip-itinerary
            [tripId]="trip.id"
            [token]="token()"
            [startDate]="trip.startDate"
            [endDate]="trip.endDate"
          ></app-trip-itinerary>
        </div>
      }
    </li>
  } @empty {
    <li class="empty-trips">You haven’t saved any trips yet.</li>
  }
</ul>
      }
    </section>
  `,
})
export class MyTrips {
  private readonly http = inject(HttpClient);

  readonly token = input.required<string>();
  readonly destinations = input.required<{ id: number; name: string }[]>();
readonly saving = signal(false);
readonly saveError = signal('');
readonly saved = signal(false);
private readonly reloadTrips = signal(0);
readonly editingTripId = signal<number | null>(null);
readonly openItineraryId = signal<number | null>(null);
readonly formOpen = signal(false);

startCreate(): void {
  this.resetForm();
  this.saveError.set('');
  this.saved.set(false);
  this.formOpen.set(true);
}

toggleItinerary(tripId: number): void {
  this.openItineraryId.update((current) => current === tripId ? null : tripId);
}

destinationId: number | null = null;
title = '';
startDate = '';
endDate = '';
budget: number | null = null;
  readonly trips = signal<SavedTrip[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');

  constructor() {
    effect((onCleanup) => {
      const token = this.token();
      this.reloadTrips();

      this.loading.set(true);
      this.error.set('');
      this.trips.set([]);

      const request = this.http.get<SavedTrip[]>('/api/trips', {
        headers: { Authorization: `Bearer ${token}` },
      }).subscribe({
        next: (trips) => {
          this.trips.set(trips);
          this.loading.set(false);
        },
        error: (response) => {
          this.error.set(response.status === 401
            ? 'Your session has expired. Please sign in again.'
            : 'Could not load your trips. Please try again.');
          this.loading.set(false);
        },
      });

      onCleanup(() => request.unsubscribe());
    });
  }
  startEdit(trip: SavedTrip): void {
  this.editingTripId.set(trip.id);
  this.destinationId = trip.destinationId;
  this.title = trip.title;
  this.startDate = trip.startDate;
  this.endDate = trip.endDate;
  this.budget = trip.budget;
  this.saveError.set('');
  this.saved.set(false);
  this.formOpen.set(true);
}

cancelEdit(): void {
  this.resetForm();
  this.saveError.set('');
  this.saved.set(false);
  this.formOpen.set(false);
}

saveTrip(): void {
  this.saveError.set('');
  this.saved.set(false);

  const title = this.title.trim();
  if (!title || this.destinationId === null || this.budget === null
      || !this.startDate || !this.endDate) {
    this.saveError.set('Fill in all the trip details.');
    return;
  }

  if (this.endDate < this.startDate) {
    this.saveError.set('End date must be on or after the start date.');
    return;
  }

  const body = {
    destinationId: this.destinationId,
    title,
    startDate: this.startDate,
    endDate: this.endDate,
    budget: this.budget,
  };
  const options = { headers: { Authorization: `Bearer ${this.token()}` } };
  const tripId = this.editingTripId();
  const request = tripId === null
    ? this.http.post<SavedTrip>('/api/trips', body, options)
    : this.http.put<SavedTrip>(`/api/trips/${tripId}`, body, options);

  this.saving.set(true);
  request.subscribe({
    next: () => {
      this.saving.set(false);
      this.resetForm();
      this.saved.set(true);
      this.reloadTrips.update((count) => count + 1);
    },
    error: (response) => {
      this.saving.set(false);
      this.saveError.set(response.status === 401
        ? 'Your session has expired. Please sign in again.'
        : response.error?.message || 'Could not save the trip. Please try again.');
    },
  });
}

deleteTrip(trip: SavedTrip): void {
  if (!window.confirm(`Delete "${trip.title}" and any activities saved under it?`)) {
    return;
  }

  this.saveError.set('');
  this.saved.set(false);
  this.saving.set(true);

  this.http.delete<void>(`/api/trips/${trip.id}`, {
    headers: { Authorization: `Bearer ${this.token()}` },
  }).subscribe({
    next: () => {
      this.saving.set(false);
      if (this.editingTripId() === trip.id) {
        this.resetForm();
      }
      this.reloadTrips.update((count) => count + 1);
    },
    error: (response) => {
      this.saving.set(false);
      this.saveError.set(response.status === 401
        ? 'Your session has expired. Please sign in again.'
        : 'Could not delete the trip. Please try again.');
    },
  });
}

private resetForm(): void {
  this.editingTripId.set(null);
  this.destinationId = null;
  this.title = '';
  this.startDate = '';
  this.endDate = '';
  this.budget = null;
}
}