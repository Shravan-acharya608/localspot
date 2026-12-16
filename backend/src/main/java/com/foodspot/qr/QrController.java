package com.foodspot.qr;

import com.foodspot.common.ApiResponse;
import com.foodspot.qr.QrService.QrInfoResponse;
import com.foodspot.qr.QrService.QrResolveResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/qr")
public class QrController {

    private final QrService qrService;

    public QrController(QrService qrService) {
        this.qrService = qrService;
    }

    @GetMapping(value = "/{restaurantId}/general.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> generalQrPng(
            @PathVariable Long restaurantId,
            @RequestParam(defaultValue = "280") int size) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(qrService.generateGeneralQrPng(restaurantId, size));
    }

    @GetMapping(value = "/{restaurantId}/table.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> tableQrPng(
            @PathVariable Long restaurantId,
            @RequestParam(defaultValue = "280") int size) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(qrService.generateUniversalTableQrPng(restaurantId, size));
    }

    @GetMapping("/{restaurantId}/info")
    public ApiResponse<QrInfoResponse> qrInfo(@PathVariable Long restaurantId) {
        return ApiResponse.ok("Dual QR metadata", qrService.getQrInfo(restaurantId));
    }

    @GetMapping("/resolve")
    public ApiResponse<QrResolveResponse> resolve(@RequestParam String payload) {
        return ApiResponse.ok("QR resolved", qrService.resolvePayload(payload));
    }
}
