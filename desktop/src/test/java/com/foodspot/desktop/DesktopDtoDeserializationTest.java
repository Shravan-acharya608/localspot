package com.foodspot.desktop;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.foodspot.desktop.api.DesktopDtos.ApiEnvelope;
import com.foodspot.desktop.api.DesktopDtos.OrderDto;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DesktopDtoDeserializationTest {

    @Test
    void deserializesOrderEnvelopeWithJavaTime() throws Exception {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        String json = """
                {
                  "success": true,
                  "message": "OK",
                  "data": {
                    "id": 1,
                    "orderNumber": "FS-101",
                    "restaurantId": 1,
                    "vendorId": 1,
                    "restaurantName": "Spice Garden",
                    "customerUid": "u_cust_1",
                    "customerName": "Riya Sharma",
                    "mode": "EN_ROUTE_PREORDER",
                    "serviceType": "PICKUP",
                    "tableNumber": null,
                    "servingTime": "13:00:00",
                    "prepStartTime": "12:30:00",
                    "paymentMethod": "GPAY_UPI",
                    "paymentStatus": "VERIFIED_DEMO",
                    "paymentRef": "PAY-101",
                    "orderStatus": "SCHEDULED",
                    "subtotalInr": 80.0,
                    "taxInr": 4.0,
                    "totalInr": 84.0,
                    "kitchenNote": "Hot",
                    "lines": []
                  }
                }
                """;
        ApiEnvelope<OrderDto> env = mapper.readValue(json, new TypeReference<>() {});
        assertTrue(env.success());
        assertEquals("FS-101", env.data().orderNumber());
        assertEquals(13, env.data().servingTime().getHour());
        assertEquals(12, env.data().prepStartTime().getHour());
    }
}
