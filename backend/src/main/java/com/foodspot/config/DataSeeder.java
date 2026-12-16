package com.foodspot.config;

import com.foodspot.admin.FeedbackEntry;
import com.foodspot.admin.FeedbackEntry.FeedbackType;
import com.foodspot.admin.FeedbackRepository;
import com.foodspot.admin.PlatformConfig;
import com.foodspot.admin.PlatformConfigRepository;
import com.foodspot.menu.MenuItem;
import com.foodspot.menu.MenuItemRepository;
import com.foodspot.orders.OrderDtos.OrderDto;
import com.foodspot.orders.OrderDtos.OrderItemRequest;
import com.foodspot.orders.OrderDtos.PlaceOrderRequest;
import com.foodspot.orders.OrderMode;
import com.foodspot.orders.OrderRecord;
import com.foodspot.orders.OrderRepository;
import com.foodspot.orders.OrderService;
import com.foodspot.orders.ServiceType;
import com.foodspot.payments.PaymentMethod;
import com.foodspot.payments.PaymentRecord;
import com.foodspot.payments.PaymentRepository;
import com.foodspot.payments.PaymentStatus;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantRepository;
import com.foodspot.users.Role;
import com.foodspot.users.UserAccount;
import com.foodspot.users.UserRepository;
import com.foodspot.vendors.VendorProfile;
import com.foodspot.vendors.VendorRepository;
import com.foodspot.vendors.VendorStatus;
import com.foodspot.whatsapp.WhatsAppSession;
import com.foodspot.whatsapp.WhatsAppSessionRepository;
import com.foodspot.whatsapp.WhatsAppSessionStatus;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final VendorRepository vendorRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuItemRepository menuItemRepository;
    private final OrderService orderService;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final WhatsAppSessionRepository whatsAppSessionRepository;
    private final FeedbackRepository feedbackRepository;
    private final PlatformConfigRepository configRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            UserRepository userRepository,
            VendorRepository vendorRepository,
            RestaurantRepository restaurantRepository,
            MenuItemRepository menuItemRepository,
            OrderService orderService,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            WhatsAppSessionRepository whatsAppSessionRepository,
            FeedbackRepository feedbackRepository,
            PlatformConfigRepository configRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.vendorRepository = vendorRepository;
        this.restaurantRepository = restaurantRepository;
        this.menuItemRepository = menuItemRepository;
        this.orderService = orderService;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.whatsAppSessionRepository = whatsAppSessionRepository;
        this.feedbackRepository = feedbackRepository;
        this.configRepository = configRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (configRepository.count() == 0) {
            configRepository.save(new PlatformConfig());
        }
        if (userRepository.count() > 0) {
            return;
        }

        String demoPass = passwordEncoder.encode("Demo@123");
        String adminPass = passwordEncoder.encode("Admin@123");

        UserAccount riya = userRepository.save(new UserAccount(
                "u_cust_1", "Riya Sharma", "riya@foodspot.demo", "+919876543210", demoPass, Role.CUSTOMER));
        UserAccount arjun = userRepository.save(new UserAccount(
                "u_cust_2", "Arjun Nair", "arjun@foodspot.demo", "+919811223344", demoPass, Role.CUSTOMER));
        UserAccount ramesh = userRepository.save(new UserAccount(
                "u_own_1", "Ramesh Kumar", "ramesh@foodspot.demo", "+919845011223", demoPass, Role.OWNER));
        UserAccount salim = userRepository.save(new UserAccount(
                "u_own_2", "Salim Khan", "salim@foodspot.demo", "+919740112299", demoPass, Role.OWNER));
        UserAccount anitha = userRepository.save(new UserAccount(
                "u_own_3", "Anitha Shetty", "anitha@foodspot.demo", "+919900112233", demoPass, Role.OWNER));
        UserAccount karthik = new UserAccount(
                "u_kit_1", "Karthik Chef", "kitchen@foodspot.demo", "+919845099887", demoPass, Role.KITCHEN_STAFF);
        userRepository.save(new UserAccount(
                "u_adm_1", "Shravan Admin", "admin@foodspot.demo", "+919000012345", adminPass, Role.ADMIN));

        // Vendor A: Spice Garden
        VendorProfile v1 = new VendorProfile("VND-SPICE", ramesh.getId(), ramesh.getUid(), "Spice Garden", "9845011223");
        v1.setMerchantUpiId("9845011223@okicici");
        v1.setAccountHolderName("Ramesh Kumar");
        v1.setMaskedBankAccount("XXXX 1098");
        v1.setIfscCode("HDFC0001234");
        v1.setStatus(VendorStatus.APPROVED);
        v1 = vendorRepository.save(v1);

        Restaurant r1 = new Restaurant(
                "spice-garden", v1.getId(), ramesh.getUid(),
                "Spice Garden", "Family Hotel & Tiffin Corner",
                "South Indian, Dosa, Idli, Biryani",
                "24 MG Road, Indiranagar, Bengaluru", "9845011223",
                "07:30 AM - 10:30 PM",
                "Authentic stone-ground dosa, steaming idlis, homestyle veg meals & dum biryani.",
                VendorStatus.APPROVED);
        r1.setTablesCsv("1,2,3,4,5,6");
        r1 = restaurantRepository.save(r1);

        // Assign Karthik Chef to Spice Garden
        karthik.setAssignedRestaurantId(r1.getId());
        userRepository.save(karthik);

        // Vendor B: Coastal Biryani Corner
        VendorProfile v2 = new VendorProfile("VND-COASTAL", salim.getId(), salim.getUid(), "Coastal Biryani Corner", "9740112299");
        v2.setMerchantUpiId("9740112299@ybl");
        v2.setAccountHolderName("Salim Khan");
        v2.setMaskedBankAccount("XXXX 4412");
        v2.setIfscCode("SBIN0004321");
        v2.setStatus(VendorStatus.APPROVED);
        v2 = vendorRepository.save(v2);

        Restaurant r2 = new Restaurant(
                "coastal-biryani-corner", v2.getId(), salim.getUid(),
                "Coastal Biryani Corner", "College-Area Fast Kitchen",
                "Biryani, Fried Rice, Parotta, Rolls",
                "12 College Main Road, Mangaluru", "9740112299",
                "11:00 AM - 11:00 PM",
                "Budget-friendly college-area biryani, wok fried rice, and flaky parottas.",
                VendorStatus.APPROVED);
        r2.setTablesCsv("T1,T2,T3,T4");
        r2 = restaurantRepository.save(r2);

        // Vendor C: Pending Approval
        VendorProfile v3 = new VendorProfile("VND-CHAI", anitha.getId(), anitha.getUid(), "Chai Street Corner", "9900112233");
        v3.setMerchantUpiId("9900112233@paytm");
        v3.setStatus(VendorStatus.PENDING);
        v3 = vendorRepository.save(v3);

        Restaurant r3 = new Restaurant(
                "chai-street-corner", v3.getId(), anitha.getUid(),
                "Chai Street Corner", "Street Food Stall",
                "Chai, Vada Pav, Samosa",
                "Opposite Metro Gate 2, Jayanagar", "9900112233",
                "07:00 AM - 09:30 PM",
                "Fresh evening snacks and ginger cardamom masala chai awaiting Admin approval.",
                VendorStatus.PENDING);
        r3.setTablesCsv("Counter,S1,S2");
        r3 = restaurantRepository.save(r3);

        // Menu items for Vendor A (Spice Garden)
        MenuItem a1 = menuItemRepository.save(new MenuItem(r1.getId(), v1.getId(), "Tiffin & Dosas",
                "Masala Dosa", "Crispy golden dosa with spiced potato masala and chutneys", 40.0, 5, true, true, "HD Dosa Photo"));
        MenuItem a2 = menuItemRepository.save(new MenuItem(r1.getId(), v1.getId(), "Tiffin & Dosas",
                "Idli", "Steamed soft idli pair with sambar & coconut chutney", 30.0, 10, true, false, "Steaming Idli Photo"));
        menuItemRepository.save(new MenuItem(r1.getId(), v1.getId(), "Meals",
                "Veg Meals", "Traditional South Indian thali with rice, sambar, rasam & curd", 80.0, 15, true, false, "Thali Photo"));
        MenuItem a4 = menuItemRepository.save(new MenuItem(r1.getId(), v1.getId(), "Biryani",
                "Hyderabadi Dum Biryani", "Slow-cooked aromatic basmati biryani with raita", 220.0, 30, false, true, "Sizzle Photo"));
        menuItemRepository.save(new MenuItem(r1.getId(), v1.getId(), "Beverages",
                "Madras Filter Coffee", "Traditional brass davara froth coffee", 25.0, 5, true, false, "Coffee Clip"));

        // Menu items for Vendor B (Coastal Biryani Corner)
        MenuItem b1 = menuItemRepository.save(new MenuItem(r2.getId(), v2.getId(), "Biryani",
                "Chicken Biryani", "Spiced coastal dum chicken biryani with egg & sherva", 120.0, 30, false, true, "Biryani Photo"));
        MenuItem b2 = menuItemRepository.save(new MenuItem(r2.getId(), v2.getId(), "Chinese & Wok",
                "Veg Fried Rice", "High-flame tossed basmati rice with crunchy veggies", 60.0, 12, true, false, "Wok Photo"));
        menuItemRepository.save(new MenuItem(r2.getId(), v2.getId(), "Breads",
                "Parotta", "Flaky layered Malabar parotta served with salna", 20.0, 8, true, false, "Tawa Photo"));

        // Menu items for Vendor C (Pending)
        menuItemRepository.save(new MenuItem(r3.getId(), v3.getId(), "Street Snacks",
                "Mumbai Butter Vada Pav", "Garlic dry chutney & green chili toasted pav", 40.0, 6, true, true, "Cart Photo"));
        menuItemRepository.save(new MenuItem(r3.getId(), v3.getId(), "Tea & Coolers",
                "Adrak Masala Chai", "Fresh crushed ginger cardamom tea", 20.0, 5, true, false, "Chai Photo"));

        // WhatsApp Sessions (Simulated Local Demo pre-paired for Vendors A & B)
        WhatsAppSession ws1 = new WhatsAppSession(r1.getId(), v1.getId(), ramesh.getUid());
        ws1.setWhatsappNumberMasked("******1223");
        ws1.setConsentAccepted(true);
        ws1.setConsentTimestamp(Instant.now());
        ws1.setStatus(WhatsAppSessionStatus.SIMULATED_CONNECTED);
        whatsAppSessionRepository.save(ws1);

        WhatsAppSession ws2 = new WhatsAppSession(r2.getId(), v2.getId(), salim.getUid());
        ws2.setWhatsappNumberMasked("******2299");
        ws2.setConsentAccepted(true);
        ws2.setConsentTimestamp(Instant.now());
        ws2.setStatus(WhatsAppSessionStatus.SIMULATED_CONNECTED);
        whatsAppSessionRepository.save(ws2);

        // Seed orders to showcase Kitchen Batch Consolidation & Universal Table QR claiming
        OrderDto o1 = orderService.placeOrder(
                new PlaceOrderRequest(r1.getId(),
                        List.of(new OrderItemRequest(a4.getId(), 2), new OrderItemRequest(a1.getId(), 2)),
                        ServiceType.PICKUP, null, null, 35, PaymentMethod.GPAY_UPI,
                        "Reaching soon — will scan table QR on arrival", riya.getFullName()),
                OrderMode.EN_ROUTE_PREORDER, riya.getUid(), riya.getFullName(), true);

        OrderDto o2 = orderService.placeOrder(
                new PlaceOrderRequest(r1.getId(),
                        List.of(new OrderItemRequest(a4.getId(), 1), new OrderItemRequest(a1.getId(), 3)),
                        ServiceType.PICKUP, null, null, 28, PaymentMethod.PHONEPE_UPI,
                        "Family arriving together", arjun.getFullName()),
                OrderMode.EN_ROUTE_PREORDER, arjun.getUid(), arjun.getFullName(), true);

        orderService.placeOrder(
                new PlaceOrderRequest(r1.getId(),
                        List.of(new OrderItemRequest(a2.getId(), 2)),
                        ServiceType.PICKUP, null, null, 20, PaymentMethod.PAY_ON_ARRIVAL,
                        "WhatsApp Pay-on-Arrival sample", "WhatsApp Customer"),
                OrderMode.WHATSAPP_BOT, "wa_guest_seed", "WhatsApp Customer", false);

        orderService.placeOrder(
                new PlaceOrderRequest(r2.getId(),
                        List.of(new OrderItemRequest(b1.getId(), 2), new OrderItemRequest(b2.getId(), 1)),
                        ServiceType.TABLE_SERVICE, "T2", null, 25, PaymentMethod.PAYTM_UPI,
                        "Extra raita please", riya.getFullName()),
                OrderMode.TABLE_QR_DINE_IN, riya.getUid(), riya.getFullName(), true);

        // Save corresponding verified demo payment records for seeded prepaid orders
        seedPaymentRecord(o1, "PAY-SEED-101");
        seedPaymentRecord(o2, "PAY-SEED-102");

        // Seed feedback
        feedbackRepository.save(new FeedbackEntry(r1.getId(), r1.getName(), riya.getUid(), riya.getFullName(),
                o1.orderNumber(), FeedbackType.FEEDBACK, 5, "Food was hot on the table right when I reached!"));
        feedbackRepository.save(new FeedbackEntry(r2.getId(), r2.getName(), arjun.getUid(), arjun.getFullName(),
                null, FeedbackType.FEEDBACK, 4, "Great Chicken Biryani and fast college-hour pickup."));
        feedbackRepository.save(new FeedbackEntry(r1.getId(), r1.getName(), arjun.getUid(), arjun.getFullName(),
                o2.orderNumber(), FeedbackType.COMPLAINT, 3, "Please pack extra sambar for parcel orders."));
    }

    private void seedPaymentRecord(OrderDto dto, String payRef) {
        OrderRecord rec = orderRepository.findByOrderNumberIgnoreCase(dto.orderNumber()).orElse(null);
        if (rec == null) return;
        rec.setPaymentRef(payRef);
        orderRepository.save(rec);
        PaymentRecord pay = new PaymentRecord(
                payRef, "IDEMP-" + payRef, rec.getId(), rec.getOrderNumber(),
                rec.getRestaurantId(), rec.getVendorId(), rec.getCustomerUid(),
                rec.getPaymentMethod(), rec.getTotalInr(), PaymentStatus.VERIFIED_DEMO, "SEED-VERIFIED");
        pay.setVerifiedAt(Instant.now());
        paymentRepository.save(pay);
    }
}
