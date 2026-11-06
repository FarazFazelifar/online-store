# Online Store

An in-memory Java command-line store with customer accounts, a product catalogue, carts, orders, inventory, and reviews.

Requires Java 21. Run `mvn package`, then `java -cp target/classes shop.Main`. Run `java -ea -cp target/classes shop.Main --self-test` for the built-in checks.

Payment, password recovery, and manager authorization are demonstrations. They do not connect to external services. Data is lost when the process exits.

See [docs/domain-model.md](docs/domain-model.md) for the design.
