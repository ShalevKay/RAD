# API quick reference

[Home](../README.md) | [Your tasks](ASSIGNMENT.md) | [Testing](TESTING.md)

Return JSON and keep the supplied UI compatible. A **SKU** (Stock Keeping Unit) is an identifier used to track a product in inventory. In this exercise, for example, `ETX-2i-400G` is a SKU; it is not necessarily a real RAD ordering code.

Examples use the seeded database. Stock changes after orders, and order IDs are illustrative.

## Stage 1: Catalog and inventory

```text
GET /api/products?query=&family=
GET /api/products/{sku}
GET /api/products/{sku}/inventory
```

The list returns a JSON array, not a paginated wrapper. With no filters, return all products. `query` matches SKU, model, name, or description by case-insensitive substring; `family` matches a category exactly, ignoring case. Apply both when present. Blank filters are ignored; no matches returns `200` and `[]`.

### List and filter products

Examples of requests:

```http
GET /api/products
GET /api/products?query=minid
GET /api/products?family=Smart%20SFPs
GET /api/products?query=minid&family=Smart%20SFPs
```

The last request returns **200 OK** and a JSON array:

```json
[
  {
    "sku": "MiNID",
    "model": "MiNID",
    "family": "Smart SFPs",
    "name": "MiNID Miniature L2/L3 Network Interface Device",
    "description": "RAD's MiNID miniature programmable network interface device (NID) with OAM, L2/L3 PM, & network functions virtualization to enhance networks.",
    "imageUrl": "/images/minid.png",
    "productUrl": "https://www.rad.com/product/smart-sfps/minid-miniature-l2-l3-network-interface-device/",
    "available": 41
  }
]
```

For example, `GET /api/products?query=no-such-product` returns **200 OK** and `[]`.

### Product details

Request: `GET /api/products/ETX-2i-400G`

Response: **200 OK**

```json
{
  "sku": "ETX-2i-400G",
  "model": "ETX-2i-400G",
  "family": "Carrier Ethernet Access Devices and Routers",
  "name": "ETX-2i-400G Carrier Ethernet Demarcation and Aggregation Device",
  "description": "ETX-2i-400G delivers 400G Carrier Ethernet connectivity for high performance AI networks and DCI. Improve latency, bandwidth, scalability.",
  "imageUrl": "/images/etx-2i-400g.png",
  "productUrl": "https://www.rad.com/product/ethernet-access-devices-routers/etx-2i-400g-ethernet-demarcation-and-aggregation-device/",
  "available": 5
}
```

### Inventory

Request: `GET /api/products/ETX-2i-400G/inventory`

Response: **200 OK**

```json
{ "sku": "ETX-2i-400G", "available": 5 }
```

You may include `version`. For either details or inventory, an unknown SKU returns **404 Not Found**, for example `{"detail":"Product not found."}`.

## Stage 2: Orders

Request: `POST /api/orders` with `Content-Type: application/json`

```json
{
  "customerName": "Northstar Networks",
  "items": [
    { "sku": "ETX-2i-100G", "quantity": 2 },
    { "sku": "ETX-2i-400G", "quantity": 1 }
  ]
}
```

Trim the customer name; require 1-160 characters. Require at least one item, a nonblank SKU and a whole-number quantity from 1 to 2,147,483,647. Sum duplicate SKU quantities before checking stock; reject totals above that limit.

Return `201` with a stable string or integer `id`, the customer name, and accepted items. Persist orders and items using the supplied entities and tables. An accepted order deducts stock; a rejected order leaves no order, items, or stock changes.

Example response: **201 Created**

```json
{
  "id": 101,
  "customerName": "Northstar Networks",
  "items": [
    { "sku": "ETX-2i-100G", "quantity": 2 },
    { "sku": "ETX-2i-400G", "quantity": 1 }
  ]
}
```

On a fresh database, stock becomes 12 and 4 respectively. A request for more units than available returns **409 Conflict**, for example `{"detail":"Insufficient stock."}`, without changing either stock value.

| Status | When |
| --- | --- |
| `400` | Malformed JSON or invalid customer, items, or quantity |
| `404` | Unknown SKU |
| `409` | Insufficient stock; in stage 4, also a conflicting retry key |

Errors must include a nonempty `detail` or `message`, for example `{"detail":"Insufficient stock."}`. Do not expose credentials or stack traces.

## Stage 3: Concurrent orders

Use the stage 2 order endpoint and response contract. Make sure simultaneous orders cannot oversell stock; see [task 3](ASSIGNMENT.md#3-concurrent-orders).

**Example:** Starting with 5 units of `ETX-2i-400G`, 20 clients send this request simultaneously, without retry keys:

```http
POST /api/orders
Content-Type: application/json

{"customerName":"Example","items":[{"sku":"ETX-2i-400G","quantity":1}]}
```

Five responses are **201 Created**, each with a different order ID; the other 15 are **409 Conflict**, for example `{"detail":"Insufficient stock."}`. A subsequent `GET /api/products/ETX-2i-400G/inventory` returns **200 OK** and `{"sku":"ETX-2i-400G","available":0}`.

## Stage 4: Safe retries

`Idempotency-Key` is optional, nonblank, opaque, and at most 100 characters. Requests without it still work.

The same key and equivalent payload return the original order `id` with `200` or `201`, with no additional writes. Payloads are equivalent when the trimmed customer and combined SKU quantities match, regardless of item order. Reusing the key with different content returns `409`; a new key means a new order. Validation or stock failures do not permanently reserve a key.

**Example request:**

```http
POST /api/orders
Content-Type: application/json
Idempotency-Key: order-123

{"customerName":"Example","items":[{"sku":"MiNID","quantity":1}]}
```

First response: **201 Created**

```json
{"id":102,"customerName":"Example","items":[{"sku":"MiNID","quantity":1}]}
```

Sending the same request and key again returns **200 OK** or **201 Created** with the same order ID (`102`) and no further stock deduction. Sending the same key with `quantity: 2` returns **409 Conflict**, for example `{"detail":"Idempotency key already used for a different request."}`.

## Stage 5: Observe load

This stage adds no API endpoint. The supplied checker repeatedly calls `GET /api/products`. For example, with the app running in the IDE, from the project root on Windows:

```powershell
.\check-api.ps1 -Stage 5 -Requests 100 -Workers 10
```

Example measurement excerpt (illustrative, not a performance target; the checker also prints a result and summary):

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

Add `-Docker` if the app runs in Docker Compose. Repeat with 1 and 20 workers; see the [testing guide](TESTING.md).

## Stage 6: Security task

This independent task adds no API endpoint. See [task 6](ASSIGNMENT.md#6-security-task).
