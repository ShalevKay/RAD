"""Catalog API checks."""

from urllib.parse import quote, urlencode
from .common import PRODUCT_FIELDS, expect_error, product_array, require, stock

SCENARIOS = [
    ("catalog", "Catalog: 41 products, 7 families, valid fields and stock"),
    ("query", "Search by SKU, ignoring case"),
    ("family", "Filter by family, ignoring case"),
    ("combined", "Combined search and family filters"),
    ("no_match", "Search with no matching products"),
    ("blank", "Blank search and family filters"),
    ("detail", "Product details match the catalog"),
    ("inventory", "Inventory matches the catalog"),
    ("unknown_product", "Unknown product returns 404"),
    ("unknown_inventory", "Inventory for unknown product returns 404"),
    ("images", "All 41 bundled product images are valid PNGs"),
]


def check_catalog(api, progress=None):
    def step(name):
        if progress is not None:
            progress(name)

    step("catalog")
    products = product_array(api.request("GET", "/api/products"))
    require(len(products) == 41, f"Expected 41 seeded products, got {len(products)}.")
    require(len({p["family"] for p in products}) == 7, "Expected seven seeded categories.")
    first = products[0]
    query = first["sku"].swapcase()
    family = first["family"].swapcase()
    for name, filters in (("query", {"query": query}), ("family", {"family": family}),
                          ("combined", {"query": query, "family": family}),
                          ("no_match", {"query": "__no_matching_product__"}),
                          ("blank", {"query": " ", "family": " "})):
        step(name)
        expected = set()
        for product in products:
            text = " ".join(product[field] for field in ("sku", "model", "name", "description")).lower()
            search, category = filters.get("query", "").strip().lower(), filters.get("family", "").strip().lower()
            if (not search or search in text) and (not category or product["family"].lower() == category):
                expected.add(product["sku"])
        actual = product_array(api.request("GET", "/api/products?" + urlencode(filters)))
        require({p["sku"] for p in actual} == expected, f"Incorrect search/filter results for {filters}.")
    sku = first["sku"]
    step("detail")
    detail = api.request("GET", f"/api/products/{quote(sku, safe='')}")
    require(detail.status == 200 and isinstance(detail.body, dict)
            and all(detail.body.get(field) == first[field] for field in (*PRODUCT_FIELDS, "available")),
            "Product detail must match its catalog entry.")
    step("inventory")
    require(stock(api, sku) == first["available"], "Catalog and inventory disagree.")
    for name, suffix in (("unknown_product", ""), ("unknown_inventory", "/inventory")):
        step(name)
        expect_error(api.request("GET", "/api/products/__unknown_sku__" + suffix), 404)
    step("images")
    for product in products:
        path = product["imageUrl"]
        require(path.startswith("/images/") and not path.startswith("//"), "Use bundled image URLs.")
        image = api.request("GET", path, binary=True)
        require(image.status == 200 and image.body.startswith(b"\x89PNG\r\n\x1a\n"),
                f"Bundled PNG missing or invalid: {path}")
    if progress is None:
        print("PASS catalog: 41 products, filters, detail, inventory, errors, and images.")
