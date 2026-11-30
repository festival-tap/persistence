# festival-tap/persistence

Swappable **Java 24** persistence adapters implementing the outbound repository and event-store ports of `com.festivaltap:ports` (JPMS module `com.festivaltap.core.ports`) for **festival-tap**.

The repository is organized into **two modules**: the first module provides the `ports` connector and pure-JDK in-memory realizations (`JDKTapRegistry`, `JDKTapEventStore`, with zero AWS SDK dependencies), while the second module imports the first and adds only the AWS DynamoDB implementation.

---

## Two-Module Architecture

```text
  festival-tap/ports (com.festivaltap.core.ports — boundary DTOs, outbound SPIs, FestivalException)
          ▲
          │  (compile)
          │
  Module 1: Connector + Sugarcoat JDK Engine (persistence-engines-core, NO AWS SDK)
          ▲
          │  (compile — imports Module 1 connector, adds only AWS DynamoDB wiring)
          │
  Module 2: Sugarcoat AWS Engine (persistence-engines-dynamodb + AWS SDK v2)
```

* **Module 1 — Connector + Sugarcoat JDK Engine:** Implements `com.festival.tap.core.ports.out` (`TapRegistryPort`, `TapEventFetchingPort`, `TapEventPublishingPort`) over `sugarcoat-labs/persistence-engines-core` (`Jdk.inMemory()`, `StateStoreEngine`, `EventStreamEngine`), exposes pure-JDK realizations (`JDKTapRegistry`, `JDKTapEventStore`), and translates boundary DTOs (`TapDto`, `TapEventDto`) and boundary exceptions (`TapConflictException`, `InvalidTapCommandException`) without AWS SDK dependencies.
* **Module 2 — Sugarcoat AWS Engine:** Consumes Module 1's connector directly and supplies only the AWS DynamoDB implementation (`DynamoDb.client(...)` from `sugarcoat-labs/persistence-engines-dynamodb`, AWS SDK v2 `DynamoDbClient`, and zero-framework `DynamoDbCodec` serializers), avoiding any duplicate port or exception translation logic.

---

## Design Principles

* **One Connector, Only AWS Added in Module 2:** Module 1 owns all port bridging and exception translation; Module 2 depends on Module 1 and writes only the AWS DynamoDB engine wiring and codecs.
* **No AWS SDK Bloat in Pure-JDK / Local Loops:** Keeping Module 1 free of AWS SDK and DynamoDB engine dependencies lets unit, contract, and local integration tests run fast without pulling cloud SDKs.
* **Boundary Contract Isolation (`ports` vs. `core`):** Adapters depend on `com.festivaltap:ports` (`TapDto`, `TapEventDto`, `TapConflictException`, `InvalidTapCommandException`, `FestivalException`) rather than coupling to internal `core` domain models or downcasting to internal domain exception subtypes.
* **Zero-Framework Serialization:** DynamoDB codecs serialize and deserialize records without introducing reflection-heavy frameworks into the hexagon.
* **Strict JPMS Encapsulation & Split-Package Avoidance:** Drawing on the `sugarcoat-labs` multi-module pattern, each module exports only its intended public package(s), keeps internal implementation/codec classes unexported, avoids placing classes under `com.festival.tap.core.ports.*`, and isolates AWS module directives to Module 2.

---

## Implemented Outbound Ports & Exception Translation (`com.festival.tap.core.ports.out`)

