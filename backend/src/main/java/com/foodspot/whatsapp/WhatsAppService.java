package com.foodspot.whatsapp;

import com.foodspot.chatbot.ChatbotDtos.ChatMessageResponse;
import com.foodspot.chatbot.ChatbotEngine;
import com.foodspot.common.ApiException;
import com.foodspot.common.AuditService;
import com.foodspot.common.InputSanitizer;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantService;
import com.foodspot.security.UserPrincipal;
import com.foodspot.whatsapp.WhatsAppDtos.SimulateWhatsAppIncomingRequest;
import com.foodspot.whatsapp.WhatsAppDtos.StartWhatsAppQrRequest;
import com.foodspot.whatsapp.WhatsAppDtos.WhatsAppSessionDto;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.Instant;

@Service
public class WhatsAppService {

    private final WhatsAppSessionRepository sessionRepository;
    private final RestaurantService restaurantService;
    private final WhatsAppGateway gateway;
    private final ChatbotEngine chatbotEngine;
    private final AuditService auditService;

    public WhatsAppService(
            WhatsAppSessionRepository sessionRepository,
            RestaurantService restaurantService,
            WhatsAppGateway gateway,
            ChatbotEngine chatbotEngine,
            AuditService auditService) {
        this.sessionRepository = sessionRepository;
        this.restaurantService = restaurantService;
        this.gateway = gateway;
        this.chatbotEngine = chatbotEngine;
        this.auditService = auditService;
    }

    @Transactional
    public WhatsAppSessionDto getOrInitSession(Long restaurantId, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        WhatsAppSession session = sessionRepository.findByRestaurantId(restaurantId)
                .orElseGet(() -> sessionRepository.save(new WhatsAppSession(r.getId(), r.getVendorId(), r.getOwnerUid())));
        return toDto(r, session);
    }

    @Transactional
    public WhatsAppSessionDto startQrPairing(Long restaurantId, StartWhatsAppQrRequest req, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        if (!req.consentAccepted()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Explicit vendor consent is required before initiating a WhatsApp connection.");
        }
        String digits = req.phoneNumber().replaceAll("[^0-9]", "");
        if (digits.length() < 10) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid 10+ digit WhatsApp number.");
        }
        String masked = InputSanitizer.maskPhone(digits);
        WhatsAppSession session = sessionRepository.findByRestaurantId(restaurantId)
                .orElseGet(() -> new WhatsAppSession(r.getId(), r.getVendorId(), r.getOwnerUid()));

        String qrPayload = gateway.beginQrPairing(r, masked);
        session.setWhatsappNumberMasked(masked);
        session.setConsentAccepted(true);
        session.setConsentTimestamp(Instant.now());
        session.setQrChallengePayload(qrPayload);
        session.setStatus(WhatsAppSessionStatus.QR_PENDING);
        session.setConnectionMode(gateway.isSimulatedMode() ? "LOCAL_SIMULATED_MODE" : "BRIDGE_ACTIVE");
        sessionRepository.save(session);

        auditService.record(actor.getUid(), actor.getRole().name(), "WHATSAPP_QR_STARTED",
                "WHATSAPP_SESSION", r.getRestaurantCode(), "Generated pairing QR for masked number " + masked);
        return toDto(r, session);
    }

    @Transactional
    public WhatsAppSessionDto confirmSimulatedPairing(Long restaurantId, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        WhatsAppSession session = sessionRepository.findByRestaurantId(restaurantId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Generate the WhatsApp pairing QR first."));
        if (!session.isConsentAccepted() || session.getQrChallengePayload() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Consent and QR initiation must be completed first.");
        }
        session.setStatus(WhatsAppSessionStatus.SIMULATED_CONNECTED);
        sessionRepository.save(session);

        auditService.record(actor.getUid(), actor.getRole().name(), "WHATSAPP_SIMULATED_CONNECTED",
                "WHATSAPP_SESSION", r.getRestaurantCode(), "Connected in LOCAL SIMULATED CHAT mode");
        return toDto(r, session);
    }

    @Transactional
    public WhatsAppSessionDto disconnect(Long restaurantId, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        WhatsAppSession session = sessionRepository.findByRestaurantId(restaurantId)
                .orElseGet(() -> new WhatsAppSession(r.getId(), r.getVendorId(), r.getOwnerUid()));
        session.setStatus(WhatsAppSessionStatus.DISCONNECTED);
        session.setQrChallengePayload(null);
        sessionRepository.save(session);

        auditService.record(actor.getUid(), actor.getRole().name(), "WHATSAPP_DISCONNECTED",
                "WHATSAPP_SESSION", r.getRestaurantCode(), "Vendor disconnected WhatsApp session");
        return toDto(r, session);
    }

    public byte[] renderPairingQrPng(Long restaurantId, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        WhatsAppSession session = sessionRepository.findByRestaurantId(restaurantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No WhatsApp pairing session found."));
        if (session.getQrChallengePayload() == null || session.getQrChallengePayload().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Start QR pairing first to generate the QR image.");
        }
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(session.getQrChallengePayload(), BarcodeFormat.QR_CODE, 240, 240);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "QR rendering failed: " + ex.getMessage());
        }
    }

    public ChatMessageResponse simulateIncomingMessage(SimulateWhatsAppIncomingRequest req, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredApprovedRestaurant(req.restaurantId());
        WhatsAppSession session = sessionRepository.findByRestaurantId(r.getId()).orElse(null);
        if (session == null || session.getStatus() != WhatsAppSessionStatus.SIMULATED_CONNECTED) {
            throw new ApiException(HttpStatus.PRECONDITION_FAILED,
                    "WhatsApp Bot is not connected for " + r.getName()
                            + ". Ask the Restaurant Owner to complete WhatsApp QR pairing (Simulated) first.");
        }

        String sessionRef = (req.customerPhoneOrSession() != null && !req.customerPhoneOrSession().isBlank())
                ? req.customerPhoneOrSession().trim()
                : (actor != null ? actor.getUid() : "wa_demo_customer");
        String customerUid = actor != null ? actor.getUid() : "wa_guest_" + Integer.toHexString(sessionRef.hashCode());
        String customerName = actor != null ? actor.getFullName() + " (WhatsApp)" : "WhatsApp Customer";

        ChatMessageResponse response = chatbotEngine.processMessage(
                r.getId(), sessionRef, req.message(), "WHATSAPP", customerUid, customerName, true);
        gateway.dispatchOutgoingReply(r, InputSanitizer.maskPhone(sessionRef), response.reply());
        return response;
    }

    private WhatsAppSessionDto toDto(Restaurant r, WhatsAppSession s) {
        return new WhatsAppSessionDto(
                r.getId(),
                r.getName(),
                r.getVendorId(),
                s.getWhatsappNumberMasked(),
                s.getStatus(),
                s.getConnectionMode(),
                gateway.isSimulatedMode(),
                s.isConsentAccepted(),
                s.getConsentTimestamp(),
                s.getQrChallengePayload(),
                s.getPrivacyNotice(),
                gateway.getHonestTechnicalDisclosure(),
                s.getUpdatedAt()
        );
    }
}
