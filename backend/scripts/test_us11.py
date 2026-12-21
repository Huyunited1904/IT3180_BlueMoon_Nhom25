"""Run ONLY on a disposable MySQL BlueMoon database with seed data.
Python 3 (standard library) and mysql CLI; backend already running against SAME DB.
This test commits financial records and does not delete them (immutable by design).
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
from decimal import Decimal
import getpass
import http.cookiejar
import json
import os
import shlex
import subprocess
import urllib.error
import urllib.request
import uuid

p = argparse.ArgumentParser(description=__doc__)
p.add_argument("--base", default="http://localhost:8080/api")
p.add_argument("--db", default="bluemoon")
p.add_argument("--mysql", default="mysql")
p.add_argument("--mysql-args", default=os.getenv("BLUEMOON_MYSQL_ARGS", "--login-path=bluemoon-test"))
p.add_argument("--password", default=os.getenv("BLUEMOON_TEST_PASSWORD"))
p.add_argument("--confirm-disposable-db", action="store_true")
p.add_argument("--with-documents", action="store_true", help="Also test shared GET transactions/receipt after merging GET/document branches.")
a = p.parse_args()
if not a.confirm_disposable_db:
    p.error("Required: --confirm-disposable-db. Never run on shared/production database.")
password = a.password or getpass.getpass("Seed account password: ")
prefix = uuid.uuid4().hex[:10]

def sql(query):
    result = subprocess.run([a.mysql, *shlex.split(a.mysql_args), "--database=" + a.db,
                             "--default-character-set=utf8mb4", "--batch", "--skip-column-names", "--raw", "-e", query],
                            check=True, capture_output=True, text=True, encoding="utf-8")
    return result.stdout.strip()

def scalar(query):
    return Decimal(sql(query))

class Client:
    def __init__(self, username=None):
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
        self.csrf = None
        if username:
            self.token()
            self.call("POST", "/auth/login", {"username": username, "password": password}, expected=200)
            self.token()

    def token(self):
        result = self.call("GET", "/auth/csrf", expected=200)
        self.csrf = (result["headerName"], result["token"])

    def call(self, method, path, body=None, key=None, expected=200, code=None, csrf=True):
        headers = {"Accept": "application/json"}
        if body is not None:
            headers["Content-Type"] = "application/json"
        if csrf and self.csrf and method != "GET":
            headers[self.csrf[0]] = self.csrf[1]
        if key is not None:
            headers["Idempotency-Key"] = key
        payload = None if body is None else (body if isinstance(body, str) else json.dumps(body)).encode("utf-8")
        req = urllib.request.Request(a.base + path, data=payload, headers=headers, method=method)
        try:
            with self.opener.open(req, timeout=90) as response:
                status, raw = response.status, response.read()
        except urllib.error.HTTPError as ex:
            status, raw = ex.code, ex.read()
        try:
            result = json.loads(raw)
        except (ValueError, UnicodeDecodeError):
            result = {}
        assert status == expected, (method, path, status, expected, result)
        if code:
            assert result.get("code") == code, (path, result, code)
        print("PASS", method, path, status, result.get("code", ""))
        return result

route = "/voluntary-contributions"
body = {"householdId": 1, "feeId": 2, "periodId": 3, "amount": 100000,
        "paymentMethod": "CASH", "note": " " + prefix + " "}
def newkey():
    return str(uuid.uuid4())
def tx_count(key):
    return scalar("SELECT COUNT(*) FROM giao_dich_thu WHERE request_id='" + key + "'")
def audit_count(transaction_id, action="PAYMENT_RECORD"):
    return scalar("SELECT COUNT(*) FROM audit_logs WHERE entity_type='TRANSACTION' AND action='"
                  + action + "' AND entity_id='" + str(int(transaction_id)) + "'")
def counters():
    return sql("SELECT id_khoan_phai_thu, so_tien_da_thu_noi_bo FROM khoan_phai_thu ORDER BY id_khoan_phai_thu")
def counter_values(snapshot):
    # mysql --batch --skip-column-names trả mỗi dòng gồm id và số đã thu, ngăn bằng tab.
    return {int(row.split("\t")[0]): Decimal(row.split("\t")[1])
            for row in snapshot.splitlines()}
def total():
    return scalar("SELECT COALESCE(SUM(tong_tien_dong_gop),0) FROM v_tong_hop_dong_gop_tu_nguyen "
                  "WHERE id_ho=1 AND id_khoan_thu=2 AND id_ky_thu=3")

assert sql("SELECT trang_thai FROM ky_thu WHERE id_ky_thu=3") == "DANG_THU", "Use fresh seed DB"
assert sql("SELECT loai_khoan_thu FROM khoan_thu WHERE id_khoan_thu=2") == "TU_NGUYEN"
assert scalar("SELECT so_tien_phai_thu-so_tien_da_thu_noi_bo FROM khoan_phai_thu WHERE id_khoan_phai_thu=2") >= 1
initial_counters = counters()
initial_total = total()
admin = Client("admin")
other = Client("thuphi01")
resident = Client("qlcudan01")
Client().call("GET", route, expected=401, code="UNAUTHENTICATED")
resident.call("POST", route, body, key=newkey(), expected=403, code="FORBIDDEN")
admin.call("POST", route, body, key=newkey(), csrf=False, expected=403, code="CSRF_INVALID")
admin.call("POST", route, body, expected=400, code="IDEMPOTENCY_KEY_REQUIRED")
admin.call("POST", route, body, key="bad key", expected=400, code="VALIDATION_ERROR")

key = newkey()
first = admin.call("POST", route, body, key=key, expected=201)
i = first["id"]
assert first["status"] == "VALID" and first["note"] == prefix and first["collectedBy"]["id"] == 1
assert sql(f"SELECT id_khoan_phai_thu IS NULL FROM giao_dich_thu WHERE id_giao_dich={i}") == "1"
assert tx_count(key) == audit_count(i) == 1

# Retry với số biểu diễn khác, note sau trim giống nhau, không phát sinh audit.
raw = json.dumps(body).replace("100000", "100000.00")
assert admin.call("POST", route, raw, key=key)["id"] == i
assert tx_count(key) == audit_count(i) == 1
admin.call("POST", route, {**body, "amount": 100001}, key=key, expected=409, code="IDEMPOTENCY_KEY_CONFLICT")
other.call("POST", route, body, key=key, expected=409, code="IDEMPOTENCY_KEY_CONFLICT")
second = admin.call("POST", route, {**body, "paymentMethod": "BANK_TRANSFER"}, key=newkey(), expected=201)
assert second["id"] != i and second["referenceCode"] is None
assert audit_count(second["id"]) == 1

for bad in ["100000.5", "0", "-1", "10000000000000", '"100000"', "9999999999999.001"]:
    k = newkey()
    admin.call("POST", route, json.dumps(body).replace("100000", bad), key=k,
               expected=400, code="VALIDATION_ERROR")
    assert tx_count(k) == 0
admin.call("POST", route, {**body, "requestId": newkey()}, key=newkey(), expected=400, code="VALIDATION_ERROR")
admin.call("POST", route, {**body, "householdId": 99999999}, key=newkey(), expected=400, code="INVALID_HOUSEHOLD_REFERENCE")
admin.call("POST", route, {**body, "feeId": 1, "periodId": 2}, key=newkey(), expected=400, code="FEE_NOT_VOLUNTARY")
admin.call("POST", route, {**body, "periodId": 2}, key=newkey(), expected=400, code="INVALID_PERIOD_REFERENCE")

# Hộ/khoản bị ngừng: khóa mới bị từ chối, giao dịch cũ vẫn tra cứu được.
sql("UPDATE khoan_thu SET dang_hoat_dong=0 WHERE id_khoan_thu=2")
try:
    admin.call("POST", route, body, key=newkey(), expected=409, code="FEE_INACTIVE")
    assert admin.call("GET", f"{route}/{i}")["id"] == i
finally:
    sql("UPDATE khoan_thu SET dang_hoat_dong=1 WHERE id_khoan_thu=2")
sql("UPDATE ho_gia_dinh SET trang_thai='NGUNG_HOAT_DONG' WHERE id_ho=1")
try:
    admin.call("POST", route, body, key=newkey(), expected=409, code="HOUSEHOLD_INACTIVE")
    assert admin.call("GET", f"{route}/{i}")["id"] == i
finally:
    sql("UPDATE ho_gia_dinh SET trang_thai='DANG_HOAT_DONG' WHERE id_ho=1")

# Đồng thời: một key tạo một lần duy nhất, cả hai request cùng đọc một giao dịch.
ck = newkey()
def concurrent_post():
    req = urllib.request.Request(a.base + route, data=json.dumps(body).encode(),
                                 headers={"Content-Type": "application/json",
                                          admin.csrf[0]: admin.csrf[1], "Idempotency-Key": ck}, method="POST")
    with admin.opener.open(req, timeout=90) as response:
        return response.status, json.loads(response.read())["id"]
with ThreadPoolExecutor(max_workers=2) as pool:
    results = list(pool.map(lambda _: concurrent_post(), range(2)))
assert sorted(status for status, _ in results) == [200, 201], results
assert results[0][1] == results[1][1]
cid = results[0][1]
assert tx_count(ck) == audit_count(cid) == 1
assert total() == initial_total + 300000
assert counters() == initial_counters
print("PASS concurrent duplicate + total + no mandatory counter change")

# Lỗi audit thật: trigger tạm thời chỉ trên DB thử nghiệm.
trigger = "test_us11_audit_" + prefix
fail_key = newkey()
before_audit = scalar("SELECT COUNT(*) FROM audit_logs WHERE action='PAYMENT_RECORD'")
sql(f"""CREATE TRIGGER {trigger} BEFORE INSERT ON audit_logs FOR EACH ROW
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='US11 test audit failure'""")
try:
    admin.call("POST", route, body, key=fail_key, expected=500, code="INTERNAL_ERROR")
    assert tx_count(fail_key) == 0
    assert scalar("SELECT COUNT(*) FROM audit_logs WHERE action='PAYMENT_RECORD'") == before_audit
    assert total() == initial_total + 300000 and counters() == initial_counters
    print("PASS rollback on audit failure")
finally:
    sql(f"DROP TRIGGER {trigger}")

# Đóng đợt vẫn truy cập lịch sử và replay; khóa mới bị chặn.
sql("UPDATE ky_thu SET trang_thai='DA_KET_THUC' WHERE id_ky_thu=3")
try:
    admin.call("POST", route, body, key=newkey(), expected=409, code="CONTRIBUTION_PERIOD_NOT_OPEN")
    assert admin.call("POST", route, body, key=key)["id"] == i
    assert admin.call("GET", route + "/" + str(i))["id"] == i
finally:
    sql("UPDATE ky_thu SET trang_thai='DANG_THU' WHERE id_ky_thu=3")

# Kiểm tra key chéo cả hai chiều, bao gồm UUID viết hoa và viết thường.
mandatory_body = {"receivableId": 2, "amount": 1, "paymentMethod": "CASH", "requestId": key.upper()}
admin.call("POST", "/transactions", mandatory_body, expected=409, code="IDEMPOTENCY_CONFLICT")
assert counters() == initial_counters, "Cross-type conflict changed mandatory counters"
mk = newkey()
mandatory = admin.call("POST", "/transactions", {**mandatory_body, "requestId": mk}, expected=201)
admin.call("POST", route, body, key=mk.upper(), expected=409, code="IDEMPOTENCY_KEY_CONFLICT")
assert tx_count(mk) == audit_count(mandatory["id"]) == 1
# Chỉ giao dịch bắt buộc 1 đồng do chính bài test tạo được phép thay đổi bộ đếm.
expected_counters = counter_values(initial_counters)
expected_counters[2] += Decimal(1)
assert counter_values(counters()) == expected_counters, "Unexpected mandatory counter delta"
assert total() == initial_total + 300000
print("PASS cross-type conflict + mandatory control delta exactly 1 VND")
admin.call("GET", route + "/" + str(mandatory["id"]), expected=404, code="VOLUNTARY_CONTRIBUTION_NOT_FOUND")

# Các GET dùng lọc và lịch sử hủy.
page = admin.call("GET", route + "?householdId=1&feeId=2&periodId=3&status=VALID&page=0&size=100")
assert {i, second["id"], cid}.issubset({x["id"] for x in page["items"]})
assert all(x["collectedBy"]["fullName"] for x in page["items"])
assert admin.call("GET", route + "?householdId=99999999")["items"] == []
admin.call("GET", route + "?size=101", expected=400, code="VALIDATION_ERROR")
admin.call("GET", route + "?fromDate=2026-12-20&toDate=2026-12-19", expected=400, code="VALIDATION_ERROR")
admin.call("GET", route + "?status=INVALID", expected=400, code="VALIDATION_ERROR")
detail = admin.call("GET", route + "/" + str(i))
assert detail["id"] == i and detail["cancellation"] is None
today = detail["collectedAt"][:10]
date_page = admin.call("GET", route + f"?fromDate={today}&toDate={today}&size=100")
assert i in [x["id"] for x in date_page["items"]]
assert admin.call("GET", route + "?page=2147483647&size=1")["items"] == []

# Các GET chung sử dụng keyword chính xác là transactionCode sinh duy nhất của giao dịch test.
if a.with_documents:
    voluntary_code = first["transactionCode"]
    tx_query = "/transactions?feeType=VOLUNTARY&size=100&keyword=" + voluntary_code
    mandatory_query = "/transactions?feeType=MANDATORY&size=100&keyword=" + voluntary_code

    valid_txs = admin.call("GET", tx_query + "&status=VALID")["items"]
    assert len(valid_txs) == 1
    assert valid_txs[0]["id"] == i and valid_txs[0]["feeType"] == "VOLUNTARY"
    assert valid_txs[0]["status"] == "VALID" and valid_txs[0]["receivableId"] is None
    assert valid_txs[0]["amount"] == body["amount"] and valid_txs[0]["cancellation"] is None
    assert admin.call("GET", tx_query + "&status=CANCELLED")["items"] == []
    assert admin.call("GET", mandatory_query)["items"] == []
    mandatory_txs = admin.call("GET", "/transactions?feeType=MANDATORY&status=VALID&size=100&keyword="
                               + mandatory["transactionCode"])["items"]
    assert len(mandatory_txs) == 1 and mandatory_txs[0]["id"] == mandatory["id"]
    assert mandatory_txs[0]["receivableId"] == 2 and mandatory_txs[0]["amount"] == 1

    def receivable_snapshot():
        page = admin.call("GET", "/receivables?householdId=1&feeId=1&periodId=2&page=0&size=100")
        rows = [row for row in page["items"] if row["id"] == 2]
        assert len(rows) == 1, rows
        row = rows[0]
        amounts = tuple(Decimal(str(row[name])) for name in ("amountDue", "paidAmount", "remainingAmount"))
        expected = sql("SELECT so_tien_phai_thu,so_tien_da_thu,so_tien_con_thieu "
                       "FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu=2")
        assert amounts == tuple(Decimal(value) for value in expected.split("\t")), (row, expected)
        assert admin.call("GET", "/receivables?feeId=2&periodId=3&size=100")["items"] == []
        return amounts

    receivable_before = receivable_snapshot()
    receipt = admin.call("GET", f"/transactions/{i}/receipt")
    assert receipt["transactionId"] == i and receipt["receivableSummary"] is None
    assert receipt["documentType"] == "PAYMENT_RECEIPT" and receipt["transactionStatus"] == "VALID"
    assert receipt["fee"]["type"] == "VOLUNTARY" and receipt["transactionCode"] == voluntary_code
    assert receipt["amount"] == body["amount"] and receipt["currency"] == "VND"
    assert receipt["cancellation"] is None and receipt["amountInWords"]
    assert receipt["collectedBy"]["id"] == first["collectedBy"]["id"]
    receipt_before = receipt
    admin.call("GET", f"/transactions/{i}/receipt")
    assert audit_count(i) == 1 and tx_count(key) == 1
    assert counter_values(counters()) == expected_counters
    print("PASS shared GET VALID + receipt before cancellation + receivables")

before_cancel = counters()
admin.call("POST", f"/transactions/{i}/cancellations", {"reason": "US11 integration test"}, expected=201)
assert admin.call("GET", f"{route}/{i}")["status"] == "CANCELLED"
replay = admin.call("POST", route, body, key=key)
assert replay["id"] == i and replay["status"] == "CANCELLED" and replay["amount"] == 100000
assert replay["cancellation"]["reason"] == "US11 integration test"
assert audit_count(i) == audit_count(i, "PAYMENT_CANCEL") == 1
assert total() == initial_total + 200000 and counters() == before_cancel
admin.call("POST", f"/transactions/{i}/cancellations", {"reason": "Repeat"}, expected=409)
if a.with_documents:
    receipt = admin.call("GET", f"/transactions/{i}/receipt")
    assert receipt["transactionStatus"] == "CANCELLED" and receipt["receivableSummary"] is None
    for name in ("transactionId", "transactionCode", "amount", "currency", "fee", "collectedBy", "amountInWords"):
        assert receipt[name] == receipt_before[name], (name, receipt[name], receipt_before[name])
    assert receipt["cancellation"]["reason"] == "US11 integration test"
    assert receipt["cancellation"]["cancelledBy"]["id"] == first["collectedBy"]["id"]
    txs = admin.call("GET", tx_query + "&status=CANCELLED")["items"]
    assert len(txs) == 1 and txs[0]["id"] == i
    assert txs[0]["feeType"] == "VOLUNTARY" and txs[0]["status"] == "CANCELLED"
    assert txs[0]["receivableId"] is None and txs[0]["amount"] == body["amount"]
    assert txs[0]["cancellation"]["reason"] == receipt["cancellation"]["reason"]
    assert admin.call("GET", tx_query + "&status=VALID")["items"] == []
    assert admin.call("GET", mandatory_query)["items"] == []
    assert receivable_snapshot() == receivable_before
    assert tx_count(key) == audit_count(i) == audit_count(i, "PAYMENT_CANCEL") == 1
    print("PASS shared GET CANCELLED + receipt after cancellation + immutable receipt fields")
assert counter_values(counters()) == expected_counters
assert total() == initial_total + 200000
print("PASS final mandatory counters unchanged except mandatory control payment of 1 VND")
print("PASS all requested integration assertions; test records remain in disposable DB")
