# pg-index-health-spring-boot-r2dbc-demo
Reactive demo app for [pg-index-health library](https://github.com/mfvanek/pg-index-health) (Spring Boot, WebFlux and R2DBC).  
It has the same API and migrations as [pg-index-health-spring-boot-demo](../pg-index-health-spring-boot-demo).  
See also [pg-index-health-r2dbc-test-starter](https://github.com/mfvanek/pg-index-health/tree/master/spring-boot-integration/pg-index-health-r2dbc-test-starter) project.

## Good to know
* Queries of the application are executed over R2DBC. JDBC is used only by Liquibase at startup, because it does not support R2DBC.
* Checks of the library are blocking calls. They must not be executed on an event loop thread, so they are moved to `Schedulers.boundedElastic()`.
* Queries are limited by `pgih.r2dbc.app.statement-timeout`. The limit is turned off for generated migrations:
  an interrupted `create index concurrently` leaves an invalid index.

## Endpoints
Use `demouser/testpwd123` in order to access Actuator endpoints.

### Swagger UI
http://localhost:8090/actuator/swagger-ui

### Health
http://localhost:8090/actuator/health

### Info
http://localhost:8090/actuator/info

### Metrics
http://localhost:8090/actuator/prometheus

### Liquibase
http://localhost:8090/actuator/liquibase

### Root endpoint
http://localhost:8080/
