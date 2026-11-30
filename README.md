# festival-tap/persistence

Swappable **Java 24** persistence adapters implementing the outbound repository and event-store ports of `com.festivaltap:ports` (JPMS module `com.festivaltap.core.ports`) for **festival-tap**.

The repository is split into two modules (`persistence-jdk` and `persistence-aws`): `persistence-jdk` provides the `ports` connector and pure-JDK persistence realization (`Persistence.using(engine)` over `PersistenceEngine` / `Jdk.inMemory()`) with zero AWS SDK dependencies, while `persistence-aws` builds on `persistence-jdk` and provides the AWS DynamoDB realization (`Persistence.using(...)` with `AwsPersistenceBackend.tables(...)`) using the same entry point and usage across both backends.

---

## Two-Module Architecture

```text
  festival-tap/ports (com.festivaltap.core.ports — boundary DTOs, outbound SPIs, FestivalException)
          ▲
          │  (compile)
          │
  Module 1: persistence-jdk (com.festivaltap.persistence.jdk — connector + persistence-engines-core, NO AWS SDK)
          ▲
          │  (compile — depends on persistence-jdk, adds only AWS DynamoDB wiring)
          │
  Module 2: persistence-aws (com.festivaltap.persistence.aws — persistence-engines-dynamodb + AWS SDK v2)
```

* **Module 1 (`persistence-jdk` — Connector + Sugarcoat JDK Engine):** Implements `com.festival.tap.core.ports.out` (`TapRegistryPort`, `TapEventFetchingPort`, `TapEventPublishingPort`) over `sugarcoat-labs/persistence-engines-core` (`Jdk.inMemory()`, `StateStoreEngine`, `EventStreamEngine`), exposes the single `Persistence.using(PersistenceEngine)` entry point, and translates boundary DTOs (`TapDto`, `TapEventDto`) and boundary exceptions (`InvalidTapCommandException`, `TapConflictException` with `SEQUENCE_CONFLICT`) with zero AWS SDK dependencies.
* **Module 2 (`persistence-aws` — Sugarcoat AWS Engine):** Consumes `persistence-jdk` directly and supplies only the AWS DynamoDB engine wiring (`AwsPersistenceBackend.tables(...)`) and codecs (`DynamoDbTapCodec`, `DynamoDbTapEventCodec`) over `sugarcoat-labs/persistence-engines-dynamodb` and AWS SDK v2 `DynamoDbClient`, keeping usage and exception translation identical to `persistence-jdk`.

---

## Design Principles

* **Unified `using(...)` Entry Point:** Both `persistence-jdk` and `persistence-aws` wire through `Persistence.using(...)` and return the same `Persistence.Adapters` record without divergent adapter APIs.
* **No AWS SDK in Pure-JDK / Local Loops:** Keeping `persistence-jdk` free of AWS SDK and DynamoDB engine dependencies (enforced via `maven-enforcer-plugin`) keeps local unit and contract tests fast without pulling cloud SDKs.
* **Boundary Contract Isolation (`ports` vs. `core`):** Adapters depend on `com.festivaltap:ports` (`TapDto`, `TapEventDto`, `InvalidTapCommandException`, `TapConflictException`, `FestivalException`) rather than coupling to internal `core` domain models or downcasting to internal domain exception subtypes.
* **Zero-Framework Serialization:** DynamoDB codecs encode and decode records directly without reflection-heavy serialization frameworks.
* **Strict JPMS Encapsulation & Split-Package Avoidance:** Each module defines its own `module-info.java` (`com.festivaltap.persistence.jdk` and `com.festivaltap.persistence.aws`), exports only its public package, keeps internal implementation classes unexported, and avoids placing classes under `com.festival.tap.core.ports.*`.

---

## Implemented Outbound Ports & Exception Translation (`com.festival.tap.core.ports.out`)

