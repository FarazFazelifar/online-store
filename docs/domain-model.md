# Domain model

The CLI calls `StoreService`, which coordinates the model and owns the in-memory collections. `Main` creates the service and starts the CLI. The model does not depend on the service or CLI.

- A customer has contact information, saved addresses, a cart, and orders.
- A category groups products. A product has a price in minor units, stock, and optional image URLs.
- A cart holds product quantities. Checkout creates an order with an address and line-item snapshots.
- Reviews belong to a customer and product; only approved reviews are shown.
- Manager operations update products and stock. Stock changes have an audit record.

Service operations require a customer session or a demo manager key where appropriate. Returned mutable models are detached snapshots. A local simulated gateway verifies signed receipts; it does not process real payments. Password recovery displays its demo code locally and does not verify contact ownership. Storage is volatile, and concurrency is not supported.
