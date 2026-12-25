package com.bluemoon.backend.dto;

import com.bluemoon.backend.exception.ApiException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

public record CreateVoluntaryContributionRequest(
    long householdId, long feeId, long periodId, BigDecimal amount,
    String paymentMethod, String referenceCode, String note
) {
    private static final BigDecimal MAX = new BigDecimal("9999999999999");
    private static final Set<String> FIELDS = Set.of(
        "householdId", "feeId", "periodId", "amount", "paymentMethod", "referenceCode", "note");

    public static CreateVoluntaryContributionRequest from(JsonNode body) {
        if (body == null || !body.isObject()) throw invalid("body", "Cần một đối tượng JSON.");
        for (var field : body.properties()) {
            if (!FIELDS.contains(field.getKey())) {
                throw invalid(field.getKey(), "Trường này không được phép gửi.");
            }
        }

        JsonNode money = body.get("amount");
        if (money == null || !money.isNumber()) throw amountError();
        BigDecimal amount = money.decimalValue();
        if (amount.signum() <= 0 || amount.compareTo(MAX) > 0
                || amount.stripTrailingZeros().scale() > 0) throw amountError();

        String method = optionalText(body, "paymentMethod", 20);
        if (method == null || !Set.of("CASH", "BANK_TRANSFER", "OTHER").contains(method)) {
            throw invalid("paymentMethod", "Hình thức thu không hợp lệ.");
        }
        return new CreateVoluntaryContributionRequest(
            id(body, "householdId"), id(body, "feeId"), id(body, "periodId"),
            amount.setScale(0), method, optionalText(body, "referenceCode", 80),
            optionalText(body, "note", 255));
    }

    private static long id(JsonNode body, String name) {
        JsonNode node = body.get(name);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToLong()
                || node.longValue() <= 0) {
            throw invalid(name, "ID phải là số nguyên dương hợp lệ.");
        }
        return node.longValue();
    }

    private static String optionalText(JsonNode body, String name, int max) {
        JsonNode node = body.get(name);
        if (node == null || node.isNull()) return null;
        if (!node.isTextual()) throw invalid(name, "Cần nhập văn bản.");
        String value = node.asText().strip();
        if (value.codePointCount(0, value.length()) > max) {
            throw invalid(name, "Tối đa " + max + " ký tự.");
        }
        return value.isEmpty() ? null : value;
    }

    private static ApiException amountError() {
        return ApiException.validation("Số tiền đóng góp chưa hợp lệ.",
            Map.of("amount", "Số tiền phải là số nguyên đồng, từ 1 đến 9999999999999."));
    }

    private static ApiException invalid(String field, String message) {
        return ApiException.validation("Dữ liệu đóng góp chưa hợp lệ.", Map.of(field, message));
    }
}
