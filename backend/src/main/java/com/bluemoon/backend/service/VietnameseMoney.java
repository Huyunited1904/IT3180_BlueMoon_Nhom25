package com.bluemoon.backend.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class VietnameseMoney {
    private static final String[] DIGITS = {"không","một","hai","ba","bốn","năm","sáu","bảy","tám","chín"};
    private static final String[] SCALES = {"","nghìn","triệu","tỷ","nghìn tỷ"};

    static String read(BigDecimal amount) {
        long value = amount.longValueExact();
        if (value <= 0) throw new ArithmeticException("Số tiền phải dương");
        List<String> groups = new ArrayList<>();
        for (int scale = 0; value > 0; scale++, value /= 1000) {
            int part = (int) (value % 1000);
            if (part == 0) continue;
            String words = group(part, value >= 1000);
            groups.add(0, scale == 0 ? words : words + " " + SCALES[scale]);
        }
        String result = String.join(" ", groups);
        return Character.toUpperCase(result.charAt(0)) + result.substring(1) + " đồng chẵn.";
    }

    private static String group(int part, boolean higher) {
        int hundreds = part / 100;
        int tens = part / 10 % 10;
        int ones = part % 10;
        List<String> words = new ArrayList<>();
        if (hundreds > 0 || higher) words.add(DIGITS[hundreds] + " trăm");
        if (tens > 1) words.add(DIGITS[tens] + " mươi");
        else if (tens == 1) words.add("mười");
        else if (ones > 0 && !words.isEmpty()) words.add("lẻ");
        if (ones == 1 && tens > 1) words.add("mốt");
        else if (ones == 5 && tens > 0) words.add("lăm");
        else if (ones != 0) words.add(DIGITS[ones]);
        return String.join(" ", words);
    }
}
