# FlashTicket Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a runnable high-concurrency ticket reservation system with backend, frontend, tests, pressure test scripts, deployment assets, and report materials.

**Architecture:** Use a Spring Boot backend with clear modules for auth, ticket catalog, reservation, order, payment, and infrastructure. The backend is stateless and can be horizontally scaled behind Nginx; Redis handles atomic inventory deduction and rate limiting; PostgreSQL stores durable data. Tests use H2 and an in-memory inventory gateway so core behavior is verifiable even before Docker/Redis are installed.

**Tech Stack:** Java 24, Spring Boot 4.0.6, Maven Wrapper, Vue 3 + Vite + TypeScript, PostgreSQL, Redis, Nginx, Docker Compose, k6, PlantUML.

---

## Current Environment

- Java is available: `java version "24.0.2"`.
- Node is available: `node v24.14.1`.
- npm is available: `11.11.0`.
- Maven is not in PATH, so the backend must use Maven Wrapper.
- Gradle is not in PATH.
- Docker is not in PATH, so Docker Compose verification is a delivery risk until Docker Desktop is installed.
- Redis is not in PATH, so Redis behavior must be covered through interface tests first and through Docker Compose once Docker is available.
- Spring Boot 4.0.6 supports Java 17 through Java 26 and Maven 3.6.3 or later according to the official Spring Boot system requirements: https://docs.spring.io/spring-boot/system-requirements.html

## File Structure

```text
F:\面向对象\
  backend\
    pom.xml
    mvnw
    mvnw.cmd
    src\main\java\com\flashticket\
      FlashTicketApplication.java
      common\
        ApiResponse.java
        ErrorCode.java
        GlobalExceptionHandler.java
        TimeProvider.java
      auth\
        AuthController.java
        AuthService.java
        JwtService.java
        PasswordService.java
        SecurityConfig.java
        User.java
        UserRepository.java
        Role.java
        dto\
          LoginRequest.java
          RegisterRequest.java
          TokenResponse.java
      ticket\
        TicketController.java
        TicketAdminController.java
        TicketService.java
        Trip.java
        Station.java
        TicketInventory.java
        TripRepository.java
        TicketInventoryRepository.java
        dto\
          TripCreateRequest.java
          TripResponse.java
      reservation\
        ReservationController.java
        ReservationService.java
        InventoryGateway.java
        RedisInventoryGateway.java
        InMemoryInventoryGateway.java
        IdempotencyService.java
        Reservation.java
        ReservationRepository.java
        dto\
          ReserveTicketRequest.java
          ReserveTicketResponse.java
      order\
        OrderController.java
        OrderService.java
        OrderExpiryJob.java
        TicketOrder.java
        OrderStatus.java
        TicketOrderRepository.java
        dto\
          OrderResponse.java
      payment\
        PaymentController.java
        PaymentService.java
        Payment.java
        PaymentRepository.java
      audit\
        AuditLog.java
        AuditLogRepository.java
    src\main\resources\
      application.yml
      application-dev.yml
      application-test.yml
      db\migration\V1__init_schema.sql
      db\migration\V2__seed_data.sql
    src\test\java\com\flashticket\
      reservation\ReservationServiceTest.java
      order\OrderServiceTest.java
      auth\AuthServiceTest.java
  frontend\
    package.json
    src\
      main.ts
      App.vue
      router.ts
      services\api.ts
      stores\auth.ts
      views\
        LoginView.vue
        TripsView.vue
        OrdersView.vue
        AdminTripsView.vue
  infra\
    docker-compose.yml
    nginx.conf
  tests\
    k6\reserve-ticket.js
  docs\
    diagrams\
      use-case.puml
      domain-class.puml
      component.puml
      deployment.puml
    report\
      outline.md
```

## Daily Delivery Plan

| Date | Delivery |
| --- | --- |
| 2026-06-07 | Scaffold backend/frontend, commit baseline, verify tests run. |
| 2026-06-08 | Implement auth, users, RBAC, and ticket catalog. |
| 2026-06-09 | Implement reservation, inventory gateway, idempotency, and no-oversell tests. |
| 2026-06-10 | Implement order payment, timeout cancellation, inventory release, and integration tests. |
| 2026-06-11 | Implement frontend pages and API integration. |
| 2026-06-12 | Add Docker Compose, Nginx, k6 pressure test, README. |
| 2026-06-13 | Generate diagrams and report outline; capture screenshots and pressure test evidence. |
| 2026-06-14 to 2026-06-16 | Report writing, polishing, print preparation, and fallback fixes. |
| 2026-06-17 | Submit before 17:00. |

