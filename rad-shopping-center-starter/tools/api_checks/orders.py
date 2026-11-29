"""Orders API checks."""

from .common import accepted_order, expect_error, order_payload, require, stock

SCENARIOS = [
    ("stock", "Required initial stock"),
    ("invalid_0", "Reject empty order"),
    ("invalid_1", "Reject blank customer name"),
    ("invalid_2", "Reject customer name longer than 160 characters"),
    ("invalid_3", "Reject empty items"),
    ("invalid_4", "Reject item without SKU"),
    ("invalid_5", "Reject zero quantity"),
    ("invalid_6", "Reject negative quantity"),
    ("invalid_7", "Reject fractional quantity"),
    ("invalid_8", "Reject quantity above integer limit"),
    ("invalid_9", "Reject duplicate quantities exceeding integer limit"),
    ("unknown_rollback", "Unknown product: reject whole order without changing stock"),
    ("stock_rollback", "Insufficient stock: reject whole order without changing stock"),
    ("invalid_stock", "Invalid requests leave stock unchanged"),
    ("successful", "Successful order deducts one unit"),
    ("duplicate", "Duplicate SKU quantities are combined"),
]


def check_orders(api, progress=None):
    def step(name):
        if progress is not None:
            progress(name)

    step("stock")
    sku, other = "ETX-2i-100G", "ETX-2i-400G"
    before, other_before = stock(api, sku), stock(api, other)
    require(before >= 4, f"orders needs >=4 units of {sku}; found {before}. Restore exercise fixtures deliberately.")
    invalid = [
        {},
        {"customerName": " ", "items": [{"sku": sku, "quantity": 1}]},
        {"customerName": "x" * 161, "items": [{"sku": sku, "quantity": 1}]},
        {"customerName": "Check", "items": []},
        {"customerName": "Check", "items": [{"quantity": 1}]},
    ]
    invalid.extend(order_payload(sku, quantity) for quantity in (0, -1, 1.5, 2_147_483_648))
    overflow = order_payload(sku, 2_147_483_647)
    overflow["items"].append({"sku": sku, "quantity": 1})
    invalid.append(overflow)
    for index, payload in enumerate(invalid):
        step(f"invalid_{index}")
        expect_error(api.request("POST", "/api/orders", payload), 400)
    for name, tail, status in (("unknown_rollback", {"sku": "__unknown_sku__", "quantity": 1}, 404),
                               ("stock_rollback", {"sku": other, "quantity": other_before + 1}, 409)):
        step(name)
        payload = order_payload(sku)
        payload["items"].append(tail)
        expect_error(api.request("POST", "/api/orders", payload), status)
        require(stock(api, sku) == before and stock(api, other) == other_before,
                "A rejected multi-item order changed inventory.")
    step("invalid_stock")
    require(stock(api, sku) == before, "Invalid input changed inventory.")
    step("successful")
    payload = order_payload(sku)
    first_id = accepted_order(api.request("POST", "/api/orders", payload), payload)
    require(stock(api, sku) == before - 1, "Successful order did not deduct exactly one unit.")
    step("duplicate")
    payload["items"].append({"sku": sku, "quantity": 2})
    second_id = accepted_order(api.request("POST", "/api/orders", payload), payload)
    require(first_id != second_id, "Two independent orders received the same id.")
    require(stock(api, sku) == before - 4, "Duplicate SKU quantities were not combined correctly.")
    if progress is None:
        print("PASS orders: validation, API-visible rollback, order responses, duplicate SKU quantities.")
        print("Also verify persisted order/item rows and rollback with your own integration tests.")
