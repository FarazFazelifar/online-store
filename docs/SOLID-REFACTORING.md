# SOLID Refactoring Summary (Phase 1 -> Phase 2)

This document details every SOLID violation identified in the Phase 1 codebase (`Main.java`, `Model.java`, `StoreService.java`, `StoreCli.java`) and the concrete architectural changes applied in Phase 2 while preserving 100% of original functional behavior and security invariants.

## 1. Single Responsibility Principle (SRP)

### Phase 1 Violations
- **`StoreService` (God Class — 480+ lines, 18 private maps/sets):** Simultaneously managed authentication, sessions, password resets, PBKDF2 cryptography, customer profiles/addresses, catalog & categories, product search/filter/sort, inventory stock auditing, shopping carts, checkout/orders, HMAC payment simulation/verification, reviews/ratings moderation, manager key authorization, and in-memory persistence.
- **`Model.java` (Bundled namespace):** Packed 17 distinct entities, records, and enums into one file.
- **`StoreCli.java`:** Mixed raw `Scanner`/`PrintStream` parsing, menu routing, customer workflows, and manager administration in a single class.

### Phase 2 Refactoring
- Extracted **8 cohesive domain services** in `shop.service.impl`:
  `DefaultAuthService`, `DefaultCustomerProfileService`, `DefaultCatalogService`, `DefaultInventoryService`, `DefaultCartService`, `DefaultOrderService`, `DefaultPaymentService`, `DefaultReviewService`.
- Extracted **3 dedicated security/cryptography components** in `shop.security`:
  `Pbkdf2PasswordHasher`, `KeySetManagerAuthorizer`, `HmacDemoPaymentGateway`.
- Extracted **9 persistence repositories** in `shop.repository.memory` so business services no longer own raw `Map`/`Set` storage structures.
- Split `Model.java` into **19 dedicated domain files** in `shop.model`, encapsulating mutable fields with domain methods (`Customer.updateAddress`, `Product.updateDetails`, etc.).
- Split `StoreCli` into `ConsoleIO`, `CustomerCliHandler`, `ManagerCliHandler`, and a thin `StoreCli` menu router.

## 2. Open/Closed Principle (OCP)

### Phase 1 Violations
- `StoreService.sortProducts(SortOption)` hardcoded a `switch` over enum variants; adding a new sort criterion required editing `StoreService`.
- `StoreService.filterProducts(...)` hardcoded all filter predicates inside one monolithic lambda.
- Cryptographic password hashing (`PBKDF2WithHmacSHA256`) and HMAC demo payment gateway logic were hardcoded as private methods inside `StoreService`.

### Phase 2 Refactoring
- **Specification Pattern (`shop.catalog.ProductSpecification`):** Implemented composable specifications (`CategorySpecification`, `BrandSpecification`, `PriceRangeSpecification`, `AvailabilitySpecification`, `MinRatingSpecification`, `SearchTermSpecification`) plus `CatalogQueryService.filterBySpecification(ProductSpecification)` so new filters can be added without modifying `DefaultCatalogService`.
- **Strategy Pattern (`shop.catalog.ProductSortStrategy`):** Replaced the hardcoded `switch` with 5 strategy classes (`PriceAscSortStrategy`, `PriceDescSortStrategy`, `NewestSortStrategy`, `PopularitySortStrategy`, `RatingSortStrategy`) injected into `DefaultCatalogService`.
- **Pluggable Security & Gateway Abstractions:** `PasswordHasher`, `PaymentGateway`, and `ManagerAuthorizer` allow introducing Argon2/bcrypt, a real PSP gateway, or RBAC without modifying service logic.

## 3. Liskov Substitution Principle (LSP)

### Phase 1 Weaknesses & Phase 2 Guarantees
- Introduced `Snapshotable<T>` across all mutable domain entities (`Customer`, `Category`, `Product`, `Cart`, `Order`) and properly encapsulated mutable fields (replacing raw public fields with private fields and defensive getters returning copied lists/maps).
- Every repository and service contract guarantees behavioral substitutability: any future SQL/NoSQL implementation of `ProductRepository` or `OrderRepository` obeys identical postconditions (detached snapshots, consistent `Optional` returns, no hidden side effects on rejected mutations).
- Every `ProductSortStrategy` and `ProductSpecification` implementation honors non-null, side-effect-free evaluation contracts.

## 4. Interface Segregation Principle (ISP)

### Phase 1 Violations
- `StoreService` forced every caller (guest catalog browsing, customer CLI, manager CLI, self-test) to depend on a single 40+ method concrete API.

### Phase 2 Refactoring
- Segregated service APIs into **11 role-specific interfaces** in `shop.service`:
  - Customer-facing: `AuthService`, `CustomerProfileService`, `CatalogQueryService`, `CartService`, `CustomerOrderService`, `PaymentService`, `CustomerReviewService`.
  - Manager-facing: `CatalogManagementService`, `InventoryService`, `ManagerOrderService`, `ReviewModerationService`.
- `CustomerCliHandler` depends **only** on the 7 customer interfaces (zero compile-time access to inventory or catalog mutation).
- `ManagerCliHandler` depends **only** on the 4 manager interfaces (zero access to customer sessions, cart, or payment flows).

## 5. Dependency Inversion Principle (DIP)

### Phase 1 Violations
- `StoreCli` depended directly on concrete `final class StoreService`, which directly instantiated `HashMap`, `LinkedHashMap`, `SecureRandom`, `PBKDF2`, and `HmacSHA256`.

### Phase 2 Refactoring
- All high-level modules (`CustomerCliHandler`, `ManagerCliHandler`, `Default*Service`) depend **exclusively on interfaces** (`shop.service.*`, `shop.repository.*`, `shop.security.*`, `shop.catalog.*`).
- Concrete low-level classes (`InMemory*Repository`, `Pbkdf2PasswordHasher`, `HmacDemoPaymentGateway`, `KeySetManagerAuthorizer`) are wired solely inside **`shop.config.ApplicationContext`** (Composition Root) via constructor injection.