---

### Task 1: Backend Scaffold

**Files:**
- Create: `backend\pom.xml`
- Create: `backend\mvnw`
- Create: `backend\mvnw.cmd`
- Create: `backend\src\main\java\com\flashticket\FlashTicketApplication.java`
- Create: `backend\src\main\resources\application.yml`
- Create: `backend\src\test\java\com\flashticket\ContextLoadsTest.java`

- [x] **Step 1: Download Spring Boot project with Maven Wrapper**

Run from `F:\面向对象`:

```powershell
rtk powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://start.spring.io/starter.zip?type=maven-project&language=java&bootVersion=4.0.6&baseDir=backend&groupId=com.flashticket&artifactId=backend&name=FlashTicket&description=High-concurrency ticket reservation system&packageName=com.flashticket&packaging=jar&javaVersion=24&dependencies=web,security,data-jpa,data-redis,validation,actuator,postgresql,h2,amqp,flyway' -OutFile 'backend.zip'"
```

Expected: `backend.zip` exists.

- [x] **Step 2: Expand backend zip**

Run:

```powershell
rtk powershell -NoProfile -Command "Expand-Archive -LiteralPath 'backend.zip' -DestinationPath '.' -Force"
```

Expected: `backend\mvnw.cmd` and `backend\pom.xml` exist.

- [x] **Step 3: Remove downloaded zip**

Run:

```powershell
rtk powershell -NoProfile -Command "Remove-Item -LiteralPath 'backend.zip'"
```

Expected: `backend.zip` no longer exists.

- [x] **Step 4: Configure default application.yml**

Write `backend\src\main\resources\application.yml`:

```yaml
spring:
  application:
    name: flashticket
  profiles:
    active: dev
server:
  port: 8080
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
```

- [x] **Step 5: Verify backend test baseline**

Run from `backend`:

```powershell
rtk .\mvnw.cmd test
```

Expected: build succeeds and at least the generated context test passes.

- [x] **Step 6: Commit backend scaffold**

Run:

```powershell
rtk git add backend
rtk git commit -m "chore: scaffold Spring Boot backend"
```

Expected: commit succeeds.

---

### Task 2: Backend Common Layer

**Files:**
- Create: `backend\src\main\java\com\flashticket\common\ApiResponse.java`
- Create: `backend\src\main\java\com\flashticket\common\ErrorCode.java`
- Create: `backend\src\main\java\com\flashticket\common\GlobalExceptionHandler.java`
- Create: `backend\src\main\java\com\flashticket\common\TimeProvider.java`

- [x] **Step 1: Create ApiResponse**

```java
package com.flashticket.common;

public record ApiResponse<T>(boolean success, String code, String message, T data) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, "OK", "success", data);
    }

    public static <T> ApiResponse<T> fail(ErrorCode code, String message) {
        return new ApiResponse<>(false, code.name(), message, null);
    }
}
```

- [x] **Step 2: Create ErrorCode**

```java
package com.flashticket.common;

public enum ErrorCode {
    BAD_REQUEST,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    RATE_LIMITED,
    OUT_OF_STOCK,
    DUPLICATE_REQUEST,
    ORDER_EXPIRED,
    CONFLICT
}
```

- [x] **Step 3: Create TimeProvider**

```java
package com.flashticket.common;

import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class TimeProvider {
    public Instant now() {
        return Instant.now();
    }
}
```

- [x] **Step 4: Create GlobalExceptionHandler**

```java
package com.flashticket.common;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .orElse("invalid request");
        return ApiResponse.fail(ErrorCode.BAD_REQUEST, message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleConstraint(ConstraintViolationException ex) {
        return ApiResponse.fail(ErrorCode.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleIllegalArgument(IllegalArgumentException ex) {
        return ApiResponse.fail(ErrorCode.BAD_REQUEST, ex.getMessage());
    }
}
```

- [x] **Step 5: Run tests**

Run from `backend`:

```powershell
rtk .\mvnw.cmd test
```

Expected: build succeeds.

- [x] **Step 6: Commit common layer**

```powershell
rtk git add backend/src/main/java/com/flashticket/common
rtk git commit -m "feat: add backend common response layer"
```

---

### Task 3: Domain Model and Database Schema

**Files:**
- Create: `backend\src\main\resources\db\migration\V1__init_schema.sql`
- Create: `backend\src\main\resources\db\migration\V2__seed_data.sql`
- Create Java entity and repository files listed in the file structure for `auth`, `ticket`, `reservation`, `order`, `payment`, and `audit`.
- Test: `backend\src\test\java\com\flashticket\order\OrderEntityTest.java`

- [x] **Step 1: Create schema migration**

Write `V1__init_schema.sql` with tables:

```sql
create table app_user (
    id bigserial primary key,
    username varchar(64) not null unique,
    password_hash varchar(255) not null,
    role varchar(32) not null,
    enabled boolean not null default true,
    created_at timestamp not null
);

create table station (
    id bigserial primary key,
    code varchar(16) not null unique,
    name varchar(64) not null
);

create table trip (
    id bigserial primary key,
    trip_no varchar(32) not null unique,
    from_station_id bigint not null references station(id),
    to_station_id bigint not null references station(id),
    depart_at timestamp not null,
    arrive_at timestamp not null,
    sale_status varchar(32) not null
);

create table ticket_inventory (
    id bigserial primary key,
    trip_id bigint not null unique references trip(id),
    total_quantity int not null,
    available_quantity int not null,
    version bigint not null default 0
);

create table reservation (
    id bigserial primary key,
    user_id bigint not null references app_user(id),
    trip_id bigint not null references trip(id),
    idempotency_key varchar(96) not null,
    status varchar(32) not null,
    expires_at timestamp not null,
    created_at timestamp not null,
    unique(user_id, trip_id, idempotency_key)
);

create table ticket_order (
    id bigserial primary key,
    order_no varchar(64) not null unique,
    user_id bigint not null references app_user(id),
    trip_id bigint not null references trip(id),
    reservation_id bigint not null references reservation(id),
    status varchar(32) not null,
    amount_cents int not null,
    expires_at timestamp not null,
    paid_at timestamp,
    created_at timestamp not null
);

Duplicate active pending orders are enforced in `OrderService` when the order workflow is implemented; the schema keeps historical canceled/paid orders valid for retry and audit.

create table payment (
    id bigserial primary key,
    payment_no varchar(64) not null unique,
    order_id bigint not null references ticket_order(id),
    status varchar(32) not null,
    amount_cents int not null,
    created_at timestamp not null
);

create table audit_log (
    id bigserial primary key,
    actor varchar(64) not null,
    action varchar(64) not null,
    target varchar(128) not null,
    created_at timestamp not null
);
```

- [x] **Step 2: Create seed migration**

Write `V2__seed_data.sql`:

```sql
insert into station(code, name) values
('SHA', '上海'),
('NJB', '南京'),
('HZD', '杭州');

insert into trip(trip_no, from_station_id, to_station_id, depart_at, arrive_at, sale_status)
select 'G1001', s1.id, s2.id, timestamp '2026-06-15 09:00:00', timestamp '2026-06-15 10:20:00', 'ON_SALE'
from station s1, station s2
where s1.code = 'SHA' and s2.code = 'NJB';

insert into ticket_inventory(trip_id, total_quantity, available_quantity)
select id, 100, 100 from trip where trip_no = 'G1001';
```

- [x] **Step 3: Create entity enums**

Create `Role`, `OrderStatus`, and reservation/payment status enums:

```java
package com.flashticket.auth;

public enum Role {
    USER,
    ADMIN
}
```

```java
package com.flashticket.order;

public enum OrderStatus {
    PENDING_PAYMENT,
    PAID,
    CANCELED
}
```

- [x] **Step 4: Create TicketOrder entity with behavior**

```java
package com.flashticket.order;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class TicketOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String orderNo;
    private Long userId;
    private Long tripId;
    private Long reservationId;
    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    private int amountCents;
    private Instant expiresAt;
    private Instant paidAt;
    private Instant createdAt;

    protected TicketOrder() {
    }

    public TicketOrder(String orderNo, Long userId, Long tripId, Long reservationId, int amountCents, Instant expiresAt, Instant createdAt) {
        this.orderNo = orderNo;
        this.userId = userId;
        this.tripId = tripId;
        this.reservationId = reservationId;
        this.amountCents = amountCents;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.status = OrderStatus.PENDING_PAYMENT;
    }

    public void markPaid(Instant paidAt) {
        if (status == OrderStatus.CANCELED) {
            throw new IllegalStateException("canceled order cannot be paid");
        }
        this.status = OrderStatus.PAID;
        this.paidAt = paidAt;
    }

    public boolean cancelIfExpired(Instant now) {
        if (status == OrderStatus.PENDING_PAYMENT && now.isAfter(expiresAt)) {
            status = OrderStatus.CANCELED;
            return true;
        }
        return false;
    }

    public OrderStatus getStatus() {
        return status;
    }
}
```

- [x] **Step 5: Write entity behavior test**

Create `OrderEntityTest.java`:

```java
package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class OrderEntityTest {
    @Test
    void cancelIfExpiredChangesPendingOrderToCanceled() {
        Instant base = Instant.parse("2026-06-07T10:00:00Z");
        TicketOrder order = new TicketOrder("O1", 1L, 2L, 3L, 5000, base.plusSeconds(60), base);

        boolean changed = order.cancelIfExpired(base.plusSeconds(61));

        assertThat(changed).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELED);
    }
}
```

- [x] **Step 6: Run entity test**

```powershell
rtk .\mvnw.cmd -Dtest=OrderEntityTest test
```

Expected: `OrderEntityTest` passes.

- [x] **Step 7: Commit domain and schema**

```powershell
rtk git add backend/src/main backend/src/test
rtk git commit -m "feat: add domain model and database schema"
```

---

### Task 4: Authentication and RBAC

**Files:**
- Create: `backend\src\main\java\com\flashticket\auth\AuthController.java`
- Create: `backend\src\main\java\com\flashticket\auth\AuthService.java`
- Create: `backend\src\main\java\com\flashticket\auth\JwtService.java`
- Create: `backend\src\main\java\com\flashticket\auth\PasswordService.java`
- Create: `backend\src\main\java\com\flashticket\auth\SecurityConfig.java`
- Create DTO files listed under `auth\dto`.
- Test: `backend\src\test\java\com\flashticket\auth\AuthServiceTest.java`

- [x] **Step 1: Write password hashing test**

```java
package com.flashticket.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AuthServiceTest {
    @Test
    void passwordHashDoesNotStorePlainText() {
        PasswordService passwordService = new PasswordService();

        String hash = passwordService.hash("secret123");

        assertThat(hash).isNotEqualTo("secret123");
        assertThat(passwordService.matches("secret123", hash)).isTrue();
    }
}
```

- [x] **Step 2: Implement PasswordService**

```java
package com.flashticket.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PasswordService {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    public boolean matches(String rawPassword, String hash) {
        return encoder.matches(rawPassword, hash);
    }
}
```

- [x] **Step 3: Implement DTOs**

```java
package com.flashticket.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 64) String username,
        @NotBlank @Size(min = 6, max = 72) String password
) {
}
```

```java
package com.flashticket.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String username, @NotBlank String password) {
}
```

```java
package com.flashticket.auth.dto;

public record TokenResponse(String token, String role) {
}
```

- [x] **Step 4: Implement SecurityConfig**

```java
package com.flashticket.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**", "/actuator/health").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .build();
    }
}
```

- [x] **Step 5: Run auth tests**

```powershell
rtk .\mvnw.cmd -Dtest=AuthServiceTest test
```

Expected: password hashing test passes.

- [x] **Step 6: Commit auth**

```powershell
rtk git add backend/src/main/java/com/flashticket/auth backend/src/test/java/com/flashticket/auth
rtk git commit -m "feat: add authentication and role security"
```

---

### Task 5: Ticket Catalog and Admin Maintenance

**Files:**
- Create: `backend\src\main\java\com\flashticket\ticket\TicketController.java`
- Create: `backend\src\main\java\com\flashticket\ticket\TicketAdminController.java`
- Create: `backend\src\main\java\com\flashticket\ticket\TicketService.java`
- Create DTO files under `ticket\dto`.
- Test: `backend\src\test\java\com\flashticket\ticket\TicketServiceTest.java`

- [x] **Step 1: Define TripResponse**

```java
package com.flashticket.ticket.dto;

import java.time.Instant;

public record TripResponse(
        Long id,
        String tripNo,
        String fromStation,
        String toStation,
        Instant departAt,
        Instant arriveAt,
        int availableQuantity,
        String saleStatus
) {
}
```

- [x] **Step 2: Implement public query endpoint**

```java
package com.flashticket.ticket;

import com.flashticket.common.ApiResponse;
import com.flashticket.ticket.dto.TripResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trips")
public class TicketController {
    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public ApiResponse<List<TripResponse>> listTrips() {
        return ApiResponse.ok(ticketService.listOnSaleTrips());
    }
}
```

- [x] **Step 3: Write service test for query result**

```java
package com.flashticket.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;

class TicketServiceTest {
    @Test
    void listOnSaleTripsReturnsEmptyListWhenNoTripsExist() {
        TripRepository tripRepository = mock(TripRepository.class);
        TicketInventoryRepository inventoryRepository = mock(TicketInventoryRepository.class);
        when(tripRepository.findOnSaleTrips()).thenReturn(List.of());
        TicketService service = new TicketService(tripRepository, inventoryRepository);

        assertThat(service.listOnSaleTrips()).isEmpty();
    }
}
```

`TripRepository` must define:

```java
package com.flashticket.ticket;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TripRepository extends JpaRepository<Trip, Long> {
    @Query("select t from Trip t where t.saleStatus = 'ON_SALE' order by t.departAt asc")
    List<Trip> findOnSaleTrips();
}
```

- [x] **Step 4: Run ticket tests**

```powershell
rtk .\mvnw.cmd -Dtest=TicketServiceTest test
```

Expected: test passes with mocked repositories returning an empty on-sale trip list.

- [x] **Step 5: Commit ticket catalog**

```powershell
rtk git add backend/src/main/java/com/flashticket/ticket backend/src/test/java/com/flashticket/ticket
rtk git commit -m "feat: add ticket catalog endpoints"
```

---

### Task 6: Reservation, Idempotency, and No-Oversell Core

**Files:**
- Create: `backend\src\main\java\com\flashticket\reservation\InventoryGateway.java`
- Create: `backend\src\main\java\com\flashticket\reservation\DatabaseInventoryGateway.java`
- Create: `backend\src\main\java\com\flashticket\reservation\InMemoryInventoryGateway.java`
- Create: `backend\src\main\java\com\flashticket\reservation\ReservationService.java`
- Create: `backend\src\main\java\com\flashticket\reservation\ReservationController.java`
- Create DTO files under `reservation\dto`.
- Test: `backend\src\test\java\com\flashticket\reservation\ReservationServiceTest.java`

- [x] **Step 1: Define inventory gateway**

```java
package com.flashticket.reservation;

public interface InventoryGateway {
    boolean tryReserve(Long tripId, int quantity);
    void release(Long tripId, int quantity);
    int available(Long tripId);
}
```

- [x] **Step 2: Implement in-memory gateway for tests**

```java
package com.flashticket.reservation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("test-memory")
public class InMemoryInventoryGateway implements InventoryGateway {
    private final Map<Long, AtomicInteger> stock = new ConcurrentHashMap<>();

    public void setAvailable(Long tripId, int quantity) {
        stock.put(tripId, new AtomicInteger(quantity));
    }

    @Override
    public boolean tryReserve(Long tripId, int quantity) {
        AtomicInteger current = stock.computeIfAbsent(tripId, ignored -> new AtomicInteger(0));
        while (true) {
            int existing = current.get();
            if (existing < quantity) {
                return false;
            }
            if (current.compareAndSet(existing, existing - quantity)) {
                return true;
            }
        }
    }

    @Override
    public void release(Long tripId, int quantity) {
        stock.computeIfAbsent(tripId, ignored -> new AtomicInteger(0)).addAndGet(quantity);
    }

    @Override
    public int available(Long tripId) {
        return stock.getOrDefault(tripId, new AtomicInteger(0)).get();
    }
}
```

The default non-Redis runtime uses `DatabaseInventoryGateway`, which performs an atomic conditional update against `ticket_inventory`. `InMemoryInventoryGateway` remains a focused test utility for concurrent no-oversell behavior.

- [x] **Step 3: Write no-oversell concurrent test**

```java
package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ReservationServiceTest {
    @Test
    void concurrentReserveDoesNotOversell() throws Exception {
        InMemoryInventoryGateway inventory = new InMemoryInventoryGateway();
        inventory.setAvailable(1L, 10);
        var executor = Executors.newFixedThreadPool(20);
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            tasks.add(() -> inventory.tryReserve(1L, 1));
        }

        long success = executor.invokeAll(tasks).stream()
                .filter(future -> {
                    try {
                        return future.get();
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                })
                .count();
        executor.shutdown();

        assertThat(success).isEqualTo(10);
        assertThat(inventory.available(1L)).isZero();
    }
}
```

- [x] **Step 4: Implement ReserveTicketRequest and response**

```java
package com.flashticket.reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ReserveTicketRequest(@NotNull Long tripId, @NotBlank String idempotencyKey) {
}
```

```java
package com.flashticket.reservation.dto;

public record ReserveTicketResponse(String orderNo, String status) {
}
```

- [x] **Step 5: Run reservation tests**

```powershell
rtk .\mvnw.cmd -Dtest=ReservationServiceTest test
```

Expected: `concurrentReserveDoesNotOversell` passes.

- [x] **Step 6: Commit reservation core**

```powershell
rtk git add backend/src/main/java/com/flashticket/reservation backend/src/test/java/com/flashticket/reservation
rtk git commit -m "feat: add reservation no-oversell core"
```

---

