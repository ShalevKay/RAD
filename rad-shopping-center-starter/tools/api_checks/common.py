"""Shared HTTP and assertion helpers for the API checks."""

from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from http.client import HTTPException
import json
import threading
import time
from urllib.error import HTTPError, URLError
from urllib.parse import quote
from urllib.request import Request, urlopen

PRODUCT_FIELDS = ("sku", "model", "family", "name", "description", "imageUrl", "productUrl")


class CheckFailure(Exception):
    pass


class TransportFailure(Exception):
    pass


def require(condition, message):
    if not condition:
        raise CheckFailure(message)


@dataclass
class Response:
    status: int
    body: object
    latency_ms: float


class Api:
    def __init__(self, base_url, timeout):
        self.base_url = base_url.rstrip("/")
        self.timeout = timeout

    def request(self, method, path, payload=None, key=None, binary=False):
        headers = {"Accept": "application/json"}
        data = None
        if payload is not None:
            data = json.dumps(payload).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if key is not None:
            headers["Idempotency-Key"] = key
        request = Request(self.base_url + path, data=data, headers=headers, method=method)
        started = time.perf_counter()
        try:
            response = urlopen(request, timeout=self.timeout)
        except HTTPError as error:
            response = error
        except (URLError, TimeoutError, OSError, HTTPException) as error:
            raise TransportFailure(f"{method} {path}: {error}") from error
        try:
            with response:
                raw = response.read(2_000_001)
                status = response.status
        except (TimeoutError, OSError, HTTPException) as error:
            raise TransportFailure(f"{method} {path}: response read failed: {error}") from error
        require(len(raw) <= 2_000_000, f"{method} {path}: response exceeded checker size limit.")
        if binary:
            body = raw
        else:
            try:
                body = json.loads(raw)
            except (ValueError, UnicodeDecodeError) as error:
                raise CheckFailure(f"{method} {path}: HTTP {status}, expected a JSON response.") from error
        return Response(status, body, (time.perf_counter() - started) * 1000)


def expect_error(response, status):
    require(response.status == status, f"Expected HTTP {status}, got {response.status}: {response.body}")
    body = response.body
    require(isinstance(body, dict), f"HTTP {status} error must be a JSON object.")
    detail = body.get("detail") or body.get("message")
    require(isinstance(detail, str) and detail.strip(), f"HTTP {status} needs a nonempty detail/message.")


def stock(api, sku):
    response = api.request("GET", f"/api/products/{quote(sku, safe='')}/inventory")
    require(response.status == 200, f"Inventory {sku}: HTTP {response.status}: {response.body}")
    require(isinstance(response.body, dict), f"Inventory {sku}: expected an object.")
    require(response.body.get("sku") == sku, f"Inventory response identified the wrong SKU: {response.body}")
    value = response.body.get("available")
    require(type(value) is int and value >= 0, f"Invalid stock for {sku}: {value}")
    return value


def order_payload(sku, quantity=1):
    return {"customerName": "Interview API Check", "items": [{"sku": sku, "quantity": quantity}]}


def normalized_items(items):
    require(isinstance(items, list) and items, "Order items must be a nonempty array.")
    totals = Counter()
    for item in items:
        require(isinstance(item, dict), "Order items must be objects.")
        sku, quantity = item.get("sku"), item.get("quantity")
        require(isinstance(sku, str) and sku.strip(), f"Invalid order item SKU: {item}")
        require(type(quantity) is int and quantity > 0, f"Invalid accepted quantity: {item}")
        totals[sku] += quantity
    return dict(totals)


def accepted_order(response, payload, statuses=(201,)):
    require(response.status in statuses, f"Expected order success {statuses}, got {response.status}: {response.body}")
    body = response.body
    require(isinstance(body, dict), "Accepted order must be a JSON object.")
    identifier = body.get("id")
    require(type(identifier) is int or (isinstance(identifier, str) and identifier.strip()),
            f"Accepted order needs a stable string/integer id: {body}")
    require(body.get("customerName") == payload["customerName"].strip(), "Order customer does not match request.")
    require(normalized_items(body.get("items")) == normalized_items(payload["items"]),
            "Accepted items do not match the requested quantities.")
    return identifier


def product_array(response):
    require(response.status == 200, f"Catalog: expected HTTP 200, got {response.status}: {response.body}")
    require(isinstance(response.body, list), "Catalog must be an array, not a wrapper object.")
    for product in response.body:
        require(isinstance(product, dict), "Each product must be an object.")
        for field in PRODUCT_FIELDS:
            require(isinstance(product.get(field), str) and product[field].strip(),
                    f"Missing or invalid product field {field}: {product}")
        require(type(product.get("available")) is int and product["available"] >= 0, "Invalid product stock.")
    require(len({p["sku"] for p in response.body}) == len(response.body), "Duplicate catalog SKUs.")
    return response.body


def parallel_orders(api, payload, count, key=None):
    ready = threading.Barrier(count + 1, timeout=30)

    def send():
        ready.wait()
        return api.request("POST", "/api/orders", payload, key=key)

    with ThreadPoolExecutor(max_workers=count) as pool:
        futures = [pool.submit(send) for _ in range(count)]
        ready.wait()
        return [future.result() for future in futures]
