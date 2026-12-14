# TripNest

TripNest is a full-stack travel planner. Browse destinations, check current weather,
save trips with dates and a budget, and organize activities into a day-wise itinerary.

## Features

- Browse destinations and view current weather from Open-Meteo.
- Register and sign in using JWT authentication. Passwords are hashed with BCrypt.
- Create, view, edit, and delete your own trips.
- Add, edit, and remove itinerary activities within the trip’s dates.
- Use the Angular interface on desktop or mobile.

## Tech stack

| Layer | Technology |
|---|---|
| Frontend | Angular 22, TypeScript, CSS |
| Backend | Java 21, Spring Boot, Spring Security, Maven |
| Database | MySQL 8.4 |
| Weather | Open-Meteo |
| Testing and tooling | JUnit, Mockito, Docker Compose, GitHub Actions |

## Run locally on Windows

You’ll need Git, Docker Desktop with Docker Compose, and Node.js 26 with npm.

### 1. Clone the repository

Open PowerShell:

```powershell
git clone https://github.com/mythrigith/Tripnest.git
Set-Location Tripnest
```

If you already have the repository, open its root folder instead.

### 2. Generate local credentials

Run this from the repository root. It creates `.env` only if the file is missing.
Keep `.env` private. Git ignores it.

```powershell
if (-not (Test-Path '.env')) {
    function New-TripNestSecret {
        $bytes = New-Object byte[] 32
        $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
        try {
            $rng.GetBytes($bytes)
            [Convert]::ToBase64String($bytes)
        } finally {
            $rng.Dispose()
        }
    }

    @(
        "DB_PASSWORD=$(New-TripNestSecret)"
        "DB_ROOT_PASSWORD=$(New-TripNestSecret)"
        "JWT_SECRET=$(New-TripNestSecret)"
    ) | Set-Content -Path '.env' -Encoding ascii
}
```

### 3. Start MySQL and Spring Boot

Start Docker Desktop, then run from the repository root:

```powershell
docker compose up -d --build
docker compose ps
```

On first startup, MySQL runs `tripnest_setup.sql` and adds Jaipur, Kochi, and
Panaji. After the backend starts, open
[the destinations API](http://localhost:8080/api/destinations) to verify the seed data.

### 4. Start Angular

Open a second terminal at the repository root:

```powershell
Set-Location frontend
npm ci
npm start -- --proxy-config src/proxy.conf.json
```

Open [TripNest](http://localhost:4200). Register an account to create trips and
manage itinerary activities.

### Stop the app

Press `Ctrl+C` in the Angular terminal. From the repository root, run:

```powershell
docker compose down
```

The MySQL volume retains saved accounts, trips, and activities between runs.

## Tests and CI

To run the controller unit tests locally, use Java 21 and run these commands
from the repository root. These tests use Mockito in place of MySQL.

```powershell
Set-Location backend
.\mvnw.cmd "-Dtest=TripControllerTest,ItineraryControllerTest" test
```

The [TripNest CI workflow](.github/workflows/ci.yml) starts a fresh MySQL
database, runs the full Maven test suite, and builds Angular on pushes and
pull requests.

## Photo credits

The destination cards display resized previews cropped to fit the card layout.

| Image | Credit and source | License |
|---|---|---|
| Jaipur | [Amber Fort by Ajitabh Kar](https://commons.wikimedia.org/wiki/File:View_Of_Amber_Fort_at_jaipur.jpg) | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) |
| Kochi | [Chinese fishing nets by Sanjib Chaudhary](https://commons.wikimedia.org/wiki/File:Chinese_fishing_nets_in_Fort_Kochi.jpg) | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| Panaji | [Streets of Fontainhas by I.Mahesh](https://commons.wikimedia.org/wiki/File:Streets_of_Fontainhas,_Panaji_%2804%29.jpg) | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| Fallback landscape | [Western Ghats hills by Ramjchandran](https://commons.wikimedia.org/wiki/File:Western_ghats_hills.jpg) | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |