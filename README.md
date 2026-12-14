# COVID-19 India Dashboard

A Java 17 and Spring Boot web application that reads the COVID19India.org JSON feeds and presents national totals, state summaries, vaccination totals, and daily trends.

> **Data note:** This public dataset is historical and its reported date can be old. The dashboard displays the date provided by the source; it is not a real-time health service and should not be used for medical decisions.

## Technology

- Java 17
- Spring Boot 3.4
- Spring MVC / REST
- React 19
- React-Bootstrap and Bootstrap 5
- Vite
- Maven
- Jackson JSON parsing

## Run locally

Install Java 17 and Maven, then run from the project directory:

```powershell
mvn spring-boot:run
```

Maven builds the React frontend and starts the Spring Boot application. Open [http://localhost:8080](http://localhost:8080).

For frontend development with Vite's hot reload:

```powershell
cd frontend
npm install
npm run dev
```

The Vite server proxies `/api` requests to `http://localhost:8080`, so start the Spring Boot backend in a second terminal. To create a production frontend build directly, run `npm run build` in `frontend`.

Run the tests:

```powershell
mvn test
```

## API

- `GET /api/dashboard` — national totals, source date, and state/UT summaries
- `GET /api/timeseries?state=TT&metric=confirmed&days=30` — daily trend points
- `GET /api/world` — latest global totals from the `OWID_WRL` series in Our World in Data

Supported time-series metrics: `confirmed`, `recovered`, `deceased`, `tested`. The `days` parameter must be between 7 and 365. Use a state code from `/api/dashboard`; `TT` selects India.

## Data feeds

The backend fetches these public JSON feeds (URLs can be overridden in `application.properties`):

- `https://data.covid19india.org/v4/min/data.min.json`
- `https://data.covid19india.org/v4/min/timeseries.min.json`
- `https://covid.ourworldindata.org/data/owid-covid-data.json`

The OWID JSON feed is much larger than the India feeds. Its request is started only when the world-data button is used, parsed as a stream, and cached in memory for 30 minutes.
