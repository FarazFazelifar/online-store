# Domain model

`Main` starts the terminal `StoreCli`, which calls `StoreService`. The service owns volatile maps, sets, indexes and security state; model types do not depend on Service or CLI. There is no database or separate storage layer.

## Model

- `Customer` owns a `Contact`, saved `Address` values, and a default address. A service-created cart and orders are associated by customer UUID.
- `Category` groups `Product` entities by category-name string. Products have name, description, minor-unit price, stock, brand, optional HTTP(S) image URL references, creation time and active state.
- `Cart` maps product UUIDs to quantities. `Order` captures immutable `OrderLine` snapshots and a shipping `Address`; payment state is stored on the order.
- `Review` is associated with a customer and product. Reviews are pending until manager approval; public `ReviewView` omits customer identity. Per-customer product ratings use a private `Rating` value in Service state.
- `StockChange` records product, delta, manager UUID and time. No `Manager` entity exists; authorization uses configured demo keys.
- `ResetChallenge` and `GatewayResult` are local demo records. `ResetState` is private Service state.

## Service behavior

Customer operations use an in-memory session UUID. Manager operations use a configured demo key. Service-returned mutable Customer, Product, Cart, Category and Order values are detached snapshots; stored service state is not changed by editing them. Product categories must refer to active categories. Stock adjustments, including nonzero stock edits, are audited.

Password hashes use salted PBKDF2-HMAC-SHA256. Password recovery displays its code locally; this does not send a message or independently verify control of an external contact channel. Payment results are generated and HMAC-signed within the service process. This detects local receipt tampering/replay but does not verify a real gateway charge. All state is volatile; concurrency and persistence are not implemented.

The complete typed field/method inventory, association multiplicities, 36-story API/UI mapping, and implementation gaps are in [`DOMAIN-MODEL.md`](../DOMAIN-MODEL.md).
