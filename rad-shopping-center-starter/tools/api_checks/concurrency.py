"""Concurrency API checks."""

from .common import accepted_order, expect_error, order_payload, parallel_orders, require, stock

SCENARIOS = [
    ("stock", "Required initial stock: exactly 5 units"),
    ("requests", "Send simultaneous one-unit orders"),
    ("responses", "Validate successful orders and stock-conflict responses"),
    ("counts", "Exactly 5 successful orders with different IDs"),
    ("remaining", "Final stock is zero"),
]


def check_concurrency(api, count, progress=None):
    def step(name):
        if progress is not None:
            progress(name)

    step("stock")
    sku = "ETX-2i-400G"
    before = stock(api, sku)
    require(before == 5, f"concurrency requires exactly 5 units of {sku}; found {before}. No automatic reset.")
    require(count > 5, "Use more than 5 concurrent orders to test a stock conflict.")
    payload = order_payload(sku)
    step("requests")
    responses = parallel_orders(api, payload, count)
    step("responses")
    successes = []
    for response in responses:
        if response.status == 201:
            successes.append(accepted_order(response, payload))
        else:
            expect_error(response, 409)
    step("counts")
    require(len(successes) == 5, f"Expected 5 accepted orders, got {len(successes)}.")
    require(len(set(successes)) == 5, "Distinct concurrent orders need distinct order ids.")
    step("remaining")
    require(stock(api, sku) == 0, "Expected zero remaining units.")
    if progress is None:
        print(f"PASS concurrency: 5 accepted, {count - 5} stock conflicts, zero remaining units.")
        print("Also verify exactly 5 persisted orders and no partial item rows in PostgreSQL.")
