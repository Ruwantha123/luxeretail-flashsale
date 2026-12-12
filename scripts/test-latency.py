# Modest read-only test. Use only your own authorized deployment.
import argparse
import concurrent.futures
import math
import time
import urllib.request

parser = argparse.ArgumentParser()
parser.add_argument("api_url")
args = parser.parse_args()
url = args.api_url.rstrip("/") + "/inventory/BAG-01"

def request(_):
    start = time.perf_counter()
    try:
        with urllib.request.urlopen(url, timeout=15) as response:
            response.read()
            return (time.perf_counter() - start) * 1000, response.status
    except Exception as exc:
        print("Request failed:", exc)
        return (time.perf_counter() - start) * 1000, 0

with concurrent.futures.ThreadPoolExecutor(max_workers=5) as pool:
    results = list(pool.map(request, range(20)))
times = sorted(t for t, status in results if status == 200)
print("Successful:", len(times), "/ 20")
if times:
    print("p95 successful response:", round(times[math.ceil(.95 * len(times)) - 1]), "ms")
print("Errors:", 20 - len(times))