| Port Interface | JDK / Connector Realization | Underlying Sugarcoat Engine | Responsibility & Boundary Translation |
| :--- | :--- | :--- | :--- |
| `TapRegistryPort` | `JDKTapRegistry` (backed by engine connector) | `StateStoreEngine<String, TapDto>` | Stores and looks up tap configurations (`save`, `findById`, `findAll`, `exists`), translating duplicate entity errors into `InvalidTapCommandException`. |
| `TapEventFetchingPort` | `JDKTapEventStore` (backed by engine connector) | `EventStreamEngine<String, UUID, TapEventDto>` | Reads tap event streams in ascending sequence order (`streamForTap`) and queries the current sequence number (`getCurrentSequenceNumber`). |
| `TapEventPublishingPort` | `JDKTapEventStore` (backed by engine connector) | `EventStreamEngine<String, UUID, TapEventDto>` | Atomically appends tap events (`append`) with optimistic concurrency checks (`expectedSequenceNumber`), translating concurrency or duplicate event errors into `TapConflictException` (e.g., `SEQUENCE_CONFLICT`). |

---

## Usage

### 1. Pure-JDK In-Memory Backend (Module 1: Connector + `persistence-engines-core`)

```java
Persistence.Adapters adapters = Persistence.jdk();

TapRegistryPort registry = adapters.tapRegistry();
TapEventFetchingPort eventFetching = adapters.tapEventFetching();
TapEventPublishingPort eventPublishing = adapters.tapEventPublishing();
```

Or directly via the JDK implementations:

```java
TapRegistryPort registry = new JDKTapRegistry();
JDKTapEventStore eventStore = new JDKTapEventStore();
TapEventFetchingPort eventFetching = eventStore;
TapEventPublishingPort eventPublishing = eventStore;
```

### 2. AWS DynamoDB Backend (Module 2: Reuses Module 1 + `persistence-engines-dynamodb`)

```java
DynamoDbClient dynamoDbClient = DynamoDbClient.create();
Persistence.Adapters adapters = Persistence.aws(
        dynamoDbClient,
        "tap-configs",
        "tap-events",
        tapCodec,
        tapEventCodec
);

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
├── connector-jdk/                           # Module 1: ports connector + persistence-engines-core (no AWS SDK)
│   ├── pom.xml
│   └── src/
│       ├── main/java/
│       │   ├── module-info.java
│       │   └── com/festivaltap/persistence/ # Persistence, JDKTapRegistry, JDKTapEventStore & engine connector
│       └── test/java/                       # Fast pure-JDK unit, connector & exception-translation tests
└── aws-dynamodb/                            # Module 2: depends on Module 1; adds only AWS DynamoDB engine & codecs
    ├── pom.xml
    └── src/
        ├── main/java/
        │   ├── module-info.java
        │   └── com/festivaltap/persistence/aws/
        └── test/java/                       # DynamoDB codec & AWS engine integration/wiring tests
```

* **Module 1 Tests (`connector-jdk`):** Fast, zero-AWS unit and integration tests covering `JDKTapRegistry` (`TapRegistryPort`) and `JDKTapEventStore` (`TapEventFetchingPort` + `TapEventPublishingPort`) over the JDK engine—including chronological stream ordering, duplicate registration rejection (`InvalidTapCommandException`), and optimistic concurrency / duplicate event conflicts (`TapConflictException`).
* **Module 2 Tests (`aws-dynamodb`):** Targeted tests verifying DynamoDB codec round-trip serialization (`TapDto` / `TapEventDto`) and AWS DynamoDB persistence wiring against the shared Module 1 connector without duplicating port-level test suites.

---

## Build, Verification & CI/CD

Requires **JDK 24+** and **Maven 3.9+** with access to `com.festivaltap:ports`, `com.sugarcoatlabs:persistence-engines-core`, and `com.sugarcoatlabs:persistence-engines-dynamodb` (locally in `~/.m2/repository` or via GitHub Packages).

```bash
# Compile, enforce boundaries, and run tests across both modules
mvn clean verify

# Install both module artifacts to local Maven repository (~/.m2/repository)
mvn clean install
```

In CI (`.github/workflows/ci.yml`), pushes and pull requests to `main` run `mvn clean verify` across the multi-module build, while pushes to `main` publish artifacts to GitHub Packages (`https://maven.pkg.github.com/festival-tap/persistence`).