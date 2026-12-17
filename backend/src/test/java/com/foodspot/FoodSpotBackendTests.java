package com.foodspot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodspot.menu.MenuItem;
import com.foodspot.menu.MenuItemRepository;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantRepository;
import com.foodspot.vendors.VendorStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FoodSpotBackendTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(java.util.Map.of("email", email, "password", password));
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
    }

    @Test
    void exclusiveRoleEnforcementBlocksCrossRoleRegistration() throws Exception {
        String registerBody = """
                {
                  "fullName": "Riya Duplicate",
                  "email": "riya@foodspot.demo",
                  "phone": "9876543210",
                  "password": "Password@123",
                  "role": "OWNER"
                }
                """;
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isConflict());

        // Owners, Kitchen Staff, and Admins cannot access Customer-only ordering routes
        String ownerToken = loginAndGetToken("ramesh@foodspot.demo", "Demo@123");
        String kitchenToken = loginAndGetToken("kitchen@foodspot.demo", "Demo@123");
        mockMvc.perform(get("/api/orders/my")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/my")
                        .header("Authorization", "Bearer " + kitchenToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void dualQrGenerationAndResolutionIsolatesSpecificRestaurant() throws Exception {
        Restaurant spiceGarden = restaurantRepository.findByRestaurantCodeIgnoreCase("spice-garden").orElseThrow();

        // Both General Restaurant QR and Universal Table QR return real PNG bytes
        byte[] generalPng = mockMvc.perform(get("/api/qr/" + spiceGarden.getId() + "/general.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(generalPng.length).isGreaterThan(200);

        byte[] tablePng = mockMvc.perform(get("/api/qr/" + spiceGarden.getId() + "/table.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(tablePng.length).isGreaterThan(200);

        mockMvc.perform(get("/api/qr/resolve").param("payload", "foodspot://table/spice-garden"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.qrType").value("UNIVERSAL_TABLE"))
                .andExpect(jsonPath("$.data.restaurant.name").value("Spice Garden"));
    }

    @Test
    void preorderUpiVerificationAndUnauthorizedTableLinkBlocked() throws Exception {
        String riyaToken = loginAndGetToken("riya@foodspot.demo", "Demo@123");
        String arjunToken = loginAndGetToken("arjun@foodspot.demo", "Demo@123");

        Restaurant spiceGarden = restaurantRepository.findByRestaurantCodeIgnoreCase("spice-garden").orElseThrow();
        MenuItem dosa = menuItemRepository.findByRestaurantIdAndAvailableTrueOrderByCategoryAscNameAsc(spiceGarden.getId())
                .stream().filter(m -> m.getName().equals("Masala Dosa")).findFirst().orElseThrow();

        String orderReq = """
                {
                  "restaurantId": %d,
                  "items": [{"menuItemId": %d, "quantity": 2}],
                  "serviceType": "PICKUP",
                  "arrivalMinutesFromNow": 35,
                  "paymentMethod": "GPAY_UPI",
                  "kitchenNote": "Test preorder"
                }
                """.formatted(spiceGarden.getId(), dosa.getId());

        MvcResult placedRes = mockMvc.perform(post("/api/orders/preorder")
                        .header("Authorization", "Bearer " + riyaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("PENDING_PAYMENT"))
                .andReturn();
        String orderNumber = objectMapper.readTree(placedRes.getResponse().getContentAsString())
                .path("data").path("orderNumber").asText();

        // Initiate Demo UPI Payment
        String initReq = """
                {"orderNumber": "%s", "method": "GPAY_UPI", "idempotencyKey": "idemp-test-%s"}
                """.formatted(orderNumber, orderNumber);
        MvcResult initRes = mockMvc.perform(post("/api/payments/initiate")
                        .header("Authorization", "Bearer " + riyaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.demoMode").value(true))
                .andReturn();
        JsonNode payData = objectMapper.readTree(initRes.getResponse().getContentAsString()).path("data");
        String payRef = payData.path("paymentRef").asText();
        String vToken = payData.path("verificationToken").asText();

        // Server-side verification
        String verifyReq = """
                {"paymentRef": "%s", "verificationToken": "%s"}
                """.formatted(payRef, vToken);
        mockMvc.perform(post("/api/payments/verify-demo")
                        .header("Authorization", "Bearer " + riyaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("VERIFIED_DEMO"));

        // Duplicate payment attempt must be blocked
        mockMvc.perform(post("/api/payments/initiate")
                        .header("Authorization", "Bearer " + riyaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initReq))
                .andExpect(status().isConflict());

        // Unauthorized customer (Arjun) must NOT be able to link Riya's order to a table
        String linkReq = """
                {"restaurantId": %d, "tableNumber": "3"}
                """.formatted(spiceGarden.getId());
        mockMvc.perform(post("/api/orders/" + orderNumber + "/link-table")
                        .header("Authorization", "Bearer " + arjunToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(linkReq))
                .andExpect(status().isForbidden());

        // Riya herself CAN link her prepaid order to Table 3 via Universal Table QR
        mockMvc.perform(post("/api/orders/" + orderNumber + "/link-table")
                        .header("Authorization", "Bearer " + riyaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(linkReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tableNumber").value("3"));
    }

    @Test
    void chatbotAndWhatsAppEnforceVendorIsolationAndOrderingFlow() throws Exception {
        Restaurant vendorA = restaurantRepository.findByRestaurantCodeIgnoreCase("spice-garden").orElseThrow();
        Restaurant vendorB = restaurantRepository.findByRestaurantCodeIgnoreCase("coastal-biryani-corner").orElseThrow();

        // Vendor A menu never leaks Vendor B's Chicken Biryani
        MvcResult menuA = mockMvc.perform(post("/api/whatsapp/simulate/incoming")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"restaurantId": %d, "customerPhoneOrSession": "9998887776", "message": "Show menu"}
                                """.formatted(vendorA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.simulatedChannel").value(true))
                .andReturn();
        String replyA = objectMapper.readTree(menuA.getResponse().getContentAsString()).path("data").path("reply").asText();
        assertThat(replyA).contains("Masala Dosa");
        assertThat(replyA).doesNotContain("Veg Fried Rice");

        // Vendor B multi-turn ordering via Chatbot
        String session = "test-chat-vb";
        mockMvc.perform(post("/api/chatbot/message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"restaurantId": %d, "sessionId": "%s", "message": "2 Chicken Biryani"}
                                """.formatted(vendorB.getId(), session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("AWAITING_SERVING_TIME"));

        mockMvc.perform(post("/api/chatbot/message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"restaurantId": %d, "sessionId": "%s", "message": "1 PM"}
                                """.formatted(vendorB.getId(), session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("AWAITING_SERVICE_TYPE"));

        mockMvc.perform(post("/api/chatbot/message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"restaurantId": %d, "sessionId": "%s", "message": "Pickup"}
                                """.formatted(vendorB.getId(), session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("AWAITING_CONFIRMATION"));

        mockMvc.perform(post("/api/chatbot/message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"restaurantId": %d, "sessionId": "%s", "message": "Yes"}
                                """.formatted(vendorB.getId(), session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("AWAITING_PAYMENT"));

        mockMvc.perform(post("/api/chatbot/message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"restaurantId": %d, "sessionId": "%s", "message": "pay"}
                                """.formatted(vendorB.getId(), session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("VERIFIED_DEMO"));
    }

    @Test
    void vendorOwnershipIsolationAndAdminApprovalWork() throws Exception {
        String rameshToken = loginAndGetToken("ramesh@foodspot.demo", "Demo@123");
        String adminToken = loginAndGetToken("admin@foodspot.demo", "Admin@123");

        Restaurant vendorB = restaurantRepository.findByRestaurantCodeIgnoreCase("coastal-biryani-corner").orElseThrow();
        Restaurant vendorC = restaurantRepository.findByRestaurantCodeIgnoreCase("chai-street-corner").orElseThrow();

        // Ramesh (Owner of Vendor A) must be forbidden from adding dishes to Vendor B
        mockMvc.perform(post("/api/owner/restaurants/" + vendorB.getId() + "/menu")
                        .header("Authorization", "Bearer " + rameshToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Test","name":"Fake Dish","priceInr":50,"prepMinutes":10,"veg":true,"available":true}
                                """))
                .andExpect(status().isForbidden());

        // Customer cannot access admin overview
        String riyaToken = loginAndGetToken("riya@foodspot.demo", "Demo@123");
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + riyaToken))
                .andExpect(status().isForbidden());

        // Admin approves pending Vendor C
        mockMvc.perform(post("/api/admin/restaurants/" + vendorC.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(VendorStatus.APPROVED.name()));
    }
}
