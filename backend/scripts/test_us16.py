"""US-16 integration test. Run ONLY on an isolated seeded MySQL test database.
Requires Python 3 standard library, mysql CLI, and merged US-11 + US-16
+ financial documents backend. Creates and cancels two test transactions;
their immutable rows and audit logs remain in the disposable DB.
"""
import argparse
from decimal import Decimal
import getpass
import http.cookiejar
import json
import os
import shlex
import subprocess
import urllib.error
import urllib.parse
import urllib.request
import uuid

p = argparse.ArgumentParser(description=__doc__)
p.add_argument("--base", default="http://localhost:8080/api")
p.add_argument("--db", required=True)
p.add_argument("--mysql", default="mysql")
p.add_argument("--mysql-args", default=os.getenv("BLUEMOON_MYSQL_ARGS", "--login-path=bluemoon-test"))
p.add_argument("--password", default=os.getenv("BLUEMOON_TEST_PASSWORD"))
p.add_argument("--confirm-disposable-db", action="store_true")
a = p.parse_args()
if not a.confirm_disposable_db or not a.db.endswith("_test"):
    p.error("Use a dedicated *_test database and --confirm-disposable-db; never use shared/production data.")
if not __debug__:
    p.error("Do not run with python -O (assertions must be enabled).")
if urllib.parse.urlsplit(a.base).hostname not in ("localhost", "127.0.0.1", "::1"):
    p.error("This mutating integration test is for localhost only.")
password = a.password or getpass.getpass("Seed account password: ")
ROUTE = "/financial-statistics"

def sql(query):
    result = subprocess.run(
        [a.mysql, *shlex.split(a.mysql_args), "--database=" + a.db,
         "--default-character-set=utf8mb4", "--batch", "--skip-column-names", "--raw", "-e", query],
        check=True, capture_output=True, text=True, encoding="utf-8")
    return result.stdout.strip()

def numbers(query):
    return tuple(Decimal(v) for v in sql(query).split("\t"))