| Port Interface | Unified Adapter Realization | Underlying Sugarcoat Engine | Responsibility & Boundary Translation |
| :--- | :--- | :--- | :--- |
| `TapRegistryPort` | `adapters.tapRegistry()` | `StateStoreEngine<String, TapDto>` | Stores and looks up tap configurations (`save`, `findById`, `findAll`, `exists`), translating duplicate entity errors into `InvalidTapCommandException`. |
| `TapEventFetchingPort` | `adapters.tapEventFetching()` | `EventStreamEngine<String, UUID, TapEventDto>` | Reads tap event streams in ascending sequence order (`streamForTap`) and queries the current sequence number (`getCurrentSequenceNumber`). |
| `TapEventPublishingPort` | `adapters.tapEventPublishing()` | `EventStreamEngine<String, UUID, TapEventDto>` | Atomically appends tap events (`append`) with optimistic concurrency checks (`expectedSequenceNumber`), translating sequence or duplicate event conflicts into `TapConflictException` (`SEQUENCE_CONFLICT`). |

---

## Usage

### 1. Pure-JDK In-Memory Backend (`persistence-jdk` Module)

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

> **Note:** Use a dedicated named `PersistenceEngine` implementation (such as `AwsPersistenceBackend` in `persistence-aws`) in production to encapsulate setup and validation; an inline or anonymous `PersistenceEngine` is suitable for quick wiring or tests over `Jdk.inMemory()`.

### 2. AWS DynamoDB Backend (`persistence-aws` Module — Identical Usage)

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
├── jdk/                                     # Module 1 (artifact: persistence-jdk): ports connector + persistence-engines-core (no AWS SDK)
│   ├── pom.xml
│   └── src/
│       ├── main/java/
│       │   ├── module-info.java
│       │   └── com/festivaltap/persistence/ # Persistence.using(...) and port adapters
│       └── test/java/                       # Fast pure-JDK unit, connector & exception-translation tests
└── aws/                                     # Module 2 (artifact: persistence-aws): depends on persistence-jdk; adds AWS DynamoDB wiring & codecs
    ├── pom.xml
    └── src/
        ├── main/java/
        │   ├── module-info.java
        │   └── com/festivaltap/persistence/aws/
        └── test/java/                       # DynamoDB codec & AWS engine integration/wiring tests
```

* **Module 1 Tests (`persistence-jdk`):** Fast, zero-AWS unit and contract tests covering `Persistence.using(engine)` (`TapRegistryPort`, `TapEventFetchingPort`, and `TapEventPublishingPort`) over the JDK engine, including stream ordering, duplicate registration rejection (`InvalidTapCommandException`), and optimistic concurrency or duplicate event conflicts (`TapConflictException` with `SEQUENCE_CONFLICT`).
* **Module 2 Tests (`persistence-aws`):** Targeted tests verifying DynamoDB codec round-trip serialization (`TapDto` / `TapEventDto`) and AWS DynamoDB persistence wiring via `Persistence.using(...)` over the shared `persistence-jdk` connector without duplicating port-level test suites.

---

## Build, Verification & CI/CD

Requires **JDK 24+** and **Maven 3.9+** with access to `com.festivaltap:ports`, `com.sugarcoatlabs:persistence-engines-core`, and `com.sugarcoatlabs:persistence-engines-dynamodb` (locally in `~/.m2/repository` or via GitHub Packages).

```bash
# Compile, enforce boundaries, and run tests across both modules
mvn test

# Full verification and packaging across all modules
mvn clean verify

# Install both module artifacts to local Maven repository (~/.m2/repository)
mvn clean install
```

In CI (`.github/workflows/ci.yml`), pushes and pull requests to `main` run `mvn clean verify` and `mvn javadoc:jar` across the build, while pushes to `main` publish `persistence-jdk` and `persistence-aws` to GitHub Packages (`[https://maven.pkg.github.com/festival-tap/persistence](https://maven.pkg.github.com/festival-tap/persistence)`).