package iuh.fit.soleva.core.service;

import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;

import java.security.SecureRandom;
import java.util.*;
import java.util.function.Predicate;

final class TrackingCodeSupport {
    private static final SecureRandom RANDOM = new SecureRandom();

    @FunctionalInterface
    interface RowLookup {
        Map<String, Object> one(String sql, Object... args);
    }

    private TrackingCodeSupport() {
    }

    static String normalize(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    static String carrierPrefix(String carrier) {
        String clean = carrier == null ? "" : carrier.trim().toUpperCase(Locale.ROOT);
        if (clean.contains("GHTK"))
            return "GHTK";
        if (clean.contains("GHN"))
            return "GHN";
        if (clean.contains("VIETTEL") || "VTP".equals(clean))
            return "VTP";
        if (clean.contains("J&T") || "JT".equals(clean))
            return "JT";
        String ascii = clean.replaceAll("[^A-Z0-9]", "");
        if (ascii.isEmpty())
            return "SHP";
        return ascii.length() > 4 ? ascii.substring(0, 4) : ascii;
    }

    static boolean usedElsewhereForOrder(RowLookup lookup, String normalized, Long excludeOrderId) {
        var ord = excludeOrderId == null
                ? lookup.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?",
                        normalized)
                : lookup.one(
                        "SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=? AND id<>?",
                        normalized, excludeOrderId);
        if (ord != null && ord.get("id") != null)
            return true;
        return usedOnExchangeOrReturn(lookup, normalized, null);
    }

    static boolean usedElsewhereForOutbound(RowLookup lookup, String normalized, Long excludeExchangeId) {
        var ord = lookup.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?",
                normalized);
        if (ord != null && ord.get("id") != null)
            return true;
        return usedOnExchangeOrReturn(lookup, normalized, excludeExchangeId);
    }

    /**
     * Return pickups may share the same tracking code across requests belonging to
     * the SAME order
     * (batch return parcel), but never across different orders or outbound/order
     * legs.
     */
    static boolean usedElsewhereForReturn(RowLookup lookup, String normalized, long orderId) {
        var ord = lookup.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?",
                normalized);
        if (ord != null && ord.get("id") != null)
            return true;
        var out = lookup.one(
                "SELECT id FROM exchange_requests WHERE outbound_tracking_code IS NOT NULL AND UPPER(TRIM(outbound_tracking_code))=?",
                normalized);
        if (out != null && out.get("id") != null)
            return true;
        var otherEx = lookup.one(
                "SELECT id FROM exchange_requests WHERE return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=? AND order_id<>?",
                normalized, orderId);
        if (otherEx != null && otherEx.get("id") != null)
            return true;
        var otherAs = lookup.one(
                "SELECT id FROM after_sales_requests WHERE return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=? AND order_id<>?",
                normalized, orderId);
        return otherAs != null && otherAs.get("id") != null;
    }

    private static boolean usedOnExchangeOrReturn(RowLookup lookup, String normalized, Long excludeExchangeId) {
        var out = excludeExchangeId == null
                ? lookup.one(
                        "SELECT id FROM exchange_requests WHERE outbound_tracking_code IS NOT NULL AND UPPER(TRIM(outbound_tracking_code))=?",
                        normalized)
                : lookup.one(
                        "SELECT id FROM exchange_requests WHERE outbound_tracking_code IS NOT NULL AND UPPER(TRIM(outbound_tracking_code))=? AND id<>?",
                        normalized, excludeExchangeId);
        if (out != null && out.get("id") != null)
            return true;
        var retEx = lookup.one(
                "SELECT id FROM exchange_requests WHERE return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=?",
                normalized);
        if (retEx != null && retEx.get("id") != null)
            return true;
        var retAs = lookup.one(
                "SELECT id FROM after_sales_requests WHERE return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=?",
                normalized);
        return retAs != null && retAs.get("id") != null;
    }

    static String generateUnique(String carrier, Predicate<String> hasConflict) {
        String prefix = carrierPrefix(carrier);
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = prefix + String.format("%08d", RANDOM.nextInt(100_000_000));
            if (!hasConflict.test(candidate))
                return candidate;
        }
        throw new CatalogException(409, "TRACKING_GENERATION_FAILED",
                "Không tạo được mã vận đơn duy nhất. Vui lòng thử lại.");
    }

    static List<String> validateEvidenceImages(CatalogImageStorage storage, List<String> rawKeys, boolean required) {
        if (rawKeys == null || rawKeys.isEmpty()) {
            if (required) {
                throw new CatalogException(400, "EVIDENCE_IMAGES_REQUIRED",
                        "Vui lòng tải lên ít nhất 1 ảnh chụp tình trạng sản phẩm (tối đa 5 ảnh).");
            }
            return List.of();
        }
        List<String> cleaned = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : rawKeys) {
            if (raw == null || raw.isBlank()) {
                throw new CatalogException(400, "INVALID_EVIDENCE_IMAGE", "Mã ảnh minh chứng không hợp lệ.");
            }
            String key = raw.trim().toLowerCase(Locale.ROOT);
            if (!seen.add(key))
                continue;
            if (!storage.existsUploaded(key)) {
                throw new CatalogException(400, "EVIDENCE_IMAGE_NOT_FOUND",
                        "Ảnh minh chứng không tồn tại hoặc đã bị xóa.");
            }
            cleaned.add(key);
        }
        if (cleaned.isEmpty() && required) {
            throw new CatalogException(400, "EVIDENCE_IMAGES_REQUIRED",
                    "Vui lòng tải lên ít nhất 1 ảnh chụp tình trạng sản phẩm (tối đa 5 ảnh).");
        }
        if (cleaned.size() > 5) {
            throw new CatalogException(400, "TOO_MANY_EVIDENCE_IMAGES", "Tối đa 5 ảnh minh chứng cho mỗi yêu cầu.");
        }
        return List.copyOf(cleaned);
    }
}
