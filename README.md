# SoundVault

Self-hosted music library and playlist manager. Tracks, podcast episodes, playlists and
listening habits - metadata only, no streaming, no audio files.

DBI course project at HTL Leonding, assignment **JPA.05 - JPA Project**.
Milestone `Production day`, due 2026-12-30.

**Quick links:** [Getting started](#getting-started) ·
[Requirement coverage](#requirement-coverage) · [JPA decisions](#jpa-decisions) ·
[Problems we hit](#problems-we-hit) · [Demo script](#demo-script-5-minutes)

## Features

- **Catalogue** - artists, albums, genres and two kinds of audio items (tracks and podcast
  episodes) in one JOINED inheritance hierarchy
- **Playlists** - create, rename, add items, remove items and reorder; entries are an
  ordered detail table with a composite key `(playlist_id, position)`
- **Listening history** - record sessions per user and device, mark favorites
- **Analytics** - three complex queries: never-played items in a time range (outer join),
  top artists by listening time (`HAVING` + paging), playlist overview (aggregates)
- **REST API** with DTOs, Bean Validation and domain errors mapped to 400 / 404 / 409,
  documented via OpenAPI (`/q/openapi`, Swagger UI at `/q/swagger-ui` in dev)
- **Versioned schema** - Flyway migration `V1`, Hibernate only validates; demo data is a
  separate repeatable migration loaded in `dev` and `test` only
- **Angular client** - live catalogue and playlist views, profile selection and favorite toggling
  via the REST API (see [Client](#client))

## Team

| Name | GitHub | Main contributions |
| --- | --- | --- |
| Victor Ehrenmueller-Jensen | [@VAZVictor](https://github.com/VAZVictor) | data model and ER diagram (#3), entities (#5, #6), Angular client (#13), CI pipeline (#7), generated unit tests (#21) |
| Elena Mayer | [@EleMayer](https://github.com/EleMayer) | service and repository architecture (#9), complex JPA queries and their tests/docs (#10) |
| Annika Neuhauser | [@A-Neuhauser](https://github.com/A-Neuhauser) | inheritance and composite key (#8), REST API (#14), seed data (#15), test coverage (#11) |
| Paul Stolz | [@paulstolzz](https://github.com/paulstolzz) | docker-compose (#2), Flyway schema migration (#4), final documentation and demo (#12) |

Source: issue assignees and merged pull requests on GitHub.

## Stack

| Layer | Technology |
| --- | --- |
| Backend | Quarkus 3.40.1, Java 25, Maven Wrapper |
| Persistence | `quarkus-hibernate-orm` (Jakarta Persistence), `quarkus-flyway` |
| REST / DTO | `quarkus-rest`, `quarkus-rest-jackson`, Java records |
| Validation / Docs / CDI | `quarkus-hibernate-validator`, `quarkus-smallrye-openapi`, `quarkus-arc` |
| Database | PostgreSQL 16 (docker compose locally, Dev Services in tests) |
| Backend tests | `quarkus-junit`, REST Assured, Mockito |
| Frontend | Angular 22.3 (standalone components, signals), TypeScript 6.0 |
| Frontend tests | Vitest + jsdom via `@angular/build:unit-test` |
| CI | GitHub Actions: `./mvnw verify`, `npm run build`, `npm test` |

The original plan was Spring Boot - see [P4](#p4---docs-described-a-different-stack).

## Architecture

```mermaid
flowchart TB
    client["Angular client<br/>frontend/"]
    subgraph backend["Quarkus backend"]
        api["at.htl.api<br/>JAX-RS resources, DomainExceptionMapper"]
        model["at.htl.model<br/>request / response records (DTOs)"]
        service["at.htl.workloads.*<br/>services = use cases, @Transactional"]
        repo["at.htl.workloads.*<br/>repositories, EntityManager encapsulated"]
        entity["at.htl.workloads.*<br/>JPA entities + mappers"]
        error["at.htl.error<br/>NotFound / Duplicate / InvalidRequest / Conflict"]
    end
    flyway["Flyway<br/>db/migration, db/testdata"]
    db[("PostgreSQL 16<br/>schema soundvault")]

    client -- "HTTP / JSON" --> api
    api --> model
    api --> service
    service --> repo
    service --> error
    repo --> entity
    entity -- "Hibernate ORM (validate)" --> db
    flyway -- "migrate at start" --> db
```

Each domain area (`artist`, `album`, `audioItem`, `genre`, `user`, `device`, `favorite`,
`listeningSession`, `playlist`) is one package under `at.htl.workloads` holding entity,
repository interface + implementation, service interface + implementation and mapper.

Rules:

- Resources only call services. No `EntityManager` and no repository in `at.htl.api`.
- Entities never leave the service layer; the API speaks DTO records only.
- The transaction boundary is the service method (`@Transactional`), never the resource.
- Domain errors are exceptions from `at.htl.error`, mapped centrally by
  `DomainExceptionMapper`: not found -> 404, invalid / duplicate -> 400, conflict -> 409.

## Data model

13 entities, schema `soundvault`, created by
[`V1__init_schema.sql`](src/main/resources/db/migration/V1__init_schema.sql).

```mermaid
erDiagram
    APP_USER ||--o{ PLAYLIST : owns
    APP_USER ||--o{ FAVORITE : marks
    APP_USER ||--o{ DEVICE : registers
    APP_USER ||--o{ LISTENING_SESSION : performs
    ARTIST ||--o{ ALBUM : releases
    ARTIST ||--o{ AUDIO_ITEM : performs
    ALBUM |o--o{ TRACK : contains
    AUDIO_ITEM ||--o| TRACK : "JOINED subtype"
    AUDIO_ITEM ||--o| PODCAST_EPISODE : "JOINED subtype"
    AUDIO_ITEM ||--o{ AUDIO_ITEM_GENRE : tagged
    GENRE ||--o{ AUDIO_ITEM_GENRE : tags
    AUDIO_ITEM ||--o{ PLAYLIST_ENTRY : referenced_by
    AUDIO_ITEM ||--o{ LISTENING_SESSION : played_in
    AUDIO_ITEM ||--o{ FAVORITE : favorited_as
    DEVICE ||--o{ LISTENING_SESSION : used_for
    PLAYLIST ||--o{ PLAYLIST_ENTRY : contains

    PLAYLIST_ENTRY {
        bigint playlist_id PK,FK
        int position PK
        bigint audio_item_id FK
        timestamp added_at
    }
    AUDIO_ITEM {
        bigint id PK
        varchar title
        int duration_seconds
        bigint artist_id FK
    }
    LISTENING_SESSION {
        bigint id PK
        timestamp started_at
        int listened_seconds
        bigint user_id FK
        bigint device_id FK
        bigint audio_item_id FK
    }
```

| Entity | Table | Purpose |
| --- | --- | --- |
| `Artist` | `artist` | performer or podcast host |
| `Album` | `album` | release grouping tracks |
| `Genre` | `genre` | unique name, e.g. Pop, Austropop |
| `AudioItem` (abstract) | `audio_item` | root of everything playable |
| `Track` | `track` | music piece, PK = FK to `audio_item` |
| `PodcastEpisode` | `podcast_episode` | podcast episode, PK = FK to `audio_item` |
| `AudioItemGenre` | `audio_item_genre` | link entity for the many-to-many AudioItem <-> Genre |
| `User` | `app_user` | listener (`user` is reserved in PostgreSQL) |
| `Device` | `device` | playback device, enum `DeviceType` as string |
| `Favorite` | `favorite` | user likes an audio item, unique per pair |
| `ListeningSession` | `listening_session` | playback event: user, device, item, start, duration |
| `Playlist` | `playlist` | master of an ordered list |
| `PlaylistEntry` | `playlist_entry` | detail row with composite key |

### The three required special mappings

- **Master/detail - `Playlist` -> `PlaylistEntry`.**
  `@OneToMany(mappedBy = "playlist", cascade = ALL, orphanRemoval = true)` with
  `@OrderBy("id.position")`. A dedicated entity instead of `@ManyToMany`, because order,
  `addedAt` and the same track twice must be representable. One transaction creates the
  playlist and all its entries.
- **Composite key - `PlaylistEntryId(playlistId, position)`.** `@Embeddable`,
  `Serializable`, `equals`/`hashCode` over both fields. `PlaylistEntry` uses `@EmbeddedId`
  and `@MapsId("playlistId")` so `playlist_id` is both foreign key and part of the
  primary key. In the database the key is `(playlist_id, position)` - playlist first, so the
  PK index also serves "all entries of a playlist ordered by position".
- **Inheritance - `AudioItem` -> `Track` / `PodcastEpisode`, `JOINED`.** Shared columns
  in `audio_item`, subtype columns in their own tables with PK = FK and
  `ON DELETE CASCADE`. Chosen over `SINGLE_TABLE` so subtype columns such as
  `podcast_episode.show_name` can stay `NOT NULL`; the price is a join for polymorphic
  queries.

## JPA decisions

| Topic | Decision | Why |
| --- | --- | --- |
| Fetching | every `@ManyToOne` is `LAZY`; collections are lazy by default | nothing is loaded by accident; read paths load what they need with `join fetch` (e.g. `PlaylistRepositoryImpl`, `AudioItemRepositoryImpl`) |
| Cascade | `ALL` only from an aggregate root to parts it owns: `Playlist` -> entries, `User` -> playlists/devices/favorites, `AudioItem` -> genre links | parts have no life of their own; catalogue data (artist, album, genre, audio item) is never cascaded |
| Orphan removal | on the same collections | removing an entry from `playlist.getEntries()` deletes the row - this is how remove/reorder work |
| Delete rules in the DB | `CASCADE` for owned rows, `SET NULL` for `track.album_id`, `RESTRICT` for items still used in sessions/playlists/favorites | the schema enforces the same rules as the services, even for SQL run outside the app |
| `equals` / `hashCode` | only on the embeddable key `PlaylistEntryId`; entities keep `Object` identity | a key class must compare by value; for entities with generated ids, identity equality inside one persistence context is correct and avoids the "hashCode changes after persist" trap in `HashSet`s |
| Queries | typed JPQL with constructor expressions (`select new ...DTO(...)`), `join fetch` for entity graphs, no Criteria and no named queries | see [Query strategy](#query-strategy-and-trade-offs) |
| Transactions | `@Transactional` on service methods only | one use case = one transaction; updates rely on dirty checking (e.g. `PlaylistServiceImpl.updatePlaylist` changes a managed entity, no `merge`) |
| Schema | Flyway owns the schema, Hibernate runs with `validate` | versioned, reviewable DDL; startup fails fast if mapping and schema drift apart |

## Getting started

Requires **JDK 25**, Docker and Node.js 22.22+/24.15+ (for Angular 22).

```bash
# 1. database - PostgreSQL 16 via docker compose (healthcheck + named volume)
cp .env.example .env          # set DB_PORT if 5432 is already taken
docker compose up -d --wait postgres

# 2. backend - Flyway creates schema soundvault and loads the demo data
./mvnw quarkus:dev            # Windows: mvnw.cmd quarkus:dev
                              # Swagger UI: http://localhost:8080/q/swagger-ui

# 3. frontend
cd frontend && npm ci && npm start   # http://localhost:4200/
```

Reset the database completely: `docker compose down -v`.

### Demo data

[`db/testdata/R__demo_data.sql`](src/main/resources/db/testdata/R__demo_data.sql) is a
repeatable Flyway migration, loaded in `dev` and `test` only. It truncates and refills all
tables, so every run starts from the same state. There is no login; users are picked by id.

| What | Content |
| --- | --- |
| Users | `1` elena (2 devices, playlist "Morgenroutine"), `2` victor (1 device, playlist "Fokus"), `3` annika (empty playlist "Leer", no devices) |
| Artists | Bilderbuch, Wanda, Daft Punk, Lena Hofer (podcast host), Leere Band (no items) |
| Audio items | 7 tracks (one without album: "One More Time"), 2 podcast episodes |
| Sessions | 7, between 2026-11-01 and 2026-11-05 |
| Edge cases built in | never-played item ("Joins verstehen"), empty playlist, same item twice in "Fokus", artist without items |

## Configuration

`src/main/resources/application.properties`:

| Property | Value | Note |
| --- | --- | --- |
| `quarkus.datasource.*` (dev, prod) | from `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Quarkus and docker compose both read `.env` |
| `quarkus.hibernate-orm.schema-management.strategy` | `validate` | Hibernate never changes the schema |
| `quarkus.flyway.migrate-at-start` | `true` | migrations run on startup |
| `quarkus.flyway.locations` | `db/migration` (prod), plus `db/testdata` in `dev`, `test` | no demo data in prod |
| `quarkus.hibernate-orm.database.default-schema` | `soundvault` | own schema instead of `public` |
| `quarkus.hibernate-orm.physical-naming-strategy` | `CamelCaseToUnderscoresNamingStrategy` | `ListeningSession` -> `listening_session` |
| `quarkus.hibernate-orm.log.sql` | `true` | SQL in the log, used in the demo |
| `quarkus.http.cors.origins` | `*` | lets the client on port 4200 call the API |

The `test` profile has no URL: Quarkus Dev Services starts a throwaway PostgreSQL container.

## REST API

Base path `/api`. Full contract: `curl localhost:8080/q/openapi?format=yaml`.

| Area | Endpoints |
| --- | --- |
| Artists | `GET /artists`, `POST /artists`, `GET /artists/top?minSeconds=&page=&size=` |
| Albums | `GET /albums`, `POST /albums` |
| Genres | `GET /genres`, `POST /genres` |
| Audio items | `GET /audio-items`, `GET /audio-items/{id}`, `GET /audio-items/unused?from=&to=` |
| Tracks | `GET /tracks`, `GET /tracks/{id}`, `POST /tracks`, `PUT /tracks/{id}`, `DELETE /tracks/{id}` |
| Podcast episodes | `GET /podcast-episodes`, `POST /podcast-episodes` |
| Users | `GET /users`, `POST /users`, `GET`/`POST /users/{id}/devices`, `GET`/`POST /users/{id}/favorites`, `DELETE /users/{id}/favorites/{audioItemId}`, `GET /users/{id}/listening-sessions` |
| Listening sessions | `POST /listening-sessions` |
| Playlists | `GET /playlists`, `POST /playlists`, `GET /playlists/{id}`, `GET /playlists/{id}/overview`, `PUT /playlists/{id}`, `DELETE /playlists/{id}`, `POST /playlists/{id}/entries`, `DELETE /playlists/{id}/entries/{position}`, `PUT /playlists/{id}/order` |

Insert/update/delete is deliberately not offered for every entity: dependent data
(entries, devices, favorites, sessions) is created through its aggregate's use case.

## Use cases and queries

| Use case | Flow | Endpoint |
| --- | --- | --- |
| "What have I never listened to?" | pick a range, list items without a session in it | `GET /audio-items/unused` |
| "Build a playlist" | create with items - one commit writes master and details | `POST /playlists` |
| "Rework a playlist" | rename, add, remove, reorder - updates on managed entities | `PUT /playlists/{id}`, `.../entries`, `.../order` |
| "Top artists" | threshold and page, ranked by aggregated listening time | `GET /artists/top` |
| "Listen and like" | record a session, toggle a favorite | `POST /listening-sessions`, `/users/{id}/favorites` |

### 1. Unused audio items per time range

`AudioItemRepository.findUnused`

```sql
select new UnusedAudioItemDTO(a.id, a.title, ar.name, a.durationSeconds, count(pe.addedAt))
from AudioItem a join a.artist ar
left join ListeningSession s
    on s.audioItem = a and s.startedAt >= :from and s.startedAt < :to
left join PlaylistEntry pe on pe.audioItem = a
where s.id is null
group by a.id, a.title, ar.name, a.durationSeconds
```

- The range condition sits in the `ON` clause. In `WHERE` it would turn the outer join
  back into an inner join and drop every item that was never played.
- `count(pe.addedAt)` counts only non-null rows, so an item without entries shows `0`.
- `to` is inclusive for the user; the service queries half-open (`< to + 1 day`).
- Queried on the root `AudioItem`, so tracks and podcast episodes appear together.

### 2. Most popular artists

`ArtistRepository.findTopArtists`

```sql
select new ArtistListeningDTO(ar.id, ar.name, sum(s.listenedSeconds), count(s.id))
from ListeningSession s join s.audioItem a join a.artist ar
group by ar.id, ar.name
having sum(s.listenedSeconds) >= :minSeconds
order by sum(s.listenedSeconds) desc, ar.name
```

- Paging via `setFirstResult`/`setMaxResults`; the secondary sort on the name keeps pages
  stable when totals are equal.
- `page >= 0`, `1 <= size <= 100`, `minSeconds >= 0`, otherwise `400`.

### 3. Playlist overview

`PlaylistRepository.getOverview(s)`

```sql
select new PlaylistOverviewDTO(p.id, p.name, u.username, count(a.id),
                               coalesce(sum(a.durationSeconds), 0L), max(e.addedAt))
from Playlist p join p.user u
left join p.entries e left join e.audioItem a
group by p.id, p.name, u.username
```

- Outer joins keep empty playlists (`0`, `0`, `null`).
- One statement, one round trip, no lazy loading.

### Query strategy and trade-offs

- **Typed JPQL with constructor expressions.** Read-only results with only the needed
  columns. The DTO constructor must match the selected types (`sum` of `Integer` is
  `Long`); a mismatch fails only at runtime, which the query tests cover.
- **No named queries.** Each query is used once; keeping it next to the code that sets its
  parameters is more readable than startup validation is worth here.
- **No Criteria API.** Nothing is assembled dynamically except an optional user filter.
- **Aggregation in the database**, not in Java streams - otherwise paging breaks and whole
  tables are loaded.
- **Entity joins with `ON`** instead of extra `@OneToMany` collections on `AudioItem`
  that nobody needs and that could be loaded by accident.

## Tests

```bash
./mvnw test                      # 88 backend tests, PostgreSQL via Dev Services (Docker)
cd frontend && npm test -- --watch=false
```

| Test class | Kind | What it proves |
| --- | --- | --- |
| `EntityMappingTest`, `RelationshipMappingTest`, `EntityRelationshipTest` | reflection, no DB | entities, ids, JOINED on the root, composite key, every agreed relation is mapped lazily, no direct `@ManyToMany` |
| `EntityAccessorTest`, `ArtistTest`, `AudioItemTest`, `PlaylistEntryTest`, `PlaylistEntryIdTest` | unit | accessors, genre link replacement, `equals`/`hashCode` of the key |
| `ArtistServiceImplTest` | unit, Mockito | validation and persistence logic of a service without a DB |
| `SchemaMigrationTest` | `@QuarkusTest`, JDBC | Flyway applied V1 + demo data, check/unique constraints, cascade and restrict delete rules, indexes |
| `PlaylistReorderTest` | `@QuarkusTest` | reorder/remove on the composite key - regression test for [P7](#p7---reordering-collides-with-the-old-entries-in-the-persistence-context) |
| `UnusedAudioItemsQueryTest`, `TopArtistsQueryTest`, `PlaylistOverviewQueryTest`, `SoundVaultRepositoryTest` | `@QuarkusTest` | the three complex queries incl. edge cases (outer join, `HAVING` threshold, empty playlist, paging) |
| `SoundVaultResourceTest` | `@QuarkusTest`, REST Assured | HTTP status codes, validation errors, 404 |
| `PlaylistServiceTest` | `@QuarkusTest` | service wiring smoke test |

Tests that change data run in `@TestTransaction` (or a JDBC transaction) and roll back.

## Client

Angular 22, standalone components, signals, new control flow (`@if`, `@for`).
Components: `App` (shell, view state, computed filters), `Sidebar`, `PageHeading`
(search), `OverviewPage` (stat cards, recent tracks, playlists), `TrackList`,
`PlaylistCollection`.

The client loads users (`GET /api/users`), tracks (`GET /api/tracks`), playlists
(`GET /api/playlists?userId=...`) and favorites (`GET /api/users/{id}/favorites`). Switching
profiles reloads profile-specific data. Track rows add or remove favorites through
`POST /api/users/{id}/favorites` and `DELETE /api/users/{id}/favorites/{audioItemId}`.
Loading and API errors are shown in the interface; playlist display is read-only.

## Requirement coverage

| Requirement | State | Issues | Files | Endpoints | Tests |
| --- | --- | --- | --- | --- | --- |
| Group of 3-4, own topic | done | - | this README | - | - |
| At least 10 entities | done (13) | #3, #5, #6 | `workloads/*/*.java` | - | `EntityMappingTest` |
| Master/detail relation | done | #6, #8 | `Playlist`, `PlaylistEntry` | `/playlists/{id}/entries` | `RelationshipMappingTest`, `PlaylistReorderTest` |
| Composite key | done | #8 | `PlaylistEntryId`, `PlaylistEntry` | `/playlists/{id}/entries/{position}` | `PlaylistEntryIdTest`, `SchemaMigrationTest` |
| Inheritance relation | done | #8 | `AudioItem`, `Track`, `PodcastEpisode` | `/tracks`, `/podcast-episodes`, `/audio-items` | `EntityMappingTest`, `SchemaMigrationTest` |
| Three complex queries | done | #10 | `*RepositoryImpl` | `/audio-items/unused`, `/artists/top`, `/playlists/{id}/overview` | `*QueryTest` |
| Update use case on a managed entity | done | #9 | `PlaylistServiceImpl.updatePlaylist`, `reorder` | `PUT /playlists/{id}`, `PUT /playlists/{id}/order` | `PlaylistReorderTest` |
| REST API for insert/update/delete | done | #14 | `at.htl.api` | see [REST API](#rest-api) | `SoundVaultResourceTest` |
| Repository architecture | done | #9 | `*Repository`, `*Service` | - | `ArtistServiceImplTest` |
| Versioned schema | done | #4 | `V1__init_schema.sql` | - | `SchemaMigrationTest` |
| Reproducible test data | done | #15 | `R__demo_data.sql` | - | all `@QuarkusTest`s |
| Local database setup | done | #2 | `docker-compose.yml`, `.env.example` | - | manual (`docker compose up --wait`) |
| Good test coverage | done | #11, #21 | `src/test` | - | 88 tests |
| CI | done | #7 | `.github/workflows/ci.yml` | - | runs `./mvnw verify` |
| Use-case client | done | #13 | `frontend/` | `/tracks`, `/playlists`, `/users/{id}/favorites` | 6 Vitest tests; API-backed catalogue and favorite workflow |
| Documented special cases | done | #12 | [Problems we hit](#problems-we-hit) | - | - |
| Short demonstration | done | #12 | [Demo script](#demo-script-5-minutes) | - | - |

## Problems we hit

Each entry: symptom, cause, fix, regression test.

### P1 - Wrong package declarations after moving classes

`AudioItem`, `Track` and `PodcastEpisode` were moved into `workloads/audioItem/` but still
declared `package at.htl.workloads.album.audioItem;` - the module no longer compiled.
Fixed by unifying the package (commit `ada83f6`). Regression: any compile run, enforced by CI.

### P2 - `@Inheritance` on the subclass instead of the root

`PodcastEpisode` carried `@Inheritance(strategy = JOINED)`. JPA reads `@Inheritance` only on
the hierarchy root; on a leaf it is silently ignored and Hibernate falls back to
`SINGLE_TABLE` - with exactly the nullable subtype columns we wanted to avoid. Invisible at
runtime. Fix: annotation moved to `AudioItem`. Regression:
`EntityMappingTest.joinedInheritanceStrategyIsDeclaredOnAudioItem` and
`subclassesDoNotRedeclareTheInheritanceStrategy`; `SchemaMigrationTest` checks that deleting
an `audio_item` row removes its `track` row.

### P3 - Composite key without `@Embeddable`, `@Id` instead of `@EmbeddedId`

`PlaylistEntryId` was only `Serializable` and `PlaylistEntry` marked it with `@Id`, which
Hibernate rejects. Fix: `@Embeddable` key, `@EmbeddedId`, plus `@MapsId("playlistId")` on
the `@ManyToOne` so the FK column is the key column (otherwise a duplicate `playlist_id`
column or a key that drifts away from the association). Regression:
`EntityMappingTest`, `PlaylistEntryIdTest`.

### P4 - Docs described a different stack

Planning assumed Spring Boot, Spring Data JPA and Flyway; the implementation uses Quarkus
with hand-written repositories. `./mvnw spring-boot:run` and `docker compose up` failed
because the docs were never updated. Fix: README rewritten for Quarkus,
`docker-compose.yml` added (#2), Flyway introduced via `quarkus-flyway` (#4).

### P5 - `Genre` was both enum and entity

The issues asked for a `Genre` entity with a many-to-many to audio items, the code had an
empty enum and a test asserted it was not an entity. Fix: `Genre` is an entity with a
unique name; the many-to-many is mapped through the link entity `AudioItemGenre`
(commit `3781c08`). Regression: `EntityRelationshipTest.noEntityUsesDirectManyToManyMapping`.

### P6 - `drop-and-create` wiped the database on every start

Hibernate recreated the schema on each start, so data entered during a demo was gone after a
restart, and the schema existed nowhere as reviewable DDL. Fix: Flyway migration `V1` owns
the schema, Hibernate runs with `validate`, demo data is a separate repeatable migration
only in `dev`/`test`. Checked manually: two prod starts against the compose DB, data from
the first start survives the second. Regression: `SchemaMigrationTest`.

### P7 - Reordering collides with the old entries in the persistence context

Because `position` is part of the primary key, a reorder cannot just update positions: it
removes all entries (orphan removal) and adds new ones with positions `1..n`. Without a
flush in between, the removed `PlaylistEntry(1, 1)` is still managed when the new
`PlaylistEntry(1, 1)` is added, and Hibernate throws:

```text
jakarta.persistence.EntityExistsException: A different object with the same identifier
value was already associated with this persistence context for entity [PlaylistEntry ...]
```

Fix: `PlaylistServiceImpl.rewriteEntries` calls `playlistRepository.flush()` after
`getEntries().clear()`, so the deletes reach the database and leave the context before the
inserts. Regression: `PlaylistReorderTest` - with the flush commented out, two of its three
tests fail. Trade-off we accept: a reorder costs n deletes + n inserts instead of n updates,
in exchange for a natural key.

Related pitfall avoided in the schema: `audio_item_genre` has **no** unique constraint on
`(audio_item_id, genre_id)`, because `AudioItem.setGenres` clears and re-adds links and
Hibernate flushes inserts before orphan deletes - a unique constraint would fail when the
same genre is set again.

## Demo script (5 minutes)

Preparation: `docker compose down -v && docker compose up -d --wait postgres`, then
`./mvnw quarkus:dev`, Swagger UI open at `http://localhost:8080/q/swagger-ui`.

| Time | Step | Show |
| --- | --- | --- |
| 0:00 | **Model** | ER diagram above; point at master/detail, composite key, JOINED inheritance |
| 0:45 | **Load data** | dev log: Flyway `Migrating ... "1 - init schema"` and repeatable `demo data`; then `GET /api/playlists` |
| 1:15 | **Playlist use case** | `POST /api/playlists` with three items - one commit, SQL log shows one playlist insert plus entry inserts |
| 2:00 | **Update** | `PUT /api/playlists/1/order` with `{"positions":[3,1,2]}` - SQL log shows deletes then inserts; explain P7 and the flush |
| 2:45 | **Complex queries** | `GET /api/audio-items/unused?from=2026-11-01&to=2026-11-05` ("Joins verstehen" appears thanks to the outer join); `GET /api/artists/top?minSeconds=500` then raise the threshold until an artist drops out |
| 3:45 | **Error case** | `DELETE /api/tracks/1` -> `409` (still used); `GET /api/playlists/999` -> `404`; `POST /api/artists` with `{}` -> `400` |
| 4:15 | **Special case** | P2 or P7: cause, fix, the regression test turning green |
| 4:45 | **Wrap-up** | coverage table, CI green |

## Contributing

Branch per issue, named `<number>-<short-description>`, PR against `main` linking the
issue. Run `./mvnw test` and `npm test` before pushing; CI runs both on every PR.
A schema change is a new migration `V<n>__<description>.sql` - never edit a migration that
has already been applied. Whoever hits a problem adds it to
[Problems we hit](#problems-we-hit) with symptom, cause, fix and regression test.

## License

No license needed for finished School Project.
