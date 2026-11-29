# Your tasks

[Home](../README.md) | [API examples](API.md) | [Testing](TESTING.md) | [Submitting](SUBMISSION.md)

Build the Java 25 / Spring Boot API for the supplied catalog and cart. The UI, database, seed data, and JPA entities are ready; controllers, repositories, and business logic are up to you.

The database schema is provided for all stages, including the order retry key and its uniqueness constraint. Do not change the schema or the supplied migrations.

**Do what you can; completing every stage is not required.** Work through the main stages in order. The security task is independent. Add tests as you go, and feel free to use AI.

The [testing guide](TESTING.md) explains how to check tasks 1-5 on Windows and macOS.

A **SKU** (Stock Keeping Unit) is an identifier used to track a product in inventory. In this exercise, each product has a SKU, for example `ETX-2i-400G`. Inventory and customer data are examples, not real commercial data.

![RAD MiNID, one of the products in the catalog](../src/main/resources/static/images/minid.png)

## Tasks at a glance

| Task | Goal |
| --- | --- |
| [1. Catalog and inventory](#1-catalog-and-inventory) | Make products and stock available to the UI |
| [2. Orders](#2-orders) | Place orders and update stock atomically |
| [3. Concurrent orders](#3-concurrent-orders) | Prevent overselling |
| [4. Safe retries](#4-safe-retries) | Avoid duplicate orders |
| [5. Observe load](#5-observe-load) | Measure performance under increasing traffic; no code required |
| [6. Security task](#6-security-task) | Find and address a dependency issue; no code required |

## Your morning

| Time | Activity |
| --- | --- |
| 09:00-09:15 | Briefing |
| 09:15-09:30 | Environment setup |
| 09:30-11:30 | Development and submissions |
| 11:30-12:30 | HR and department manager meetings |
| 12:30-13:00 | Individual 15-minute review slots |

Submit your current work with the `final` tag by **11:30**, even if incomplete. During your review, explain your work and make a small code change.

## 1. Catalog and inventory

**Goal:** Make the catalog and inventory available to the supplied UI.

For the catalog, the starter contains two JPA entities:

- `Product` describes a catalog item: its SKU, model, family, name, description, and links.
- `Inventory` holds the available quantity for a SKU. Its `version` field can help with concurrency in stage 3; you do not need to use it now.

The entities use the same SKU to identify a product; they are stored in separate PostgreSQL tables. The database is already seeded.

Create a Spring REST controller (for example, `ProductController` with `@RestController`) and implement the three GET endpoints in the [stage 1 API guide](API.md#stage-1-catalog-and-inventory). They must return all products, filter by search text and family, and return product details and inventory by SKU. Both filters should work together. Return a clear `404` for an unknown SKU.

**Suggested approach:**

1. Add Spring Data JPA repositories for `Product` and `Inventory`, extending `JpaRepository`. Its `findAll()` and `findById()` methods let you read the data without writing queries.
2. In a service, load products and inventory, match them by SKU, and apply the filters in Java. Load inventory in one batch rather than once per product.
3. Map the results to the JSON shapes in the API guide and expose them through your controller.

**Example:** On a fresh database, `GET /api/products/ETX-2i-400G/inventory` returns the SKU and `available: 5`. Searching for `minid` finds `MiNID`, regardless of letter case. After this stage, the UI can display products and filter them.

Add focused tests for the list, filters, and unknown SKU.

**Check:** See [Stage 1 in the testing guide](TESTING.md#stage-1-catalog).

**Tag:** `stage-1-catalog`

## 2. Orders

**Goal:** Let a customer place an order without leaving partial changes.

An **order** records a customer and the products they want to buy. Each order item records a SKU and quantity. The starter provides the `PurchaseOrder` and `OrderItem` JPA entities and their database tables. Use `new PurchaseOrder(customerName)` and `addItem(sku, quantity)` to create an order and add items; saving the order also saves its items.

Create a Spring REST endpoint for `POST /api/orders`. Validate the customer and items, combine repeated SKUs, save the order and its items, and deduct stock. The [stage 2 API guide](API.md#stage-2-orders) describes the request, response, and errors.

**Suggested approach:**

1. Define request and response types, and add an order controller and service.
2. Add suitable repositories to persist the supplied order and item entities. The database tables are already provided; no new migration is needed for this stage.
3. In the service, validate and combine items, check their products and stock, then save the order and update inventory in one transaction. If any item fails, roll back the whole order.
4. Return the status and a clear error message described in the API guide.

**Example:** If a product has 5 units and the request contains two lines for that SKU, with quantities 2 and 1, treat them as 3 units. On success, save one order and leave 2 units in stock. If another item in that order is unavailable, reject the **entire** order: do not save any order or items and do not change either product's stock.

Test a successful order, invalid inputs, and a rejected multi-item order. Try checkout through the supplied cart.

**Check:** See [Stage 2 in the testing guide](TESTING.md#stage-2-orders).

**Tag:** `stage-2-orders`

## 3. Concurrent orders

**Goal:** Keep stock correct when several customers order at the same time.

The order endpoint from stage 2 may now receive simultaneous requests. Two requests must not both buy the same last unit, even if they read stock at nearly the same time.

**Suggested approach:**

1. Review the stock check and update in your order transaction. Consider a database locking strategy or an atomic conditional update.
2. If you use optimistic locking, `Inventory.version` is already available. Consider how to handle a version conflict and recheck stock without exposing an unexpected server error.
3. Check multi-item orders as well: a failed order must leave no partial order or stock changes.

You may choose a different approach. Use PostgreSQL to verify it, not just an in-memory database.

**Example:** With 5 units in stock and 20 simultaneous one-unit orders, exactly 5 succeed, 15 are rejected for insufficient stock, and stock ends at zero. No partial orders or unexpected server errors.

Explain how your solution prevents two requests from consuming the same stock.

**Check:** See [Stage 3 in the testing guide](TESTING.md#stage-3-concurrent-orders).

**Tag:** `stage-3-concurrency`

## 4. Safe retries

**Goal:** Avoid creating duplicate orders when a client retries a request.

An **idempotency key** identifies one intended order, even if the client sends the request more than once. The client chooses a new key for each new order and sends it in the `Idempotency-Key` HTTP header. If the response is lost, the client can retry with the **same key**.

Add support for the optional `Idempotency-Key` header on `POST /api/orders`. The same key and equivalent payload must return the same order without another stock deduction, including under concurrent requests.

For example:

```http
POST /api/orders
Content-Type: application/json
Idempotency-Key: order-123

{"customerName":"Example","items":[{"sku":"MiNID","quantity":1}]}
```

If the order succeeds but the client never receives the response, repeating this request with `order-123` returns the **original order ID** without creating another order or reducing stock again. If the client changes the quantity but reuses `order-123`, return `409 Conflict`. For a genuinely new order, the client uses a new key.

The key is optional. Without one, each request is treated as a new order. A provided key must be nonblank and at most 100 characters. Requests are equivalent when the trimmed customer name and combined quantities for each SKU match, regardless of item order. Validation or stock failures must not permanently reserve the key. `PurchaseOrder` already contains the optional key; the database already enforces uniqueness for supplied keys. Use `new PurchaseOrder(customerName, idempotencyKey)` to create an order with a key.

**Suggested approach:**

1. Read and validate the header in the order endpoint. Keep requests without a key working.
2. Save the key with the order and compare the stored customer and items against a retry. Use the equivalence rules in the [stage 4 API guide](API.md#stage-4-safe-retries).
3. Make claiming the key and creating the order safe for simultaneous requests using the supplied uniqueness constraint and a transaction, or another reliable approach without changing the schema. A failed request must not permanently consume its key.
4. Return the original order for an equivalent retry; return `409` if the same key is used with different content.

Test a replay, simultaneous retries, a changed payload, and a request without a key.

**Check:** See [Stage 4 in the testing guide](TESTING.md#stage-4-safe-retries).

**Tag:** `stage-4-idempotency`

## 5. Observe load

**Goal:** Find out what happens when several clients request the product list at the same time.

The project already includes a load check. You do not need to implement another endpoint or write a load-testing tool.

1. Start your app. Run the [load check](TESTING.md#stage-5-load) three times: with 1, 10, and 20 workers. A worker sends requests to the app; multiple workers can send requests at the same time.
2. Keep the number of requests the same for each run. The check prints a JSON object with the results, for example:

   ```json
   {
     "requests": 100,
     "workers": 10,
     "elapsed_seconds": 2.0,
     "http_responses": 100,
     "throughput_requests_per_second": 50.0,
     "p95_latency_ms": 250.0,
     "status_counts": {"200": 100},
     "transport_error_count": 0,
     "transport_error_examples": [],
     "measurement": "Client-observed, including HTTP/client overhead; not a production benchmark."
   }
   ```

   These numbers are only an example. The fields mean:

   - `requests` and `workers`: the number of requests sent and simultaneous workers used.
   - `elapsed_seconds`: how long the whole run took.
   - `http_responses`: how many requests received an HTTP response, including error responses.
   - `throughput_requests_per_second`: how many HTTP responses were received per second.
   - `p95_latency_ms`: a response-time measure, in milliseconds. If 100 requests received an HTTP response and p95 is `250`, at least 95 of those responses took no more than 250 ms; up to 5 may have taken longer. It is not the average or the slowest response. It is `null` if there were no HTTP responses.
   - `status_counts`: the number of responses for each HTTP status. For example, `"200": 100` means 100 successful responses.
   - `transport_error_count` and `transport_error_examples`: the number of connection or other transport failures, and up to three examples.
   - `measurement`: a reminder that these are client-side measurements, including HTTP and client overhead, not a production benchmark.

3. In your handoff or README, fill in this table for each run. Check both `status_counts` for non-200 responses and `transport_error_count` for failures without an HTTP response.

   | Workers | Requests per second | p95 response time (ms) | Errors |
   | --- | --- | --- | --- |
   | 1 | | | |
   | 10 | | | |
   | 20 | | | |
4. Compare the three runs. For example, did requests per second increase, did response time rise, or did errors appear? Briefly explain what changed and, using your observations, what might be slowing the app down.

There is no required performance target. If you have time, improve the app and repeat the measurements; a code change is optional.

**Check:** See [Stage 5 in the testing guide](TESTING.md#stage-5-load).

**Tag:** `stage-5-load`

## 6. Security task

**Goal:** Find and fix a known security issue in a project dependency. You can do this task independently of the other stages.

Find an affected dependency and an authoritative security advisory that identifies the affected and fixed versions. Update its version in `pom.xml` to a compatible fixed version. No Java code is required.

Check the resolved dependency version in your IDE and compare it with the advisory to confirm that the version includes the fix.

In your handoff, name the dependency, its old and new versions, and its scope (for example, test or runtime). Link the advisory and explain whether the affected code is reachable in this project. Do not run an exploit.

**Tag:** `security`

## Hand in your work

Use the [submission guide](SUBMISSION.md) for tags and the final handoff. Briefly explain what works, what remains, how you tested it, and how you used AI or that you did not use it.
