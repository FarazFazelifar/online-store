# Online Store System — Software Design Phase 2 (AUT)

Refactored object-oriented Java 21 implementation of the **Online Store CLI System** for **Software Design Principles (اصول طراحی نرم‌افزار)** at Amirkabir University of Technology (AUT), incorporating full **SOLID** architecture, synchronized **UML 2.5** models (including the bonus Sequence Diagram), and a structured **Git/GitHub** team workflow.

## Team Members

| Member | Full Name | Student ID | Personal Branch | Primary Responsibilities |
|---|---|---|---|---|
| Member 1 | Nourmohammad Mojaveri | `40213431` | `member-1` | SOLID refactoring (`shop.model`, `shop.service`, `shop.catalog`, `shop.security`), Class & Sequence Diagrams, final integration |
| Member 2 | `Amir Faraz Fazelifar` | `40213427` | `member-2` | Repository & CLI refactoring (`shop.repository`, `shop.cli`, `shop.config`), Object, Activity, Component & Deployment Diagrams, documentation |

## Project Structure

```text
online-store-phase2/
├── src/main/java/shop/
│   ├── Main.java                      # Application entry point & end-to-end --self-test suite
│   ├── config/
│   │   └── ApplicationContext.java    # Composition root (Constructor Dependency Injection)
│   ├── cli/
│   │   ├── StoreCli.java              # Menu router
│   │   ├── ConsoleIO.java             # Terminal I/O helper
│   │   ├── CustomerCliHandler.java    # Customer workflows (narrow ISP interfaces)
│   │   └── ManagerCliHandler.java     # Manager workflows (narrow ISP interfaces)
│   ├── model/                         # 19 domain entities, immutable records, enums & Snapshotable<T>
│   ├── catalog/                       # OCP ProductSpecification (6) & ProductSortStrategy (5)
│   ├── security/                      # PasswordHasher, ManagerAuthorizer, PaymentGateway + impls
│   ├── repository/                    # 9 DIP repository interfaces
│   │   └── memory/                    # 9 process-local InMemory*Repository implementations
│   └── service/                       # 11 ISP-segregated service interfaces
│       └── impl/                      # 8 cohesive Default*Service implementations
├── diagrams/
│   ├── src/                           # Editable PlantUML (.puml) sources (6 diagrams)
│   └── rendered/                      # High-resolution PNG renders (6 diagrams)
├── docs/
│   ├── SOLID-REFACTORING.md           # Detailed SOLID audit & before/after refactoring log
│   └── GIT-WORKFLOW-GUIDE.md          # Branching, Commit Policy & Pull Request guide
├── .gitignore
└── README.md
```

## Build & Run (Java 21+)

Compile all sources into `out/`:

```bash
mkdir -p out
javac -d out $(find src/main/java -name "*.java")
```

Run the automated end-to-end verification suite (`--self-test`):

```bash
java -cp out shop.Main --self-test
```

Expected output:
```text
PASS: account, address, catalogue, cart, checkout/payment, orders, ratings/reviews, manager flows, and SOLID architecture checks
```

Run the interactive CLI store:

```bash
java -cp out shop.Main
```

> **Demo Manager Key:** `demo-manager` (simulated authorization; all storage resides in volatile JVM heap memory).

## UML Diagrams Included

1. **Class Diagram** (`diagrams/src/01-class-diagram.puml`)
2. **Object Diagram** (`diagrams/src/02-object-diagram.puml`)
3. **Activity Diagram** (`diagrams/src/03-activity-diagram.puml`)
4. **Component Diagram** (`diagrams/src/04-component-diagram.puml`)
5. **Deployment Diagram** (`diagrams/src/05-deployment-diagram.puml`)
6. **Sequence Diagram — Bonus** (`diagrams/src/06-sequence-diagram.puml`)
