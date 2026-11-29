#!/usr/bin/env python3
"""Bounded black-box checks for the interview API; no third-party packages."""

import argparse
import os
from pathlib import Path
import sys
from urllib.parse import urlsplit

# Also support import by the interviewer tools outside this directory.
tools_dir = str(Path(__file__).resolve().parent)
if tools_dir not in sys.path:
    sys.path.insert(0, tools_dir)

from api_checks import catalog, concurrency, idempotency, load, orders
from api_checks.common import (Api, CheckFailure, Response, TransportFailure, accepted_order,
                               expect_error, normalized_items, order_payload, parallel_orders,
                               product_array, require, stock)

check_catalog = catalog.check_catalog
check_orders = orders.check_orders
check_concurrency = concurrency.check_concurrency
check_idempotency = idempotency.check_idempotency
check_load = load.check_load


def run_load(api, args, progress):
    progress("load")
    check_load(api, args.requests, args.workers)


STAGE_SUITES = {
    "catalog": [(catalog.SCENARIOS, lambda api, args, progress: check_catalog(api, progress=progress))],
    "orders": [(orders.SCENARIOS, lambda api, args, progress: check_orders(api, progress=progress))],
    "concurrency": [(concurrency.SCENARIOS, lambda api, args, progress: check_concurrency(api, args.requests, progress=progress))],
    "idempotency": [(idempotency.SCENARIOS, lambda api, args, progress: check_idempotency(api, args.requests, progress=progress))],
    "load": [(load.SCENARIOS, run_load)],
}
SCENARIO_NAMES = {mode: [scenario for scenarios, _ in suites for scenario in scenarios]
                  for mode, suites in STAGE_SUITES.items()}


def positive_integer(value):
    number = int(value)
    if number < 1:
        raise argparse.ArgumentTypeError("must be a positive integer")
    return number


class ConsoleReport:
    def __init__(self, mode):
        self.scenarios = [scenario for scenarios, _ in STAGE_SUITES[mode] for scenario in scenarios]
        if len({key for key, _ in self.scenarios}) != len(self.scenarios):
            raise ValueError(f"Duplicate scenario IDs in {mode}")
        self.current = -1
        self.passed = 0

    def progress(self, name):
        next_index = self.current + 1
        if next_index >= len(self.scenarios) or self.scenarios[next_index][0] != name:
            raise RuntimeError(f"Unexpected check sequence: {name}")
        if self.current >= 0:
            self.passed += 1
            print(f"[PASS] {self.scenarios[self.current][1]}")
        self.current = next_index

    def finish(self, error=None, transport=False):
        failed = 0
        if self.current >= 0:
            name = self.scenarios[self.current][1]
            if error is None:
                self.passed += 1
                print(f"[PASS] {name}")
            elif transport:
                print(f"[NOT TESTED] {name}: {error}")
            else:
                failed = 1
                print(f"[FAIL] {name}: {error}")
        elif error is not None:
            print(f"Checker could not start: {error}", file=sys.stderr)
        remaining = self.scenarios[self.current + 1:]
        for _, name in remaining:
            print(f"[NOT TESTED] {name}")
        not_tested = len(remaining) + (1 if transport and self.current >= 0 else 0)
        print(f"\nSummary: {self.passed} passed, {failed} failed, {not_tested} not tested.")
        if self.current < 0 and error is None:
            raise RuntimeError("The checker did not start any scenarios.")
        return 0 if error is None and not remaining else 1


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default=os.environ.get("API_BASE_URL", "http://localhost:9150"))
    parser.add_argument("--timeout", type=float, default=10, help="Per-request timeout in seconds (0-60).")
    modes = parser.add_subparsers(dest="mode", required=True)
    modes.add_parser("catalog", help="Read-only catalog, filters, stock, and image checks.")
    modes.add_parser("orders", help="Writes: validation and order checks.").add_argument("--allow-writes", action="store_true")
    concurrent = modes.add_parser("concurrency", help="Writes: contend for exactly 5 seeded units.")
    concurrent.add_argument("--allow-writes", action="store_true")
    concurrent.add_argument("--requests", type=positive_integer, default=20)
    retries = modes.add_parser("idempotency", help="Writes: concurrent/repeated keys and conflicts.")
    retries.add_argument("--allow-writes", action="store_true")
    retries.add_argument("--requests", type=positive_integer, default=10)
    load = modes.add_parser("load", help="Bounded read-only load measurement.")
    load.add_argument("--requests", type=positive_integer, default=100)
    load.add_argument("--workers", type=positive_integer, default=10)
    args = parser.parse_args(argv)
    url = urlsplit(args.base_url)
    if url.scheme not in ("http", "https") or not url.netloc or url.query or url.fragment:
        parser.error("--base-url must be an http(s) URL without query/fragment.")
    if not 0 < args.timeout <= 60:
        parser.error("--timeout must be greater than zero and at most 60 seconds.")
    if args.mode in ("orders", "concurrency", "idempotency") and not args.allow_writes:
        parser.error("This check creates orders and consumes stock. Pass --allow-writes for disposable exercise data.")
    if args.mode in ("concurrency", "idempotency") and not 2 <= args.requests <= 64:
        parser.error("Concurrent write checks need between 2 and 64 requests.")
    if args.mode == "load" and (args.requests > 2000 or args.workers > 64):
        parser.error("Bounded checker limits: 2000 requests and 64 workers.")
    api = Api(args.base_url, args.timeout)
    report = ConsoleReport(args.mode)
    try:
        for _, run_suite in STAGE_SUITES[args.mode]:
            run_suite(api, args, report.progress)
    except CheckFailure as error:
        return report.finish(error)
    except TransportFailure as error:
        return report.finish(error, transport=True)
    return report.finish()


if __name__ == "__main__":
    sys.exit(main())
