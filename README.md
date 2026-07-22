# ExploreWithMe

A service for publishing events and organizing participation in them: users create and browse
events, subscribe to other users, and request to take part; organizers moderate requests and
curate compilations of events. This README covers the current (stage 2) architecture — a set of
Spring Cloud microservices behind a single Gateway — and how to run and extend it.

## Architecture

```
                                   ┌───────────────────┐
                     clients ───▶  │   gateway-server   │  (port 8080, the only public entry point)
                                   └─────────┬──────────┘
                                             │ routes by path, via Eureka (lb://)
              ┌───────────────┬──────────────┼───────────────┬────────────────┐
              ▼               ▼              ▼               ▼                ▼
        user-service    event-service   request-service  category-service  stats-server
       (users, follows)  (events)      (participation    (categories,     (hit/view
                                         requests)         compilations)    counters)

        every service registers with:  discovery-server (Eureka, port 8761)
        every service pulls its config from: config-server (native profile, port assigned by Eureka)
```

Clients only ever talk to the Gateway on port 8080 — which service ends up handling a request,
and how many other services it calls behind the scenes, is invisible from the outside. The
Postman collections in [postman/](postman/) exercise the Gateway exactly the same way they did
against the old monolith.

### Why these four services

The original `main-service` monolith was split along its natural functional seams:

| Service | Owns | Public routes |
|---|---|---|
| `user-service` | users, follow/unfollow subscriptions | `/users/{id}`, `/users/{id}/subscriptions/**`, `/admin/users/**` |
| `event-service` | events (create/browse/moderate) | `/events/**`, `/admin/events/**`, `/users/{id}/events/**` (except the `.../requests` sub-path) |
| `request-service` | participation requests, including moderating requests for *someone else's* event | `/users/{id}/requests/**`, `/users/{id}/events/{eventId}/requests` |
| `category-service` | categories and curated compilations of events | `/categories/**`, `/admin/categories/**`, `/compilations/**`, `/admin/compilations/**` |

The one non-obvious call is `GET/PATCH /users/{userId}/events/{eventId}/requests` (confirming or
rejecting requests for an event you organize): even though the URL reads like an event-service
endpoint, it's implemented in **request-service**, because participant-limit counting and request
status transitions belong with whoever owns the `Request` rows. request-service asks
event-service (one Feign call) for the event's participant limit and moderation flag instead of
the other way around. The Gateway route for that exact path is registered ahead of the broader
`/users/*/events/**` route so it wins the match (see
[infra/config-server/.../gateway-server/application.yaml](infra/config-server/src/main/resources/configs/gateway-server/application.yaml)).

### Cross-service data

Splitting the database means the old JPA `@ManyToOne`/`@ManyToMany` joins (Event→Category,
Event→User, Request→Event, Request→User, Compilation→Event) became Feign calls. Every one of
them is a **bulk** call (`?ids=1,2,3`) at the call sites that enrich a *list* of results (event
listings, compilation listings), so paging through N events never costs more than a handful of
inter-service calls, regardless of N:

| Caller → Callee | Purpose |
|---|---|
| event-service → user-service | resolve/validate the event's initiator |
| event-service → category-service | resolve/validate the event's category |
| event-service → request-service | `confirmedRequests` counts for event listings |
| event-service → stats-server | `views` counts (unchanged from before the split) |
| request-service → event-service | participant limit / moderation flag / initiator / state, for create & confirm/reject |
| request-service → user-service | existence checks |
| category-service → event-service | hydrate the event list embedded in a compilation |

Each service also exposes a small `/internal/**` API for exactly these calls (e.g.
`GET /internal/users?ids=1,2,3`, `GET /internal/events/{id}`). It is **not** routed by the
Gateway — only reachable service-to-service via Eureka/Feign — so it can't be hit from outside.

## Module map

```
core/
  common/             shared ApiError / exception types / ErrorHandler / PaginationUtil
  user-service/        + user-client/     (users, subscriptions)
  event-service/        + event-client/    (events)
  request-service/      + request-client/  (participation requests)
  category-service/       + category-client/  (categories, compilations)
infra/
  discovery-server/    Eureka registry
  config-server/       centralized config (native profile, configs/{service}/application.yaml)
  gateway-server/       Spring Cloud Gateway, the single public entry point
ewm-stats-service/
  stats-dto/, stats-client/, stats-server/   (event view/hit counters - unchanged from stage 1)
postman/                regression collection, run against the Gateway
```

A `*-client` module is a small library: the DTOs plus the `@FeignClient` interface (and its
fallback) needed to call that service. Each `*-service` module depends on the `*-client` modules
of the *other* services it calls — never its own, the same way `stats-server` doesn't depend on
`stats-client`.

Every service owns its own Postgres database (`user_db`, `event_db`, `request_db`,
`category_db`, plus the pre-existing `stats_db`) — no database is shared between services, and no
foreign key crosses a service boundary.

## Running it

```
mvn -DskipTests package
docker compose up --build
```

This starts `discovery-server` (Eureka UI at http://localhost:8761), `config-server`,
`gateway-server` (the only port a client needs: **8080**), `stats-server`, and the four business
services, each with its own Postgres container. Point the Postman collections in
[postman/](postman/) at `http://localhost:8080`.

## Resilience

Every inter-service Feign call goes through Resilience4j (`spring-cloud-starter-circuitbreaker-resilience4j`,
`spring.cloud.openfeign.circuitbreaker.enabled: true`) with Retry, configured in each service's Config Server entry.
What happens when a dependency is unreachable depends on what the call is for:

- **Enrichment reads degrade instead of failing.** If request-service is down, event listings show
  `confirmedRequests: 0` rather than erroring (this mirrors the assignment's own example). If
  user-service or category-service is down, event listings show a placeholder `"Unavailable"` name
  for the initiator/category instead of failing the whole list. If event-service is down,
  compilations simply show fewer (or no) events rather than 500ing.
- **Writes that need cross-service validation fail cleanly (503), not with a stack trace.** You
  can't validate "does this category exist" or "what's this event's participant limit" if the
  service that owns that data is unreachable, so creating an event/request in that situation
  returns a clear `SERVICE_UNAVAILABLE` `ApiError` instead of a raw 5xx.
- **A genuine 404 is never confused with an outage.** `EventClient`'s single-event lookup uses a
  `FallbackFactory` (not a plain fallback) specifically so "this event doesn't exist" (real 404)
  and "event-service is unreachable" (503) stay distinguishable, even though both are failures
  from Resilience4j's point of view.

To exercise this yourself: bring the stack up, run the Postman collection, then stop services one
at a time (`docker compose stop <service>`) and re-run it. Down to only `event-service` left
standing, `GET /events` and `GET /events/{id}` should still return 200s.
