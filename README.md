# festival-tap/persistence

Swappable **Java 24** persistence adapters implementing the outbound repository and event-store ports of `com.festivaltap:ports` (JPMS module `com.festivaltap.core.ports`) for **festival-tap**.

The repository is organized into **two modules** (`jdk` and `aws`): `jdk` provides the `ports` connector and pure-JDK persistence realization (`Persistence.using(engine)` backed by `PersistenceEngine` / `Jdk.inMemory()`, with zero AWS SDK dependencies), while `aws` imports `jdk` and provides the AWS DynamoDB realization (`Persistence.using(...)` with `AwsPersistenceBackend.tables(...)`) with a unified entry point and identical usage across both backends.

---

## Two-Module Architecture

```text
  festival-tap/ports (com.festivaltap.core.ports — boundary DTOs, outbound SPIs, FestivalException)
          ▲
          │  (compile)
          │
  Module 1: jdk (com.festivaltap.persistence.jdk — connector + persistence-engines-core, NO AWS SDK)
          ▲
          │  (compile — imports jdk, adds only AWS DynamoDB wiring)
          │
  Module 2: aws (com.festivaltap.persistence.aws — persistence-engines-dynamodb + AWS SDK v2)
```

* **Module 1 (`jdk` — Connector + Sugarcoat JDK Engine):** Implements `com.festival.tap.core.ports.out` (`TapRegistryPort`, `TapEventFetchingPort`, `TapEventPublishingPort`) over `sugarcoat-labs/persistence-engines-core` (`Jdk.inMemory()`, `StateStoreEngine`, `EventStreamEngine`), exposes the single unified `Persistence.using(PersistenceEngine)` entry point, and translates boundary DTOs (`TapDto`, `TapEventDto`) and boundary exceptions (`TapConflictException`, `InvalidTapCommandException`) without AWS SDK dependencies.
* **Module 2 (`aws` — Sugarcoat AWS Engine):** Consumes `jdk` directly and supplies only the AWS DynamoDB engine wiring (`AwsPersistenceBackend.tables(...)`) and codecs (`DynamoDbTapCodec`, `DynamoDbTapEventCodec`) over `sugarcoat-labs/persistence-engines-dynamodb` and AWS SDK v2 `DynamoDbClient`, keeping usage and exception translation identical to `jdk`.

---

## Design Principles

* **Unified `using(...)` Entry Point & Identical Usage:** Both `jdk` and `aws` are used through `Persistence.using(...)` and expose the same `Persistence.Adapters` contract without duplicate alternatives or divergent adapter APIs.
* **No AWS SDK Bloat in Pure-JDK / Local Loops:** Keeping `jdk` free of AWS SDK and DynamoDB engine dependencies (enforced via `maven-enforcer-plugin`) lets unit, contract, and local integration tests run fast without pulling cloud SDKs.
* **Boundary Contract Isolation (`ports` vs. `core`):** Adapters depend on `com.festivaltap:ports` (`TapDto`, `TapEventDto`, `TapConflictException`, `InvalidTapCommandException`, `FestivalException`) rather than coupling to internal `core` domain models or downcasting to internal domain exception subtypes.
* **Zero-Framework Serialization:** DynamoDB codecs serialize and deserialize records without introducing reflection-heavy frameworks into the hexagon.
* **Strict JPMS Encapsulation & Split-Package Avoidance:** Each module defines its own `module-info.java` (`com.festivaltap.persistence.jdk` and `com.festivaltap.persistence.aws`), exports only its intended public package(s), keeps internal implementation/codec classes unexported, and avoids placing classes under `com.festival.tap.core.ports.*`.

---

## Implemented Outbound Ports & Exception Translation (`com.festival.tap.core.ports.out`)

| Port Interface | Unified Adapter Realization | Underlying Sugarcoat Engine | Responsibility & Boundary Translation |
| :--- | :--- | :--- | :--- |
| `TapRegistryPort` | `adapters.tapRegistry()` | `StateStoreEngine<String, TapDto>` | Stores and looks up tap configurations (`save`, `findById`, `findAll`, `exists`), translating duplicate entity errors into `InvalidTapCommandException`. |
| `TapEventFetchingPort` | `adapters.tapEventFetching()` | `EventStreamEngine<String, UUID, TapEventDto>` | Reads tap event streams in ascending sequence order (`streamForTap`) and queries the current sequence number (`getCurrentSequenceNumber`). |
| `TapEventPublishingPort` | `adapters.tapEventPublishing()` | `EventStreamEngine<String, UUID, TapEventDto>` | Atomically appends tap events (`append`) with optimistic concurrency checks (`expectedSequenceNumber`), translating concurrency or duplicate event errors into `TapConflictException` (`SEQUENCE_CONFLICT`). |

