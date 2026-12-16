package com.foodspot.payments;

import com.foodspot.common.ApiResponse;
import com.foodspot.payments.PaymentDtos.*;
import com.foodspot.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/initiate")
    public ApiResponse<PaymentDto> initiate(@Valid @RequestBody InitiatePaymentRequest request) {
        return ApiResponse.ok("DEMO PAYMENT request created — verify via UPI/Demo confirmation",
                paymentService.initiatePayment(request));
    }

    @PostMapping("/verify-demo")
    public ApiResponse<PaymentDto> verifyDemo(@Valid @RequestBody VerifyDemoPaymentRequest request) {
        return ApiResponse.ok("DEMO PAYMENT verified server-side", paymentService.verifyDemoPayment(request));
    }

    @PostMapping("/webhook/demo")
    public ApiResponse<PaymentDto> webhookDemo(@Valid @RequestBody DemoWebhookPayload payload) {
        return ApiResponse.ok("Demo webhook processed", paymentService.processDemoWebhook(payload));
    }

    @GetMapping("/my")
    public ApiResponse<List<PaymentDto>> myPayments(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Payment history", paymentService.getCustomerPaymentHistory(principal.getUid()));
    }
}
