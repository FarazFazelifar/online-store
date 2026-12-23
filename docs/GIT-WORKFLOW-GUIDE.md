# Git & GitHub Team Workflow Guide (AUT Phase 2 Compliance)

Follow this exact sequence to satisfy **Stage 3 (Git & GitHub Workflow)**, including the mandatory branching model (`main`, `develop`, `member-1`, `member-2`, `feature/*`), peer-reviewed Pull Requests, and Conventional Commit Policy.

## 1. Initial Setup (Phase 1 Baseline Commit on `main` & `develop`)

> Requirement: Phase 1 code must be committed in the initial `init:` commit.

```bash
git init
git branch -M main

# Step 1: Copy ONLY the Phase 1 files (Main.java, Model.java, StoreService.java, StoreCli.java, DOMAIN-MODEL.md)
# plus .gitignore into the repo first:
git add .
git commit -m "init: create initial project structure"

# Push main and create develop branch
git remote add origin <YOUR_GITHUB_REPO_URL>
git push -u origin main

git checkout -b develop
git push -u origin develop
```

## 2. Create Personal Branches from `develop`

```bash
# Member 1 creates personal branch from develop
git checkout develop
git checkout -b member-1
git push -u origin member-1

# Member 2 creates personal branch from develop
git checkout develop
git checkout -b member-2
git push -u origin member-2
```

## 3. Feature Branches & Atomic Commits (NEVER merge `feature/*` directly into `develop` or `main`!)

### Member 1 Workflow (`member-1`)

```bash
# Feature 1: Domain Model, Security & Catalog OCP Refactoring
git checkout member-1
git checkout -b feature/solid-domain-and-services
# Add refactored shop.model, shop.security, shop.catalog, shop.service, shop.service.impl
git add src/main/java/shop/model
git commit -m "refactor: split domain entities and enforce encapsulation"
git add src/main/java/shop/security src/main/java/shop/catalog
git commit -m "refactor: extract security providers and OCP catalog strategies"
git add src/main/java/shop/service
git commit -m "refactor: apply SRP and ISP across cohesive service layer"
git push -u origin feature/solid-domain-and-services
# -> Open GitHub PR: feature/solid-domain-and-services  --->  member-1  (Merge!)

# Feature 2: Class Diagram & Bonus Sequence Diagram
git checkout member-1 && git pull
git checkout -b feature/class-and-sequence-diagrams
git add diagrams/src/01-class-diagram.puml diagrams/rendered/01-class-diagram.png
git commit -m "docs: add refactored UML class diagram"
git add diagrams/src/06-sequence-diagram.puml diagrams/rendered/06-sequence-diagram.png
git commit -m "docs: add bonus checkout and payment sequence diagram"
git push -u origin feature/class-and-sequence-diagrams
# -> Open GitHub PR: feature/class-and-sequence-diagrams  --->  member-1  (Merge!)
```

### Member 2 Workflow (`member-2`)

```bash
# Feature 1: Repositories, Composition Root & CLI Refactoring
git checkout member-2
git checkout -b feature/dip-repositories-and-cli
git add src/main/java/shop/repository
git commit -m "refactor: introduce DIP repository abstractions and memory impls"
git add src/main/java/shop/cli src/main/java/shop/config src/main/java/shop/Main.java
git commit -m "refactor: decouple CLI handlers and wire ApplicationContext"
git push -u origin feature/dip-repositories-and-cli
# -> Open GitHub PR: feature/dip-repositories-and-cli  --->  member-2  (Merge!)

# Feature 2: Object, Activity, Component & Deployment Diagrams + Docs
git checkout member-2 && git pull
git checkout -b feature/architecture-diagrams-and-docs
git add diagrams/src/02-object-diagram.puml diagrams/rendered/02-object-diagram.png
git commit -m "docs: add runtime object diagram"
git add diagrams/src/03-activity-diagram.puml diagrams/rendered/03-activity-diagram.png
git commit -m "docs: add checkout and payment activity diagram"
git add diagrams/src/04-component-diagram.puml diagrams/rendered/04-component-diagram.png         diagrams/src/05-deployment-diagram.puml diagrams/rendered/05-deployment-diagram.png
git commit -m "docs: add component and deployment diagrams"
git add README.md docs/SOLID-REFACTORING.md docs/GIT-WORKFLOW-GUIDE.md
git commit -m "docs: update README and SOLID refactoring report"
git push -u origin feature/architecture-diagrams-and-docs
# -> Open GitHub PR: feature/architecture-diagrams-and-docs  --->  member-2  (Merge!)
```

## 4. Peer Code Review & Final Release (`member-*` -> `develop` -> `main`)

1. **PR #1 (`member-1` -> `develop`):** Member 2 reviews code & diagrams on GitHub, leaves an approving review comment, and merges into `develop`.
2. **PR #2 (`member-2` -> `develop`):** Member 1 reviews code & diagrams on GitHub, resolves any merge alignment (removing old Phase 1 `Model.java`/`StoreService.java`), approves, and merges into `develop`.
3. **Final Verification on `develop`:**
   ```bash
   git checkout develop && git pull
   mkdir -p out && javac -d out $(find src/main/java -name "*.java")
   java -cp out shop.Main --self-test
   ```
4. **Add Final Design Document PDF** via a feature branch (`feature/final-report` -> `member-1` -> `develop`):
   ```bash
   git commit -m "docs: add final phase 2 design report PDF"
   ```
5. **Final Release PR (`develop` -> `main`):** Merge verified `develop` into `main` before the deadline (`6 Azar, 23:59`).
