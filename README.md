# julnow-booking-service
JulNow booking microservice: booking, notification

Port 8083, database `julnow_booking` (Postgres on localhost:5433, see julnow-infra).

## Modules

- `booking`: request, approve, cancel, status flow
- `notification`: in-app notifications for tenants and owners

## Folders

Same layout as auth-service, one sub folder per module:

```
com.julnow.booking
├── controller/
├── service/service/       interfaces
├── service/serviceImpl/
├── mapper/<module>/       SQL in resources/mybatis/<module>/XxxMapper.xml
├── model/<module>/
├── model/dto/request/<module>/<feature>/
├── model/dto/response/<module>/<feature>/
├── client/                calls to other services
├── common/
└── config/
```

## Run

Start the database first (`docker compose up -d postgres` in julnow-infra), then:

```powershell
$env:INTERNAL_API_SECRET = "<your-secret>"
.\gradlew.bat bootRun
```

Checks:

- Health: http://localhost:8083/actuator/health shows `UP`
- Swagger: http://localhost:8083/swagger-ui/index.html

## Settings (optional in dev, except `INTERNAL_API_SECRET`)

| Variable | Default |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `5433` |
| `DB_USERNAME` | `julnow` |
| `DB_PASSWORD` | `julnow_dev_password` |
| `LISTING_SERVICE_URL` | `http://localhost:8082` |
| `INTERNAL_API_SECRET` | none, **required**. At least 32 bytes, the same text as in auth-service and listing-service. Never commit it. |

## Database changes

`V1__init.sql` is only a placeholder. Add tables as `V2__...sql` and later. Never edit a migration after it is merged.
