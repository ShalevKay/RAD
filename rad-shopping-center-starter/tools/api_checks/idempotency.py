"""Idempotency API checks."""

import uuid
from .common import accepted_order, expect_error, order_payload, parallel_orders, require, stock

SCENARIOS = [
    ("stock", "Required initial stock: at least 2 units"),
    ("requests", "Send concurrent retries with the same key"),
    ("replay", "Replay returns the same order and deducts stock once"),
    ("conflict", "Changed payload with the same key returns 409"),
    ("fresh", "New key creates a new order"),
]


def check_idempotency(api, count, progress=None):
    def step(name):
        if progress is not None:
            progress(name)

    step("stock")
    sku = "MiNID"
    before = stock(api, sku)
    require(before >= 2, f"idempotency needs >=2 units of {sku}; found {before}.")
    payload = order_payload(sku)
    key = "check-" + str(uuid.uuid4())
    step("requests")
    responses = parallel_orders(api, payload, count, key)
    identifiers = [accepted_order(response, payload, (200, 201)) for response in responses]
    step("replay")
    replay = accepted_order(api.request("POST", "/api/orders", payload, key=key), payload, (200, 201))
    require(all(identifier == replay for identifier in identifiers), "Replays returned different orders.")
    require(stock(api, sku) == before - 1, "Replayed key deducted stock more or less than once.")
    step("conflict")
    expect_error(api.request("POST", "/api/orders", order_payload(sku, 2), key=key), 409)
    require(stock(api, sku) == before - 1, "Conflicting retry payload changed inventory.")
    step("fresh")
    fresh_id = accepted_order(api.request("POST", "/api/orders", payload, key="check-" + str(uuid.uuid4())), payload)
    require(fresh_id != replay, "A fresh key must create a new intended order.")
    require(stock(api, sku) == before - 2, "A fresh order did not deduct exactly one more unit.")
    if progress is None:
        print(f"PASS idempotency: {count} concurrent retries plus replay created one order; conflict rejected; fresh key created another.")
        print("Add tests for normalized payloads, failed-attempt key reuse, and database persistence.")
