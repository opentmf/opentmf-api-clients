# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [3.2.0] - 2026-12-26

### Fixed
- **`TmfRequestContext.Builder` copies every header and query map it is given.** Up to 3.1.0 the
  builder kept the FIRST map passed to `withHeaderValues(MultiValueMap)` or
  `withQueryParameters(MultiValueMap)` by reference, and added every later header or parameter
  into it. Through `builder(TmfRequestContext)` that first map was the source context's own, so
  `TmfRequestContext.builder(ctx).withQueryParameters("offset", "20").build()` added `offset` to
  `ctx` as well. Each map given is now copied into a map the builder owns and is never kept or
  written into. No signature changes. Two things are visible: a caller that relied on the builder
  writing into its own map, or into the source context's, no longer sees those entries there; it
  reads them from the context it built. And a caller that changes its map after passing it to the
  builder no longer changes the context: pass the map once it is complete, or add the later entries
  through the builder. That context's two maps are `LinkedMultiValueMap`s, whatever kind of
  `MultiValueMap` was passed in.
- **A build that does not manage Jackson no longer resolves an old one through this library.**
  `opentmf-api-clients-common` uses `jackson-databind` but did not declare it, so such a build
  resolved the 3.1.0 that `opentmf-json-patch` brings along. The module now declares it, and such a
  build resolves 3.1.9. A build that imports the Spring Boot BOM keeps the version of that BOM, as
  before.
- **An application with `opentmf-api-clients-reactive` alone starts.** With 3.1.0 it stopped at
  start, because the auto-configuration of opentmf-http-clients (2.3.0, and 3.0.0 as well) read a
  class of its rest module, which such an application does not have. opentmf-http-clients 3.0.1
  fixes it.
- **An application with `opentmf-api-clients-hub` and one of the two http-clients starters starts
  when the Spring client of the other kind is on its classpath.** With a `/hub` endpoint
  configured, the hub module registered a `ReactiveTmfHubClient` as soon as `spring-webflux` was
  present, and a `TmfHubClient` as soon as `spring-web` was, which a reactive application always
  has. The application then stopped at start with `No bean named '<client-ref>WebClient'`, or
  `'<client-ref>RestClient'`, `available`. Each hub client now also needs its module of
  opentmf-http-clients on the classpath.
- **An application with both the synchronous and the reactive clients starts.** Each http-client is
  either synchronous or reactive, by its `client-type`, but both kinds were registered for it. With
  3.1.0 (measured on opentmf-http-clients 3.0.0), an application with a `/hub` endpoint and both
  http-clients starters stopped at start for either type, and so did one with
  `opentmf-api-clients-rest`, `opentmf-api-clients-reactive` and a synchronous http-client. Now each
  endpoint gets the client of its http-client's type, so clients of both types work side by side.

### Changed
- **Only the client that matches the http-client's `client-type` is registered.** The type is the
  http-client's own, else `opentmf.client-type`, else `jdk`. An application that supplied the
  missing `<client-ref>RestClient` or `<client-ref>WebClient` bean itself, with a
  `<client-ref>TokenService` that is both a `SyncTokenService` and a `TokenService`, had both hub
  clients and now has only the matching one; with both `opentmf-api-clients-rest` and
  `opentmf-api-clients-reactive`, its other endpoints had the reactive client and now have the
  matching one. A client-ref that is not configured under
  `opentmf.http-clients` gets the same beans as before.
