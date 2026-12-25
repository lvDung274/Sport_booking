package com.sportbooking.booking.service;

import com.sportbooking.booking.exception.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** VNPay URL signing, producing the same signatures as the Node backend. */
@Service
public class VnpayService {

    public static final String UNAVAILABLE = "VNPay chưa được cấu hình. Đăng ký sandbox tại sandbox.vnpayment.vn "
            + "và thêm VNPAY_TMN_CODE, VNPAY_HASH_SECRET vào backend-spring/.env.";

    public record PaymentUrl(String payUrl, String transactionCode, long amount) {
    }

    private static final DateTimeFormatter VNP_DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final String tmnCode;
    private final String hashSecret;
    private final String paymentUrl;
    private final String returnUrl;

    public VnpayService(@Value("${app.vnpay.tmn-code}") String tmnCode,
            @Value("${app.vnpay.hash-secret}") String hashSecret,
            @Value("${app.vnpay.payment-url}") String paymentUrl,
            @Value("${app.vnpay.return-path}") String returnPath,
            @Value("${app.base-url}") String baseUrl) {
        this.tmnCode = tmnCode.trim();
        this.hashSecret = hashSecret.trim();
        this.paymentUrl = paymentUrl.trim();
        this.returnUrl = baseUrl.replaceAll("/$", "") + returnPath;
    }

    public boolean isConfigured() {
        return !isPlaceholder(tmnCode) && !isPlaceholder(hashSecret)
                && tmnCode.length() >= 4 && hashSecret.length() >= 8;
    }

    public PaymentUrl createPaymentUrl(Integer bookingId, BigDecimal amount, String orderInfo, String ip) {
        long vnd = amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
        if (vnd < 1000) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Số tiền thanh toán không hợp lệ (tối thiểu 1.000đ)");
        }
        String reference = bookingId + "" + System.currentTimeMillis();
        String transactionCode = reference.substring(0, Math.min(32, reference.length()));
        ZonedDateTime now = ZonedDateTime.now(VIETNAM);

        Map<String, String> params = new HashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", String.valueOf(vnd * 100));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", transactionCode);
        params.put("vnp_OrderInfo", sanitize(orderInfo));
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_CreateDate", now.format(VNP_DATE));
        params.put("vnp_ExpireDate", now.plusMinutes(15).format(VNP_DATE));
        params.put("vnp_IpAddr", normalizeIp(ip));

        String query = queryString(params);
        return new PaymentUrl(paymentUrl + "?" + query + "&vnp_SecureHash=" + sign(query), transactionCode, vnd);
    }

    public boolean verify(Map<String, String> query) {
        String received = query.get("vnp_SecureHash");
        if (!isConfigured() || received == null || received.isEmpty()) {
            return false;
        }
        Map<String, String> params = new LinkedHashMap<>(query);
        params.remove("vnp_SecureHash");
        params.remove("vnp_SecureHashType");
        return MessageDigest.isEqual(sign(queryString(params)).getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
    }

    private static String queryString(Map<String, String> params) {
        return new TreeMap<>(params).entrySet().stream()
                .filter(e -> e.getValue() != null && !e.getValue().isEmpty())
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
    }

    /** Same as JavaScript encodeURIComponent, with spaces written as "+". */
    private static String encode(String value) {
        StringBuilder out = new StringBuilder();
        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (b & 0xff);
            if (c == ' ') {
                out.append('+');
            } else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || "-_.!~*'()".indexOf(c) >= 0) {
                out.append(c);
            } else {
                out.append('%').append(String.format("%02X", b & 0xff));
            }
        }
        return out.toString();
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(hashSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean isPlaceholder(String value) {
        String v = value.toLowerCase();
        return v.isEmpty() || v.startsWith("your_") || v.contains("example") || v.contains("placeholder");
    }

    /** VNPay requires plain ASCII without special characters. */
    private static String sanitize(String text) {
        String cleaned = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("[\\u0300-\\u036f]", "")
                .replaceAll("[^a-zA-Z0-9\\s.,]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return cleaned.substring(0, Math.min(255, cleaned.length()));
    }

    private static String normalizeIp(String ip) {
        String value = ip == null || ip.isBlank() ? "127.0.0.1" : ip.trim();
        return value.contains(":") ? "127.0.0.1" : value.substring(0, Math.min(45, value.length()));
    }
}