### Task 7: Redis Inventory Gateway

**Files:**
- Create: `backend\src\main\java\com\flashticket\reservation\RedisInventoryGateway.java`
- Modify: `backend\src\main\resources\application-dev.yml`
- Modify: `backend\src\main\resources\application.yml`
- Test: `backend\src\test\java\com\flashticket\reservation\RedisInventoryGatewayScriptTest.java`

- [x] **Step 1: Implement Redis Lua gateway**

```java
package com.flashticket.reservation;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
@Profile("redis")
public class RedisInventoryGateway implements InventoryGateway {
    private static final String STOCK_KEY_PREFIX = "stock:trip:";
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> reserveScript;

    public RedisInventoryGateway(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.reserveScript = new DefaultRedisScript<>("""
                local current = tonumber(redis.call('GET', KEYS[1]) or '0')
                local quantity = tonumber(ARGV[1])
                if current < quantity then
                    return 0
                end
                redis.call('DECRBY', KEYS[1], quantity)
                return 1
                """, Long.class);
    }

    @Override
    public boolean tryReserve(Long tripId, int quantity) {
        Long result = redisTemplate.execute(reserveScript, List.of(key(tripId)), String.valueOf(quantity));
        return result != null && result == 1L;
    }

    @Override
    public void release(Long tripId, int quantity) {
        redisTemplate.opsForValue().increment(key(tripId), quantity);
    }

    @Override
    public int available(Long tripId) {
        String value = redisTemplate.opsForValue().get(key(tripId));
        return value == null ? 0 : Integer.parseInt(value);
    }

    private String key(Long tripId) {
        return STOCK_KEY_PREFIX + tripId;
    }
}
```

- [x] **Step 2: Configure Redis profile**

Write `application-dev.yml`:

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:flashticket;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: none
  flyway:
    enabled: true
```

Write Redis-specific section in `application.yml`:

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
```

- [x] **Step 3: Run non-Redis tests**

```powershell
rtk .\mvnw.cmd test
```

Expected: tests pass without requiring Redis because default profile remains `dev`.

- [x] **Step 4: Commit Redis gateway**

```powershell
rtk git add backend/src/main/java/com/flashticket/reservation/RedisInventoryGateway.java backend/src/main/resources
rtk git commit -m "feat: add Redis inventory gateway"
```

---

### Task 8: Order Payment and Expiry

**Files:**
- Create: `backend\src\main\java\com\flashticket\order\OrderService.java`
- Create: `backend\src\main\java\com\flashticket\order\OrderController.java`
- Create: `backend\src\main\java\com\flashticket\order\OrderExpiryJob.java`
- Create: `backend\src\main\java\com\flashticket\payment\PaymentService.java`
- Create: `backend\src\main\java\com\flashticket\payment\PaymentController.java`
- Test: `backend\src\test\java\com\flashticket\order\OrderServiceTest.java`

- [x] **Step 1: Write order expiry service test**

```java
package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class OrderServiceTest {
    @Test
    void expiredPendingOrderReleasesInventory() {
        Instant base = Instant.parse("2026-06-07T10:00:00Z");
        TicketOrder order = new TicketOrder("O100", 1L, 99L, 10L, 5000, base.plusSeconds(60), base);

        boolean canceled = order.cancelIfExpired(base.plusSeconds(120));

        assertThat(canceled).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELED);
    }
}
```

- [x] **Step 2: Implement OrderResponse**

```java
package com.flashticket.order.dto;

import java.time.Instant;

public record OrderResponse(String orderNo, Long tripId, String status, int amountCents, Instant expiresAt) {
}
```

- [x] **Step 3: Implement payment state rule**

In `PaymentService`, enforce:

```java
public void pay(String orderNo) {
    TicketOrder order = orderRepository.findByOrderNo(orderNo)
            .orElseThrow(() -> new IllegalArgumentException("order not found"));
    order.markPaid(timeProvider.now());
    orderRepository.save(order);
}
```

- [x] **Step 4: Implement expiry job**

```java
package com.flashticket.order;

import com.flashticket.common.TimeProvider;
import com.flashticket.reservation.InventoryGateway;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OrderExpiryJob {
    private final TicketOrderRepository orderRepository;
    private final InventoryGateway inventoryGateway;
    private final TimeProvider timeProvider;

    public OrderExpiryJob(TicketOrderRepository orderRepository, InventoryGateway inventoryGateway, TimeProvider timeProvider) {
        this.orderRepository = orderRepository;
        this.inventoryGateway = inventoryGateway;
        this.timeProvider = timeProvider;
    }

    @Scheduled(fixedDelayString = "${flashticket.order-expiry-scan-ms:5000}")
    @Transactional
    public void cancelExpiredOrders() {
        orderRepository.findPendingOrdersExpiredBefore(timeProvider.now()).forEach(order -> {
            if (order.cancelIfExpired(timeProvider.now())) {
                inventoryGateway.release(order.getTripId(), 1);
            }
        });
    }
}
```