class Client:
    def __init__(self):
        self.cookies = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies))
        self.csrf = None

    def call(self, method, path, body=None, key=None, expected=200, code=None, csrf=True):
        headers = {"Accept": "application/json"}
        if body is not None:
            headers["Content-Type"] = "application/json"
        if csrf and self.csrf and method != "GET":
            headers[self.csrf[0]] = self.csrf[1]
        if key is not None:
            headers["Idempotency-Key"] = key
        data = None if body is None else json.dumps(body).encode("utf-8")
        req = urllib.request.Request(a.base.rstrip("/") + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(req, timeout=60) as res:
                status, raw = res.status, res.read()
        except urllib.error.HTTPError as ex:
            status, raw = ex.code, ex.read()
        try:
            result = json.loads(raw, parse_float=Decimal)
        except (ValueError, UnicodeDecodeError):
            result = {}
        assert status == expected, (method, path, status, "expected", expected, result)
        if code:
            assert result.get("code") == code, (path, result, code)
        print("PASS", method, path, status, result.get("code", ""), flush=True)
        return result

    def token(self):
        result = self.call("GET", "/auth/csrf")
        self.csrf = (result["headerName"], result["token"])
        assert any(cookie.name == "XSRF-TOKEN" and cookie.value == self.csrf[1] for cookie in self.cookies), "CSRF cookie/token mismatch"
        return self.csrf

    def login(self, username, verify_rotation=False):
        old = self.token()
        self.call("POST", "/auth/login", {"username": username, "password": password})
        assert any(cookie.name == "JSESSIONID" for cookie in self.cookies), "Missing session cookie"
        if verify_rotation:
            assert any(cookie.name == "XSRF-TOKEN" and cookie.value != old[1] for cookie in self.cookies), "Login did not rotate token"
            # Old header + new cookie is rejected, but no payment or logout is executed.
            self.call("POST", "/auth/logout", expected=403, code="CSRF_INVALID")
        assert self.token() != old, "CSRF token was not refreshed"

def get_values(client, filters):
    suffix = "?" + urllib.parse.urlencode(filters) if filters else ""
    r = client.call("GET", ROUTE + suffix)
    assert r["currency"] == "VND", r
    values = (r["mandatory"]["amountDue"], r["mandatory"]["paidAmount"],
              r["mandatory"]["remainingAmount"], r["voluntary"]["totalAmount"])
    assert all(isinstance(v, (int, Decimal)) and not isinstance(v, bool) for v in values), r
    due, paid, remaining, voluntary = tuple(Decimal(v) for v in values)
    assert remaining == due - paid and min(due, paid, remaining, voluntary) >= 0, r
    return due, paid, remaining, voluntary

def oracle(filters):
    # Independent reconciliation: sum actual uncancelled payment rows, NOT the
    # application's cached so_tien_da_thu_noi_bo. Separate due from payments so
    # one receivable with multiple transactions is not double-counted.
    fields = {"householdId": "id_ho", "feeId": "id_khoan_thu", "periodId": "id_ky_thu"}
    def where(alias):
        return "".join(f" AND {alias}.{fields[k]}={int(v)}" for k, v in filters.items())
    d, paid, v = numbers(f"""
        SELECT
          (SELECT COALESCE(SUM(r.so_tien_phai_thu),0)
           FROM khoan_phai_thu r JOIN khoan_thu f ON f.id_khoan_thu=r.id_khoan_thu
           WHERE f.loai_khoan_thu='BAT_BUOC' {where('r')}),
          (SELECT COALESCE(SUM(t.so_tien),0)
           FROM giao_dich_thu t JOIN khoan_phai_thu r ON r.id_khoan_phai_thu=t.id_khoan_phai_thu
           JOIN khoan_thu f ON f.id_khoan_thu=r.id_khoan_thu
           LEFT JOIN huy_giao_dich c ON c.id_giao_dich=t.id_giao_dich
           WHERE f.loai_khoan_thu='BAT_BUOC' AND c.id_giao_dich IS NULL {where('r')}),
          (SELECT COALESCE(SUM(t.so_tien),0)
           FROM giao_dich_thu t JOIN khoan_thu f ON f.id_khoan_thu=t.id_khoan_thu
           LEFT JOIN huy_giao_dich c ON c.id_giao_dich=t.id_giao_dich
           WHERE f.loai_khoan_thu='TU_NGUYEN' AND t.id_khoan_phai_thu IS NULL
             AND c.id_giao_dich IS NULL {where('t')})
        """)
    return d, paid, d - paid, v

# Seed IDs from 02_bluemoon_seed_mvp.sql. Positive but nonexistent references
# are treated as empty query results; malformed/nonpositive IDs are invalid.
scopes = [{}, {"householdId": 1}, {"householdId": 3}, {"householdId": 4},
          {"feeId": 1}, {"feeId": 2}, {"periodId": 1}, {"periodId": 2}, {"periodId": 3},
          {"householdId": 1, "feeId": 1}, {"householdId": 1, "periodId": 3},
          {"feeId": 1, "periodId": 2}, {"feeId": 2, "periodId": 3},
          {"householdId": 1, "feeId": 1, "periodId": 2},
          {"householdId": 1, "feeId": 2, "periodId": 3},
          {"householdId": 3, "feeId": 1, "periodId": 1},
          {"feeId": 2, "periodId": 2},
          {"householdId": 4, "feeId": 2, "periodId": 3}]
def snapshot(client, label, filters=scopes):
    values = []
    for f in filters:
        actual, expected = get_values(client, f), oracle(f)
        assert actual == expected, (label, f, "API", actual, "DB", expected)
        values.append(actual)
    print("PASS", label, "API totals equal independent DB totals", values[0], flush=True)
    return values

def check_delta(before, after, transaction_scope, delta):
    for f, initial, current in zip(scopes, before, after):
        matches = all(transaction_scope.get(k) == v for k, v in f.items())
        expected = tuple(x + y for x, y in zip(initial, delta)) if matches else initial
        assert current == expected, (f, current, expected)

assert sql("SELECT DATABASE()") == a.db
assert sql("SELECT CONCAT(id_ho,':',id_khoan_thu,':',id_ky_thu) FROM khoan_phai_thu WHERE id_khoan_phai_thu=2") == "1:1:2", "Expected seeded receivable #2"
assert sql("SELECT trang_thai FROM ky_thu WHERE id_ky_thu=3") == "DANG_THU", "Seed voluntary period #3 must be OPEN"
remaining = numbers("SELECT so_tien_phai_thu-so_tien_da_thu_noi_bo FROM khoan_phai_thu WHERE id_khoan_phai_thu=2")[0]
assert remaining >= 1, "Seed receivable #2 has no unpaid balance"
m = int(min(remaining, Decimal(12345)))
v = 23456
Client().call("GET", ROUTE, expected=401, code="UNAUTHENTICATED")
admin = Client()
admin.login("admin", verify_rotation=True)
collector = Client()
collector.login("thuphi01")
resident = Client()
resident.login("qlcudan01")
resident.call("GET", ROUTE, expected=403, code="FORBIDDEN")
print("PASS authenticated GET does not need CSRF header; login rotates token (stale token rejected)", flush=True)

# Read-only sanity check against the most recent transaction in the intended
# database, then reconcile all baseline totals BEFORE making financial writes.
marker_id, marker_code = sql("SELECT id_giao_dich,ma_giao_dich FROM giao_dich_thu ORDER BY id_giao_dich DESC LIMIT 1").split("\t")
marker = admin.call("GET", f"/transactions/{int(marker_id)}/receipt")
assert marker["transactionCode"] == marker_code, "Backend may be connected to a DIFFERENT database; abort before writes."
def business_counts():
    return numbers("SELECT (SELECT COUNT(*) FROM giao_dich_thu), (SELECT COUNT(*) FROM huy_giao_dich), "
                   "(SELECT COUNT(*) FROM khoan_phai_thu), (SELECT COUNT(*) FROM audit_logs), "
                   "(SELECT COALESCE(SUM(so_tien_da_thu_noi_bo),0) FROM khoan_phai_thu)")

before_get = business_counts()
baseline = snapshot(admin, "baseline")
assert get_values(collector, {}) == baseline[0], "REPORT_VIEW collector result differs"
for f in ({"householdId": 9223372036854775807}, {"feeId": 9223372036854775807},
          {"periodId": 9223372036854775807}, {"feeId": 2, "periodId": 2}):
    assert oracle(f) == (0, 0, 0, 0), ("Fixture is not empty", f)
    assert get_values(admin, f) == (0, 0, 0, 0), f
print("PASS zero totals for empty filters", flush=True)
for field in ("householdId", "feeId", "periodId"):
    for invalid in ("", " ", "0", "-1", "abc", "1.5", "1e3", "9223372036854775808"):
        query = urllib.parse.urlencode({field: invalid})
        err = admin.call("GET", ROUTE + "?" + query, expected=400, code="VALIDATION_ERROR")
        assert field in err["fieldErrors"], err
mixed = admin.call("GET", ROUTE + "?householdId=abc&feeId=-1&periodId=", expected=400, code="VALIDATION_ERROR")
assert set(mixed["fieldErrors"]) == {"householdId", "feeId", "periodId"}, mixed
print("PASS invalid filter IDs: empty, whitespace, 0, negative, nonnumeric, fractional, exponent, overflow", flush=True)

assert business_counts() == before_get, "Statistics GET must not mutate financial or audit data"
print("PASS statistics GET is read-only", flush=True)

# Check exact deltas in ALL scopes after payment and cancellation.
def key():
    return str(uuid.uuid4())

def verify_written(tx, request_id, expected_receivable):
    tid = int(tx["id"])
    result = sql(f"SELECT request_id,COALESCE(CAST(id_khoan_phai_thu AS CHAR),'NULL') FROM giao_dich_thu WHERE id_giao_dich={tid}")
    assert result == f"{request_id}\t{expected_receivable}", "Transaction not in intended DB (or wrong type): " + result
    return tid

def cancel(tid):
    admin.call("POST", f"/transactions/{tid}/cancellations", {"reason": "US16 statistics integration test"}, expected=201)
    assert numbers(f"SELECT COUNT(*) FROM huy_giao_dich WHERE id_giao_dich={tid}") == (Decimal(1),)

mk = key()
mandatory = admin.call("POST", "/transactions",
                       {"receivableId": 2, "amount": m, "paymentMethod": "CASH", "requestId": mk}, expected=201)
mid = verify_written(mandatory, mk, "2")
mscope = {"householdId": 1, "feeId": 1, "periodId": 2}
vscope = {"householdId": 1, "feeId": 2, "periodId": 3}
after_m = snapshot(admin, "after mandatory payment")
check_delta(baseline, after_m, mscope, (0, m, -m, 0))
vk = key()
voluntary = admin.call("POST", "/voluntary-contributions",
                      {**vscope, "amount": v, "paymentMethod": "CASH", "note": "US16 integration test"},
                      key=vk, expected=201)
vid = verify_written(voluntary, vk, "NULL")
after_v = snapshot(admin, "after voluntary contribution")
check_delta(after_m, after_v, vscope, (0, 0, 0, v))
cancel(mid)
after_mc = snapshot(admin, "after mandatory cancellation")
check_delta(after_v, after_mc, mscope, (0, -m, m, 0))
cancel(vid)
after_vc = snapshot(admin, "after voluntary cancellation")
check_delta(after_mc, after_vc, vscope, (0, 0, 0, -v))
assert after_vc == baseline, "All statistics must return to baseline after both cancellations"
assert numbers("SELECT COUNT(*) FROM khoan_phai_thu r WHERE r.so_tien_da_thu_noi_bo <> "
               "(SELECT COALESCE(SUM(t.so_tien),0) FROM giao_dich_thu t WHERE t.id_khoan_phai_thu=r.id_khoan_phai_thu "
               "AND NOT EXISTS (SELECT 1 FROM huy_giao_dich c WHERE c.id_giao_dich=t.id_giao_dich))") == (Decimal(0),)
print("PASS all US16 integration assertions; two cancelled test transactions and audit records remain in disposable DB", flush=True)