---

## Usage

### 1. Pure-JDK In-Memory Backend (`jdk` Module)

```java
var pipeline = Jdk.inMemory();
PersistenceEngine engine = new PersistenceEngine() {
    @Override
    public StateStoreEngine<String, TapDto> tapStateStore() {
        return pipeline.stateStore();
    }

    @Override
    public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
        return pipeline.eventStream();
    }
};

Persistence.Adapters adapters = Persistence.using(engine);

TapRegistryPort registry = adapters.tapRegistry();
TapEventFetchingPort eventFetching = adapters.tapEventFetching();
TapEventPublishingPort eventPublishing = adapters.tapEventPublishing();
```

> **Note:** In production code, a dedicated named class (like `AwsPersistenceBackend` in the `aws` module) makes more sense because it encapsulates setup, validation, and reuse. Using an inline/anonymous `PersistenceEngine` implementation is fine for quick wiring or tests where `Jdk.inMemory()` is adapted locally without creating extra named adapter types.

### 2. AWS DynamoDB Backend (`aws` Module — Identical Usage)

```java
PersistenceEngine engine = AwsPersistenceBackend.tables(
    dynamoDbClient,
    "tap-configs",
    "tap-events",
    new DynamoDbTapCodec(),
    new DynamoDbTapEventCodec()
);
Persistence.Adapters adapters = Persistence.using(engine);

TapRegistryPort registry = adapters.tapRegistry();
TapEventFetchingPort eventFetching = adapters.tapEventFetching();
TapEventPublishingPort eventPublishing = adapters.tapEventPublishing();
```

---

## Multi-Module Repository Layout & Testing Strategy

```text
festival-tap/persistence/
├── pom.xml                                  # Parent POM (Java 24, multi-module build, enforcer & release config)
├── README.md
├── jdk/                                     # Module 1: ports connector + persistence-engines-core (no AWS SDK)
│   ├── pom.xml
│   └── src/
│       ├── main/java/
│       │   ├── module-info.java
│       │   └── com/festivaltap/persistence/ # Persistence.using(...) and port adapters
│       └── test/java/                       # Fast pure-JDK unit, connector & exception-translation tests
└── aws/                                     # Module 2: depends on jdk; adds only AWS DynamoDB engine & codecs
    ├── pom.xml
    └── src/
        ├── main/java/
        │   ├── module-info.java
        │   └── com/festivaltap/persistence/aws/
        └── test/java/                       # DynamoDB codec & AWS engine integration/wiring tests
```

* **Module 1 Tests (`jdk`):** Fast, zero-AWS unit and integration tests covering `Persistence.using(engine)` (`TapRegistryPort`, `TapEventFetchingPort`, and `TapEventPublishingPort`) over the JDK engine—including stream ordering, duplicate registration rejection (`InvalidTapCommandException`), and optimistic concurrency / duplicate event conflicts (`TapConflictException`).
* **Module 2 Tests (`aws`):** Targeted tests verifying DynamoDB codec round-trip serialization (`TapDto` / `TapEventDto`) and AWS DynamoDB persistence wiring via `Persistence.using(...)` against the shared `jdk` connector without duplicating port-level test suites.

---

## Build, Verification & CI/CD

Requires **JDK 24+** and **Maven 3.9+** with access to `com.festivaltap:ports`, `com.sugarcoatlabs:persistence-engines-core`, and `com.sugarcoatlabs:persistence-engines-dynamodb` (locally in `~/.m2/repository` or via the `github-sugarcoat-labs-core` repository / GitHub Packages).

```bash
# Compile, enforce boundaries, and run tests across both modules
mvn test

# Full verification and packaging across all modules
mvn clean verify

# Install both module artifacts to local Maven repository (~/.m2/repository)
mvn clean install
```

In CI (`.github/workflows/ci.yml`), pushes and pull requests to `main` run `mvn clean verify` across the multi-module build, while pushes to `main` publish only `com.festivaltap:jdk` and `com.festivaltap:aws` to GitHub Packages (`https://maven.pkg.github.com/festival-tap/persistence`) via `mvn -B -s "\${MAVEN_SETTINGS}" -pl jdk,aws -am deploy -DskipTests`.