"""Load API checks."""

from collections import Counter
from concurrent.futures import ThreadPoolExecutor
import json
import math
import time
from .common import Response, TransportFailure, require

SCENARIOS = [("load", "Measure catalog throughput, p95 latency and errors")]


def check_load(api, count, workers):
    def sample(_):
        try:
            return api.request("GET", "/api/products")
        except TransportFailure as error:
            return error

    started = time.perf_counter()
    with ThreadPoolExecutor(max_workers=workers) as pool:
        outcomes = list(pool.map(sample, range(count)))
    elapsed = time.perf_counter() - started
    responses = [outcome for outcome in outcomes if isinstance(outcome, Response)]
    errors = [str(outcome) for outcome in outcomes if isinstance(outcome, TransportFailure)]
    latencies = sorted(response.latency_ms for response in responses)
    statuses = Counter(response.status for response in responses)
    print(json.dumps({
        "requests": count,
        "workers": workers,
        "elapsed_seconds": round(elapsed, 3),
        "http_responses": len(responses),
        "throughput_requests_per_second": round(len(responses) / elapsed, 2),
        "p95_latency_ms": round(latencies[math.ceil(0.95 * len(latencies)) - 1], 2) if latencies else None,
        "status_counts": dict(sorted(statuses.items())),
        "transport_error_count": len(errors),
        "transport_error_examples": errors[:3],
        "measurement": "Client-observed, including HTTP/client overhead; not a production benchmark.",
    }, indent=2))
    require(not errors and all(response.status == 200 for response in responses),
            "Load run contained HTTP/transport errors; inspect counts above.")