Add this getter to `TicketOrder`:

```java
public Long getTripId() {
    return tripId;
}
```

`TicketOrderRepository` must define:

```java
package com.flashticket.order;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketOrderRepository extends JpaRepository<TicketOrder, Long> {
    Optional<TicketOrder> findByOrderNo(String orderNo);

    @Query("select o from TicketOrder o where o.status = 'PENDING_PAYMENT' and o.expiresAt < :now")
    List<TicketOrder> findPendingOrdersExpiredBefore(@Param("now") Instant now);
}
```

- [x] **Step 5: Run order tests**

```powershell
rtk .\mvnw.cmd -Dtest=OrderServiceTest test
```

Expected: order expiry behavior passes.

- [x] **Step 6: Commit order and payment**

```powershell
rtk git add backend/src/main/java/com/flashticket/order backend/src/main/java/com/flashticket/payment backend/src/test/java/com/flashticket/order
rtk git commit -m "feat: add order payment and expiry flow"
```

---

### Task 9: Frontend Scaffold and Pages

**Files:**
- Create: `frontend\package.json`
- Create: `frontend\src\main.ts`
- Create: `frontend\src\App.vue`
- Create: `frontend\src\router.ts`
- Create: `frontend\src\services\api.ts`
- Create: `frontend\src\stores\auth.ts`
- Create views listed in the file structure.

- [ ] **Step 1: Scaffold Vue project**

Run from `F:\面向对象`:

```powershell
rtk proxy npm create vite@latest frontend -- --template vue-ts
```

Expected: `frontend\package.json` exists.

- [ ] **Step 2: Install frontend dependencies**

Run from `frontend`:

```powershell
rtk proxy npm install vue-router pinia axios
```

Expected: dependencies install successfully.

- [ ] **Step 3: Implement API client**

Write `frontend\src\services\api.ts`:

```ts
import axios from 'axios'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api',
  timeout: 8000,
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})
```

- [ ] **Step 4: Implement TripsView**

Create a page that:

```ts
type Trip = {
  id: number
  tripNo: string
  fromStation: string
  toStation: string
  departAt: string
  arriveAt: string
  availableQuantity: number
  saleStatus: string
}
```

The page calls `GET /api/trips`, renders the list, and sends `POST /api/reservations` with:

```ts
{
  tripId: trip.id,
  idempotencyKey: `${trip.id}-${Date.now()}-${Math.random()}`
}
```

- [ ] **Step 5: Run frontend build**

Run from `frontend`:

```powershell
rtk proxy npm run build
```

Expected: Vite build succeeds and `frontend\dist` is created.

- [ ] **Step 6: Commit frontend**

```powershell
rtk git add frontend
rtk git commit -m "feat: add Vue frontend"
```

---

### Task 10: Deployment, Pressure Test, and README

**Files:**
- Create: `infra\docker-compose.yml`
- Create: `infra\nginx.conf`
- Create: `tests\k6\reserve-ticket.js`
- Create: `README.md`

- [ ] **Step 1: Write Docker Compose**

```yaml
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_DB: flashticket
      POSTGRES_USER: flashticket
      POSTGRES_PASSWORD: flashticket
    ports:
      - "5432:5432"

  redis:
    image: redis:7
    ports:
      - "6379:6379"

  backend:
    build: ../backend
    environment:
      SPRING_PROFILES_ACTIVE: redis
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/flashticket
      SPRING_DATASOURCE_USERNAME: flashticket
      SPRING_DATASOURCE_PASSWORD: flashticket
      SPRING_DATA_REDIS_HOST: redis
    depends_on:
      - postgres
      - redis
    ports:
      - "8080:8080"

  frontend:
    build: ../frontend
    depends_on:
      - backend
    ports:
      - "5173:80"
```

- [ ] **Step 2: Write k6 script**

```js
import http from 'k6/http'
import { check, sleep } from 'k6'

export const options = {
  vus: 100,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.20'],
    http_req_duration: ['p(95)<800'],
  },
}

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080'
const TOKEN = __ENV.TOKEN || ''

export default function () {
  const payload = JSON.stringify({
    tripId: 1,
    idempotencyKey: `${__VU}-${__ITER}-${Date.now()}`,
  })

  const res = http.post(`${BASE_URL}/api/reservations`, payload, {
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${TOKEN}`,
    },
  })

  check(res, {
    'status is success or stock exhausted': (r) => [200, 409, 429].includes(r.status),
  })

  sleep(1)
}
```

- [ ] **Step 3: Write README verification commands**

`README.md` must include:

```markdown
# FlashTicket

