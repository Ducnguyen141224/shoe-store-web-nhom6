package iuh.fit.soleva.core.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.regex.Pattern;

/** Explicit budget updates replace the previous range, including the opposite bound. */
record AssistantBudget(BigDecimal minPrice, BigDecimal maxPrice, boolean stated, boolean unlimited, boolean maxExclusive) {
    AssistantBudget(BigDecimal minPrice, BigDecimal maxPrice, boolean stated, boolean unlimited) {
        this(minPrice, maxPrice, stated, unlimited, false);
    }
    private static final String NUMBER = "(?:\\d{1,3}(?:[.,]\\d{3})+|\\d+(?:[.,]\\d+)?)";
    private static final String MONEY = NUMBER + "(?:\\s*(?:(?:trieu|tr)(?![a-z])(?:\\s*\\d{1,3}(?!\\d)(?:\\s*(?:nghin|ngan|k)\\b)?)?|(?:nghin|ngan|k|vnd|dong)\\b))?";
    private static final Pattern AMOUNT = Pattern.compile("(?<![\\w.,])" + MONEY + "(?!\\w|[.,]\\d)");
    private static final Pattern RANGE = Pattern.compile("(?<![\\w.,])(" + MONEY + ")\\s*(?:den|toi|[-–~])\\s*(" + MONEY + ")(?!\\w|[.,]\\d)");
    private static final Pattern UNLIMITED = Pattern.compile("(?:(?:khong gioi han|khong han che|bat ky) ngan sach|ngan sach (?:khong gioi han|khong han che))");
    private static final Pattern VALUE = Pattern.compile("(" + NUMBER + ")\\s*(?:(trieu|tr|nghin|ngan|k|vnd|dong)(?:\\s*(\\d{1,3})(?:\\s*(nghin|ngan|k))?)?)?");

    static AssistantBudget parse(String message) {
        String text = AssistantSearchConstraints.normalize(message).trim();
        var updates = new ArrayList<Update>();
        var ranges = new ArrayList<int[]>();
        var range = RANGE.matcher(text);
        while (range.find()) {
            var first = money(range.group(1));
            var second = money(range.group(2));
            String before = text.substring(0, range.start());
            if (!first.hasUnit && !second.hasUnit && !budgetPrefix(before) && !text.matches("(?s).*(?:tu|khoang)\\s+" + Pattern.quote(range.group()) + ".*")) continue;
            if (!first.hasUnit && !second.hasUnit && (first.amount.compareTo(new BigDecimal("1000")) < 0 || second.amount.compareTo(new BigDecimal("1000")) < 0)) continue;
            BigDecimal low = first.amount, high = second.amount;
            if (!first.hasUnit && second.hasUnit && low.compareTo(new BigDecimal("1000")) < 0) low = low.multiply(second.unit);
            if (!second.hasUnit && first.hasUnit && high.compareTo(new BigDecimal("1000")) < 0) high = high.multiply(first.unit);
            updates.add(new Update(range.start(), new AssistantBudget(low, high, true, false)));
            ranges.add(new int[]{range.start(), range.end()});
        }
        var amounts = AMOUNT.matcher(text);
        while (amounts.find()) {
            int start = amounts.start();
            if (ranges.stream().anyMatch(r -> start >= r[0] && start < r[1])) continue;
            var value = money(amounts.group());
            String before = text.substring(0, start);
            String after = text.substring(amounts.end());
            boolean lower = before.matches("(?s).*\\b(?:tren|hon|toi thieu|it nhat|tu)\\s*$") || after.matches("(?s)^\\s*(?:tro len|do len)\\b.*");
            boolean upper = before.matches("(?s).*\\b(?:duoi|toi da|khong qua|khong vuot(?: qua)?)\\s*$") || after.matches("(?s)^\\s*(?:tro xuong|do lai)\\b.*");
            boolean bareAnswer = text.matches("\\d{4,9}");
            if (!value.hasUnit && !bareAnswer && !budgetPrefix(before) && !lower && !upper) continue;
            // Unitless sizes, quantities and product ordinals are not monetary amounts.
            if (!value.hasUnit && value.amount.compareTo(new BigDecimal("1000")) < 0) continue;
            updates.add(new Update(start, new AssistantBudget(lower && !upper ? value.amount : null,
                    lower && !upper ? null : value.amount, true, false,
                    before.matches("(?s).*\\bduoi\\s*$"))));
        }
        var unlimited = UNLIMITED.matcher(text);
        while (unlimited.find()) updates.add(new Update(unlimited.start(), new AssistantBudget(null, null, true, true)));
        return updates.stream().max(Comparator.comparingInt(Update::position)).map(Update::budget)
                .orElse(new AssistantBudget(null, null, false, false));
    }

    private static boolean budgetPrefix(String before) {
        return before.matches("(?s).*\\b(?:ngan sach|gia|tam|khoang)(?:\\s+(?:toi da|toi thieu|tu|la|khoang|tam|con|xuong|len|den))*\\s*$");
    }

    private static Money money(String text) {
        var matcher = VALUE.matcher(text.trim());
        if (!matcher.matches()) throw new IllegalArgumentException("Invalid monetary amount");
        String number = matcher.group(1);
        if (number.matches("\\d{1,3}(?:[.,]\\d{3})+")) number = number.replaceAll("[.,]", "");
        var unit = new BigDecimal(switch (String.valueOf(matcher.group(2))) {
            case "trieu", "tr" -> "1000000";
            case "nghin", "ngan", "k" -> "1000";
            default -> "1";
        });
        var amount = new BigDecimal(number.replace(',', '.')).multiply(unit);
        if (matcher.group(3) != null) {
            String tail = matcher.group(3);
            var remainder = matcher.group(4) != null ? new BigDecimal(tail).multiply(new BigDecimal("1000"))
                    : new BigDecimal("0." + tail).multiply(unit);
            amount = amount.add(remainder);
        }
        return new Money(amount, unit, matcher.group(2) != null);
    }

    private record Money(BigDecimal amount, BigDecimal unit, boolean hasUnit) { }
    private record Update(int position, AssistantBudget budget) { }
}
