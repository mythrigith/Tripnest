import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Login } from './login';
import { Register } from './register';
import { MyTrips } from './my-trips';

interface Destination {
  id: number;
  name: string;
  country: string;
  description: string;
}
interface CurrentWeather {
  temperature_2m: number | null;
  relative_humidity_2m: number | null;
}

type WeatherState =
  | { status: 'loading' }
  | { status: 'ready'; data: CurrentWeather }
  | { status: 'error' };
@Component({
  selector: 'app-root',
  imports: [Login, Register, MyTrips],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  private readonly http = inject(HttpClient);

  readonly destinations = signal<Destination[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly weatherByDestination = signal<Partial<Record<number, WeatherState>>>({});
  readonly accessToken = signal<string | null>(
  sessionStorage.getItem('tripnest.accessToken')
);

  constructor() {
    this.http.get<Destination[]>('/api/destinations').subscribe({
      next: (destinations) => {
        this.destinations.set(destinations);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Could not load destinations. Please try again.');
        this.loading.set(false);
      },
    });
  }
  loadWeather(destinationId: number): void {
  this.weatherByDestination.update((weather) => ({
    ...weather,
    [destinationId]: { status: 'loading' },
  }));

  this.http.get<CurrentWeather>(`/api/destinations/${destinationId}/weather`)
    .subscribe({
      next: (data) => {
        this.weatherByDestination.update((weather) => ({
          ...weather,
          [destinationId]: { status: 'ready', data },
        }));
      },
      error: () => {
        this.weatherByDestination.update((weather) => ({
          ...weather,
          [destinationId]: { status: 'error' },
        }));
      },
    });
}
destinationPhoto(destination: Destination): string {
  const photos: Record<string, string> = {
    'jaipur|india': 'jaipur.jpg',
    'kochi|india': 'kochi.jpg',
    'panaji|india': 'panaji.jpg',
  };

  const key = `${destination.name.trim()}|${destination.country.trim()}`.toLowerCase();
  return `/images/destinations/${photos[key] ?? 'fallback.jpg'}`;
}
}