package com.bluemoon.backend.service;

import com.bluemoon.backend.exception.ApiException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

final class FinanceFilter {
    final Map<String,Object> args = new HashMap<>();
    final int page;
    final int size;
    private final Map<String,String> input;
    private final List<String> clauses = new ArrayList<>();

    FinanceFilter(Map<String,String> input) {
        this.input = input;
        page = input.containsKey("page") ? (int) number("page", input.get("page"), 0, Integer.MAX_VALUE) : 0;
        size = input.containsKey("size") ? (int) number("size", input.get("size"), 1, 100) : 20;
        args.put("limit", size);
        args.put("offset", (long) page * size);
        for (String name : List.of("householdId","feeId","periodId")) id(name);
    }

    static ApiException invalid(String key) {
        return ApiException.validation("Tham số tra cứu chưa hợp lệ.", Map.of(key, "Giá trị không hợp lệ."));
    }

    static long number(String key, String value, long min, long max) {
        try {
            long result = Long.parseLong(value);
            if (result >= min && result <= max) return result;
        } catch (NumberFormatException ex) {
            throw invalid(key);
        }
        throw invalid(key);
    }

    private void id(String key) {
        if (input.containsKey(key)) {
            clauses.add(key + " = :" + key);
            args.put(key, number(key, input.get(key), 1, Long.MAX_VALUE));
        }
    }

    private void choice(String key, String... values) {
        if (!input.containsKey(key)) return;
        if (!List.of(values).contains(input.get(key))) throw invalid(key);
        clauses.add(key + " = :" + key);
        args.put(key, input.get(key));
    }

    private void flag(String key, String condition) {
        switch (input.getOrDefault(key, "false")) {
            case "true" -> clauses.add(condition);
            case "false" -> { }
            default -> throw invalid(key);
        }
    }

    void receivables() {
        choice("paymentStatus","UNPAID","PARTIALLY_PAID","PAID","OVERPAID");
        flag("outstandingOnly","remainingAmount > 0");
        flag("overdueOnly","isOverdue = 1");
    }

    private LocalDate date(String key) {
        if (!input.containsKey(key)) return null;
        String raw = input.get(key);
        if (!raw.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw invalid(key);
        try {
            LocalDate result = LocalDate.parse(raw);
            if (result.getYear() == 0) throw invalid(key);
            args.put(key, result.toString());
            return result;
        } catch (DateTimeParseException e) {
            throw invalid(key);
        }
    }

    void transactions() {
        id("receivableId");
        choice("feeType","MANDATORY","VOLUNTARY");
        choice("status","VALID","CANCELLED");
        String term = input.getOrDefault("keyword","").strip();
        if (term.codePointCount(0,term.length()) > 40) throw invalid("keyword");
        if (!term.isEmpty()) {
            clauses.add("locate(lower(:keyword), lower(transactionCode)) > 0");
            args.put("keyword",term);
        }
        LocalDate from = date("fromDate");
        LocalDate to = date("toDate");
        if (from != null && to != null && from.isAfter(to)) throw invalid("toDate");
        if (from != null) clauses.add("date(collectedAt) >= :fromDate");
        if (to != null) clauses.add("date(collectedAt) <= :toDate");
    }

    String where() {
        return clauses.isEmpty() ? "" : " where " + String.join(" and ",clauses);
    }
}