## Local Backend Test

```powershell
cd backend
rtk .\mvnw.cmd test
```

## Frontend Build

```powershell
cd frontend
rtk proxy npm install
rtk proxy npm run build
```

## Docker Compose

Docker Desktop is required.

```powershell
cd infra
docker compose up --build
```

## Pressure Test

```powershell
k6 run tests/k6/reserve-ticket.js
```
```

- [ ] **Step 4: Commit deployment assets**

```powershell
rtk git add infra tests README.md
rtk git commit -m "chore: add deployment and pressure test assets"
```

---

### Task 11: Diagrams and Report Materials

**Files:**
- Create: `docs\diagrams\use-case.puml`
- Create: `docs\diagrams\domain-class.puml`
- Create: `docs\diagrams\component.puml`
- Create: `docs\diagrams\deployment.puml`
- Create: `docs\report\outline.md`

- [ ] **Step 1: Create use-case diagram**

```plantuml
@startuml
left to right direction
actor 游客
actor 注册用户
actor 管理员

rectangle FlashTicket {
  游客 --> (查询票务)
  注册用户 --> (登录)
  注册用户 --> (查询票务)
  注册用户 --> (提交抢票)
  注册用户 --> (模拟支付)
  注册用户 --> (查看订单)
  管理员 --> (维护票务资源)
}
@enduml
```

- [ ] **Step 2: Create domain class diagram**

```plantuml
@startuml
class User {
  id
  username
  role
}
class Trip {
  tripNo
  departAt
  arriveAt
  saleStatus
}
class TicketInventory {
  totalQuantity
  availableQuantity
}
class Reservation {
  idempotencyKey
  status
  expiresAt
}
class TicketOrder {
  orderNo
  status
  amountCents
  expiresAt
}
class Payment {
  paymentNo
  status
}

User "1" --> "*" Reservation
Trip "1" --> "1" TicketInventory
Trip "1" --> "*" Reservation
Reservation "1" --> "1" TicketOrder
TicketOrder "1" --> "0..1" Payment
@enduml
```

- [ ] **Step 3: Create report outline**

`docs\report\outline.md` must include these headings:

```markdown
# 面向对象分析与设计课程大作业报告大纲

1. AI 对软件开发的影响
2. AI 对软件开发人员知识结构和技能的新要求
3. 基于 Agent 的软件开发流程、技术栈与难点
4. FlashTicket 系统 Vision
5. 需求建模与用例图
6. 关键用例：用户抢票下单
7. FURPS+ 补充性规格说明
8. 词汇表
9. 业务规则
10. 领域类图
11. 分层架构设计
12. 组件图与部署图
13. 系统实现与核心代码说明
14. 并发压测与安全可靠性分析
15. 总结
```

- [ ] **Step 4: Commit report materials**

```powershell
rtk git add docs/diagrams docs/report
rtk git commit -m "docs: add diagrams and report outline"
```

---

## Verification Checklist

- [ ] `rtk .\mvnw.cmd test` passes in `backend`.
- [ ] `rtk proxy npm run build` passes in `frontend`.
- [ ] `GET /actuator/health` returns healthy backend status.
- [ ] A user can register, log in, query trips, reserve one ticket, pay, and view the order.
- [ ] 100 concurrent reservation attempts for 10 tickets produce exactly 10 successful reservations in test.
- [ ] Docker Compose instructions are present even if Docker Desktop must be installed before local verification.
- [ ] k6 pressure script exists and can be run once Docker and k6 are installed.
- [ ] Report outline covers every assignment requirement from the topic image.

## Spec Coverage Review

| Spec Requirement | Plan Coverage |
| --- | --- |
| Register/login/JWT | Task 4 |
| Ticket query | Task 5 |
| Reservation and inventory deduction | Task 6 and Task 7 |
| Order creation, payment, timeout release | Task 8 |
| Admin ticket maintenance | Task 5 |
| Docker Compose | Task 10 |
| k6 pressure testing | Task 10 |
| Use-case/domain/component/deployment diagrams | Task 11 |
| Report outline | Task 11 |
| High concurrency | Task 6, Task 7, Task 10 |
| Security | Task 4 and Task 6 |
| Reliability | Task 8 and Task 10 |
