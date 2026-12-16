package com.foodspot.qr;

import com.foodspot.common.ApiException;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantDtos.RestaurantPublicDto;
import com.foodspot.restaurants.RestaurantService;
import com.foodspot.vendors.VendorStatus;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Generates Food Spot's Two-QR System using ZXing:
 * 1) General Restaurant QR (foodspot://restaurant/{restaurantCode})
 * 2) Universal Table QR (foodspot://table/{restaurantCode}) — one single QR printed across all tables.
 */
@Service
public class QrService {

    public enum QrType {
        GENERAL_RESTAURANT,
        UNIVERSAL_TABLE
    }

    public record QrInfoResponse(
            Long restaurantId,
            String restaurantCode,
            String restaurantName,
            String generalQrPayload,
            String universalTableQrPayload,
            int tableCount
    ) {}

    public record QrResolveResponse(
            QrType qrType,
            RestaurantPublicDto restaurant,
            String instructions
    ) {}

    private final RestaurantService restaurantService;

    public QrService(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    public byte[] generateGeneralQrPng(Long restaurantId, int size) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        return renderQrPng(r.getGeneralQrPayload(), size);
    }

    public byte[] generateUniversalTableQrPng(Long restaurantId, int size) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        return renderQrPng(r.getUniversalTableQrPayload(), size);
    }

    public QrInfoResponse getQrInfo(Long restaurantId) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        return new QrInfoResponse(
                r.getId(),
                r.getRestaurantCode(),
                r.getName(),
                r.getGeneralQrPayload(),
                r.getUniversalTableQrPayload(),
                r.getTablesList().size()
        );
    }

    public QrResolveResponse resolvePayload(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QR payload cannot be empty.");
        }
        String p = rawPayload.trim();
        String lower = p.toLowerCase(Locale.ROOT);
        QrType type;
        String code;

        if (lower.startsWith("foodspot://table/")) {
            type = QrType.UNIVERSAL_TABLE;
            code = p.substring("foodspot://table/".length());
        } else if (lower.startsWith("foodspot://restaurant/")) {
            type = QrType.GENERAL_RESTAURANT;
            code = p.substring("foodspot://restaurant/".length());
        } else if (lower.contains("/table-order/")) {
            type = QrType.UNIVERSAL_TABLE;
            code = p.substring(lower.indexOf("/table-order/") + "/table-order/".length());
        } else if (lower.contains("/restaurant/")) {
            type = QrType.GENERAL_RESTAURANT;
            code = p.substring(lower.indexOf("/restaurant/") + "/restaurant/".length());
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Unrecognized Food Spot QR payload. Expected foodspot://restaurant/{code} or foodspot://table/{code}.");
        }

        if (code.contains("?")) {
            code = code.substring(0, code.indexOf('?'));
        }
        code = code.replaceAll("/+$", "");

        Restaurant r = restaurantService.getRequiredByCode(code);
        if (r.getStatus() != VendorStatus.APPROVED) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Restaurant '" + r.getName() + "' is currently " + r.getStatus() + " and cannot accept QR orders.");
        }

        String note = type == QrType.UNIVERSAL_TABLE
                ? "Universal Table QR scanned for " + r.getName() + ". Select your table number or link an existing prepaid order."
                : "General Restaurant QR scanned for " + r.getName() + ". Browse menu and schedule an advance preorder.";

        return new QrResolveResponse(type, restaurantService.toPublicDto(r), note);
    }

    private byte[] renderQrPng(String payload, int size) {
        int clampedSize = Math.max(180, Math.min(600, size));
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 2);
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(payload, BarcodeFormat.QR_CODE, clampedSize, clampedSize, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate QR PNG: " + ex.getMessage());
        }
    }
}