- **opentmf-http-clients 2.3.0 → 3.0.1, a major version of a library this one brings along.** No
  type or method of `opentmf-api-clients` changes for it. An application on the `opentmf-versions`
  BOM 2.1.48 or later already has http-clients 3.0. Any other application gets it with this
  release and may have to act: the `{clientId}RestTemplate` beans and `RestTemplateFactory` are
  gone, an http-client's `fixed-headers` no longer reach its token endpoint, a failed token call
  is a `BearerTokenException` without the response body, a missing or invalid
  `bearer-auth.token-url` stops the application at start, and token calls are labelled
  `uri=token-fetch` in the metrics. See
  [MIGRATION.md](MIGRATION.md#upgrading-from-310).
- **Spring Boot 4.1.1 → 4.2.1 (Spring Framework 7.1), and the Jackson override is gone.** The build
  pinned Jackson 3.1.7 over Spring Boot 4.1.1's 3.1.5 for five HIGH CVEs; Spring Boot 4.2.1 manages
  3.1.9 itself. An application that imports its own Spring Boot BOM keeps the versions of that BOM.
- Building from source requires Maven 3.10.2 or a later 3.10.x (it was 3.9.x); the enforcer rule
  stops any other version. Applications that use the library are not affected.
- Build-tooling updates: maven-surefire/failsafe 3.6.0 → 3.7.0, maven-enforcer-plugin 3.6.3 → 3.8.0,
  maven-source-plugin 3.4.0 → 3.5.0, jacoco-maven-plugin 0.8.15 → 0.8.16,
  central-publishing-maven-plugin 0.11.0 → 0.12.0; test-only: opentmf-mockserver 2.1.13 → 2.1.18.
- **Nullness annotations are JSpecify's.** Spring's deprecated `org.springframework.lang.NonNull`
  is replaced by `org.jspecify.annotations.NonNull` on `TmfRequestContext`, `TmfOffsetRequest`
  and `AbstractOffsetRequest`. `TmfRequestContext.Builder.withHeaderValues(MultiValueMap)` and
  `withQueryParameters(MultiValueMap)` are now marked `@Nullable`, as they already accepted a
  `null` map and added nothing for it. No signature changes; only a null-checker sees a
  difference.
- **`HeaderUtil.mergeFixedHeaders` returns an empty map instead of `null`** when neither the
  server nor the endpoint has fixed headers. The clients add no fixed header either way. A
  caller of this utility that tested the result for `null` now gets an empty map.
- **`TmfHubAutoConfiguration` and `ReactiveTmfHubAutoConfiguration` have private
  constructors.** Code that instantiates or extends one of them no longer compiles. They hold
  only their static registrar `@Bean` methods, whose names and signatures are unchanged; Spring
  still creates them. Their shared registration lives in one package-private class. Its debug
  lines are logged under `org.opentmf.api.client.hub.config.HubClientRegistrar` instead of the two
  auto-configuration classes.

## [3.1.0] - 2026-10-11

### Changed
- **Breaking (behaviour): no request is retried automatically any more.** Up to 3.0.0 every
  client — `TmfClient`, `ReactiveTmfClient`, `TmfHubClient`, `ReactiveTmfHubClient` — wrapped
  every verb in a retry driven by `num-retries` / `retry-wait-duration` (default 3 retries, 5 s
  doubling backoff) on any retryable status (408, 429, 500, 502–504, 509). That re-sent
  non-idempotent `POST`s and could duplicate a create, and it contradicted the documented
  `opentmf-http-clients` contract for those properties: they drive bearer-token retrieval only,
  and regular calls are never retried unless the caller opts in. Every request is now sent exactly
  once. No signature or configuration changes. Callers that relied on the implicit retry (typically
  for a `GET`) wrap the call in `SyncClientUtil.executeWithRetry(...)` or
  `.retryWhen(WebClientUtil.retry(...))` themselves — see
  [MIGRATION.md](MIGRATION.md#from-30-to-31) and the README's "Retries are opt-in".
- Dependency and build-tooling updates: opentmf-http-clients 2.1.8 → 2.3.0, Jackson 3.1.5 → 3.1.7
  (BOM override for HIGH CVE-2026-68497, -89407, -89425, -91776, -91777 until Spring Boot manages a
  fixed version), maven-deploy-plugin 3.1.4 → 3.2.0; test-only: opentmf-mockserver 2.1.11 →
  2.1.13, archunit-junit5 1.5.0 → 1.5.1.

## [3.0.0] - 2026-09-08

### Added
- **Entity view** on both client surfaces: `client.entity()` returns a
  `TmfEntityClient` (sync) / `ReactiveTmfEntityClient` (reactive) whose verbs
  return `ResponseEntity<...>` / `Mono<ResponseEntity<...>>`, so response
  headers and the status code are readable on the success path — `Location`
  after a create, an `ETag` for a conditional follow-up, any custom `X-*`
  header. Same eight verb families and 8-overload ladder as the body view;
  `listAll*` deliberately has no entity form (N pages means N header sets),
  `listPaged*` has none (`TmfPage` already is the header-derived view), and
  `sub` composes (`client.sub(...).entity()`). Errors still throw
  `OpenTmfClientResponseException`; failed-response headers keep coming from
  the exception. `delete`'s untyped form gains a real return value:
  `ResponseEntity<Void>` carries the status the old `void` discarded. Reactive
  list bodies inside entities are fully materialized `List<T>`, per the same
  rule as `listPaged`.

### Fixed
- No-auth (`AuthType.NONE`) clients work: an `opentmf.api-clients` server whose
  `client-ref` points at an http-client with neither `bearer-auth` nor
  `basic-auth` block previously threw
  `IllegalArgumentException: Authorization token must not be empty.` on every
  call, before any request reached the network. Such a client now sends no
  `Authorization` header at all. A token passed explicitly to a `…WithToken`
  overload on a NONE client is sent verbatim as the whole credential (pass
  `"Bearer eyJ…"` if a scheme is needed).

### Changed
- **Breaking:** reactive `listPaged*` returns `Mono<TmfPage<List<R>>>` instead
  of `Mono<TmfPage<Flux<R>>>`. A body `Flux` inside a page was a
  single-subscription live connection stream: reading only the metadata (which
  our own tests did) left the connection undrained, and the content could
  never be read twice. Pages are now fully materialized. Migration:
  `flatMapMany(TmfPage::getContent)` becomes
  `flatMapIterable(TmfPage::getContent)` — see MIGRATION.md. As a side effect,
  reactive `list`/`listAll` keep their `Flux<R>` signatures but buffer each
  page before emitting its items.
- **A BEARER or BASIC client whose token service returns a blank token now
  fails locally** with `IllegalArgumentException: Authorization token must not
  be empty.` instead of sending `Authorization: Bearer ` and collecting a
  remote 401. This is the behaviour the old guard was always documented to
  provide; it never actually fired for authenticated clients.
- `HeaderUtil.headersConsumer(...)` gains a fifth parameter — the client's
  `AuthType` — and owns the whole authorization decision. The `prepare*`
  methods no longer reject header sets without `Authorization` (a NONE
  client's headers legitimately carry none); `validateAuthorization` is
  removed. No delegating four-argument overload is kept, so every call site
  states its auth type explicitly.

## [2.1.0] - 2026-08-20

### Added
- Sub-resource path support on both the synchronous (`TmfClient`) and reactive
  (`ReactiveTmfClient`) surfaces via a new `sub(String template, Object... vars)`
  method. Returns a derived generic client scoped to a nested path, so every
  existing verb — get, list, listAll, listPaged, post, put, patch, delete — works
  against it unchanged. Supports arbitrary depth, e.g.
  `orderClient.sub("/{orderId}/action/{action}/item", orderId, action).get(itemId, Item.class)`
  issues `GET /order/{orderId}/action/{action}/item/{itemId}`. Path variables are
  bound as URI template variables and strictly encoded, so a value containing `/`,
  `:` or `{` cannot inject or break the path. Template/argument arity is validated
  eagerly, before any request is issued.
- New immutable value type `SubResourcePath` in the common module, plus
  `SubResourcePath`-accepting overloads of the `UriBuilderUtil` builders. The
  pre-existing builder methods are untouched; with an empty suffix the new
  overloads delegate to them, so existing URI construction is byte-identical.

### Changed
- Direct callers of `UriBuilderUtil.buildUriWithId(server, endpoint, id, null)` that pass a
  **null literal** as the fourth argument must now cast it
  (`(TmfRequestContext) null`) because of the new `SubResourcePath` overload.
  Binary compatibility is unaffected; the typed clients' public API is unaffected.
- Bumped the Spring Boot BOM to 4.1.1 and `opentmf-http-clients` to 2.1.8.
- Building from source now requires JDK 17 and Maven 3.9.x, enforced by
  maven-enforcer-plugin. JDK 23+ silently breaks Lombok annotation processing;
  the enforcer turns that into an explicit failure.

## [2.0.9] - 2026-05-28

### Added
- `PUT` verb on both the synchronous (`TmfClient`, RestClient impl) and reactive
  (`ReactiveTmfClient`, WebClient impl) surfaces. Eight overloads per interface (4
  auto-token + 4 with-token), mirroring the existing merge-patch family. Issues
  `PUT /{endpoint}/{id}` with content-type `application/json` against the same URI
  + header + retry machinery used by `POST` / `PATCH`. Pure addition: no existing
  signatures change.
- New `Scope.PUT` enum value (`"put"`) so per-endpoint OAuth scope maps can carry a
  dedicated `put:` entry. Fully additive; existing configurations are unaffected.

### Changed
- Bumped `opentmf-mockserver` (test scope) to 2.1.4 for the new `DynamicPutCallback`,
  used by the PUT integration tests.

## [2.0.8] - 2026-05-18

### Fixed
- Fix double percent-encoding of resource path segments when
  `UriBuilderUtil.withContext(...)` or `UriBuilderUtil.withPagination(...)` is applied to
  a URI that already contains an encoded `{id}` (typically TMF composite keys like
  `Spec:(version=1)`). Previously the terminal `.encode().build().toUri()` re-encoded the
  already-encoded path, producing e.g. `%253A%2528version%253D1%2529` instead of
  `%3A%28version%3D1%29`. The methods now pre-encode the appended query-parameter values
  via `UriUtils.encodeQueryParam(...)` and call `.build(true).toUri()`, which preserves the
  existing single encoding of the path.

## [2.0.7] - 2026-05-10

### Added
- Collection-level JSON Patch (`patchCollection` / `patchCollectionWithToken`) on both
  the synchronous (`TmfClient`, RestClient impl) and reactive (`ReactiveTmfClient`,
  WebClient impl) surfaces. Issues `PATCH` against the collection root (no `/{id}`)
  with content-type `application/json-patch+json` and decodes a JSON array response
  into `List<R>` (sync) / `Mono<List<R>>` (reactive). Supports the TMF v4
  high-performance bulk-creation pattern. No `RestTemplate` implementation; no
  `Flux<R>` overloads. Pure addition: no existing signatures change.

## [2.0.6] - 2026-04-16

### Added
- `HeaderUtil.headersConsumer(...)` now defaults `Accept: application/json` when the caller
  did not already provide an `Accept` header via fixed headers or the request context. TMF
  APIs always speak JSON, so this removes the reliance on `*/*` from the underlying HTTP
  client defaults.

## [2.0.5] - 2026-04-14

### Added
- Fixed headers support per TMF client, ported from the retired `opentmf-clients-base` library.
  - `ServerConfig.fixedHeaders`: headers applied to every request made by the client.
  - `EndpointConfig.fixedHeaders`: headers applied to every request made against the endpoint.
  - When both are present, maps are merged; endpoint-level entries override server-level entries
    on key collisions.
- `HeaderUtil.mergeFixedHeaders(server, endpoint)` helper.

### Changed
- `TmfClientImpl` and `ReactiveTmfClientImpl` now forward merged fixed headers to the underlying
  `HeaderUtil.headersConsumer(...)` instead of passing `null`.

## [2.0.4] - 2026-04-06

### Changed
- Bumped opentmf-http-clients version to 2.1.2

## [2.0.3] - 2026-04-06

### Fixed
- All four auto-configuration classes refactored from constructor-based bean registration to
  `static BeanDefinitionRegistryPostProcessor` pattern. This fixes the "Ghost Configuration"
  problem in Spring Boot 4 where auto-configuration classes that only register beans in their
  constructor are never instantiated if no `@Bean` method output is requested by the dependency
  graph. Bean definitions are now registered during the post-processing phase (before any regular
  beans are created), closing the phase gap between component-scanned beans and dynamically
  registered beans. Configuration is read from the `Environment` via `Binder.get(env).bind(...)`
  instead of `@ConfigurationProperties` injection. Bean instances use lazy suppliers with
  `@DependsOn("opentmfHttpClientsStarter")` to ensure HTTP client beans are available at creation
  time. Affected classes:
  - `TmfApiClientsAutoConfiguration` (sync REST)
  - `ReactiveTmfApiClientsAutoConfiguration` (reactive)
  - `TmfHubAutoConfiguration` (sync hub)
  - `ReactiveTmfHubAutoConfiguration` (reactive hub)

### Changed
- Constructor parameter changed from `ApplicationContext` + `BeanDefinitionRegistry` to
  `ConfigurableApplicationContext` (registry obtained via `ctx.getBeanFactory()`).

## [2.0.2] - 2026-04-06

### Changed
- All four auto-configuration classes now declare
  `@AutoConfiguration(after = OpentmfHttpClientsAutoConfiguration.class)` to express ordering
  intent with the HTTP clients starter.

## [2.0.1] - 2026-04-03

### Changed
- Bumped `opentmf-http-clients` to 2.1.1.
- Bumped `spring-boot` to 4.0.5.

## [2.0.0] - 2026-03-25

### Added
- Initial implementation of `opentmf-api-clients` multi-module project.
- `opentmf-api-clients-common`: shared interfaces (`TmfClient`, `GenericTmfClient`), config model
  (`TmfApiClientsConfig` with `ServerConfig` and `EndpointConfig`), pagination model
  (`TmfOffsetRequest`, `TmfPage`, `OffsetPage`), request context (`TmfRequestContext`, `JsonFilter`),
  and utilities (`UriBuilderUtil`, `HeaderUtil`, `ResponseHeaderUtil`).
- `opentmf-api-clients-reactive`: `ReactiveTmfClient` and `GenericReactiveTmfClient` interfaces,
  `ReactiveTmfClientImpl` (fully concrete, WebClient-based), `GenericReactiveTmfClientImpl`,
  `ReactiveTmfClientFactory` (Level 2 typed usage), and `ReactiveTmfApiClientsAutoConfiguration`.
- `opentmf-api-clients-rest`: `TmfClientImpl` (fully concrete, RestClient-based),
  `GenericTmfClientImpl`, `TmfClientFactory` (Level 2 typed usage), and
  `TmfApiClientsAutoConfiguration`.
- Three-level usage model: zero custom code (Level 1), single `@Bean` factory method (Level 2),
  custom subclass (Level 3).
- Grouped configuration: endpoints share `base-url` and `client-ref` within a server block.
- Content-Type defaults: POST defaults to `application/json`, PATCH defaults to the expected patch
  media type; a `WARN` log is emitted when the caller overrides the patch Content-Type.
- Reactive and REST modules bring their own auto-configuration, ensuring no cross-module dependency
  leakage.
- Unit tests for `HeaderUtil`, `UriBuilderUtil`, `ResponseHeaderUtil`, and `TmfOffsetRequest`.

### Dependencies
- Built on `opentmf-http-clients` 2.1.0 and Spring Boot 4.0.4.
- Jackson 3.x (`tools.jackson`) throughout; no Jackson 2 (`com.fasterxml.jackson`) dependencies.
- JSON Patch (RFC 6902) via `opentmf-json-patch` 1.0.0 (Jackson 3 native).
- `opentmf-mockserver` 2.1.2 for integration tests (replaces standalone `mockserver-netty`).
