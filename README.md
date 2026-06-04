# SD-WAN Java QA Suite

A focused Java QA project covering SD-WAN + TCP/IP domain logic with
**JUnit 5**, **TestNG**, **REST Assured**, **WireMock**, and **Mockito**.

---

## Project Layout

```
sdwan_java_qa/
├── pom.xml
└── src/
    ├── main/java/com/sdwan/
    │   ├── model/
    │   │   ├── Device.java              # WAN-edge device POJO
    │   │   └── Tunnel.java              # BFD/IPSec tunnel POJO
    │   ├── service/
    │   │   ├── DeviceRepository.java    # Data-access interface
    │   │   └── DeviceService.java       # Business logic (filtering, SLA checks)
    │   ├── util/
    │   │   └── SubnetUtils.java         # Pure-Java IPv4 / CIDR utilities
    │   └── api/
    │       └── VManageClient.java       # REST Assured HTTP client
    └── test/java/com/sdwan/
        ├── util/
        │   └── SubnetUtilsTest.java     # JUnit 5 — parametrized CIDR tests
        ├── service/
        │   └── DeviceServiceTest.java   # JUnit 5 + Mockito — service unit tests
        ├── model/
        │   └── ModelTestNG.java         # TestNG — model + DataProvider tests
        └── api/
            ├── VManageClientTest.java   # JUnit 5 + REST Assured + WireMock
            └── EndToEndTestNG.java      # TestNG E2E suite + WireMock + soft asserts
```

---

## Test Framework Map

| File | Framework | Key Features Demonstrated |
|---|---|---|
| `SubnetUtilsTest.java` | **JUnit 5** | `@Nested`, `@ParameterizedTest`, `@CsvSource`, `@ValueSource`, AssertJ |
| `DeviceServiceTest.java` | **JUnit 5 + Mockito** | `@Mock`, `@InjectMocks`, `when/thenReturn`, `assertThrows` |
| `ModelTestNG.java` | **TestNG** | `@BeforeClass`, `@DataProvider`, `@Test(groups)`, `@AfterClass` |
| `VManageClientTest.java` | **REST Assured + WireMock** | Stub setup, HTTP contract assertions, domain-object verification |
| `EndToEndTestNG.java` | **TestNG + REST Assured + WireMock** | `@BeforeSuite`, `@Test(priority)`, `SoftAssert`, `@DataProvider` |

---

## Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+

```bash
# Run all tests
mvn test

# Run only JUnit 5 tests
mvn test -Dgroups="org.junit"

# Run only TestNG tests  
mvn test -Dsurefire.provider=testng

# Run a single test class
mvn test -Dtest=SubnetUtilsTest

# Skip tests (build only)
mvn package -DskipTests
```

---

## Key Dependencies

| Library | Version | Purpose |
|---|---|---|
| JUnit Jupiter | 5.10.2 | Unit + parametrized tests |
| TestNG | 7.9.0 | Grouped / prioritized test suites |
| REST Assured | 5.4.0 | Fluent HTTP assertion DSL |
| WireMock | 3.5.4 | HTTP mock server for integration tests |
| Mockito | 5.11.0 | Service-layer mocking |
| AssertJ | 3.25.3 | Fluent assertions |
| Jackson | 2.17.0 | JSON serialization |

---

## Notes

- `VManageClient` targets a real Cisco vManage endpoint; all tests use WireMock stubs — no live controller needed.
- `SubnetUtils` is pure Java with no external dependencies.
- `DeviceService` is fully unit-testable because it depends on the `DeviceRepository` interface, not the HTTP client.
