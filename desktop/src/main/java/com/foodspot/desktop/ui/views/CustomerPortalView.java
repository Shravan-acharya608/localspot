package com.foodspot.desktop.ui.views;

import com.foodspot.desktop.api.DesktopDtos.*;
import com.foodspot.desktop.api.FoodSpotApiClient;
import com.foodspot.desktop.api.FoodSpotApiClient.ApiClientException;
import com.foodspot.desktop.ui.FxTheme;
import com.foodspot.desktop.ui.Navigator;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class CustomerPortalView extends BorderPane {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final FoodSpotApiClient api;
    private final Navigator navigator;

    private final TabPane rootTabs = new TabPane();
    private final Tab browseTab = new Tab("Browse & Order");
    private final Tab ordersTab = new Tab("My Orders & Receipts");
    private final Tab chatbotTab = new Tab("Food Spot Chatbot");
    private final Tab profileTab = new Tab("Profile & Payments");

    // Browse vs Restaurant Detail inside Browse tab
    private final StackPane browseStack = new StackPane();
    private final BorderPane discoveryPane = new BorderPane();
    private final BorderPane detailPane = new BorderPane();

    // Discovery widgets
    private final TextField searchField = new TextField();
    private final CheckBox vegOnlyCheck = new CheckBox("Veg Only");
    private final VBox restaurantsBox = new VBox(12);
    private final VBox dishMatchesBox = new VBox(8);

    // Restaurant Detail state
    private RestaurantPublicDto activeRestaurant;
    private boolean tableQrMode = false;
    private List<MenuItemDto> activeMenu = List.of();
    private final Map<Long, Integer> cartQty = new LinkedHashMap<>();

    private final Label detailTitleLbl = FxTheme.title("");
    private final Label detailMetaLbl = FxTheme.muted("");
    private final Label modeBadge = FxTheme.badge("ONLINE EN-ROUTE PRE-ORDER", FxTheme.AMBER_SOFT, Color.web("#92400E"));
    private final HBox tablePickerRow = new HBox(10);
    private final ComboBox<String> tableCombo = new ComboBox<>();
    private final VBox claimBannerBox = FxTheme.banner(FxTheme.ACCENT_SOFT, FxTheme.ACCENT);
    private final VBox menuItemsBox = new VBox(10);
    private final VBox reviewsBox = new VBox(6);
    private final HBox stickyCartBar = new HBox(12);
    private final Label stickyCartLabel = FxTheme.h3("");

    // Orders & Profile widgets
    private final VBox ordersListBox = new VBox(10);
    private final VBox paymentHistoryBox = new VBox(8);
    private final TextField profNameField = new TextField();
    private final TextField profPhoneField = new TextField();
    private final Label profEmailLabel = FxTheme.muted("");

    // Chatbot widgets
    private final ComboBox<RestaurantPublicDto> chatRestCombo = new ComboBox<>();
    private final VBox chatMessagesBox = new VBox(8);
    private final ScrollPane chatScroll = FxTheme.cleanScroll(chatMessagesBox);
    private final TextField chatInput = new TextField();
    private final String chatSessionId = "desktop-" + UUID.randomUUID().toString().substring(0, 8);

    public CustomerPortalView(FoodSpotApiClient api, Navigator navigator) {
        this.api = api;
        this.navigator = navigator;
        setBackground(FxTheme.bg(FxTheme.BG, 0));
        buildUi();
    }

    private void buildUi() {
        rootTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        browseTab.setContent(buildBrowseTab());
        ordersTab.setContent(buildOrdersTab());
        chatbotTab.setContent(buildChatbotTab());
        profileTab.setContent(buildProfileTab());

        rootTabs.getTabs().addAll(browseTab, ordersTab, chatbotTab, profileTab);
        rootTabs.getSelectionModel().selectedItemProperty().addListener((obs, oldT, newT) -> {
            if (newT == ordersTab) refreshOrders();
            else if (newT == profileTab) refreshProfileAndPayments();
        });
        setCenter(rootTabs);
    }

    private Node buildBrowseTab() {
        buildDiscoveryPane();
        buildDetailPane();
        browseStack.getChildren().addAll(discoveryPane, detailPane);
        detailPane.setVisible(false);
        return browseStack;
    }

    private void buildDiscoveryPane() {
        discoveryPane.setPadding(new Insets(16));

        VBox topCard = FxTheme.card(14);
        HBox searchRow = new HBox(10);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        searchField.setPromptText("Search restaurants, cuisines, or dishes (e.g. Masala Dosa, Biryani)...");
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchField.setOnAction(e -> refreshRestaurants());

        vegOnlyCheck.setOnAction(e -> renderActiveMenu());

        Button searchBtn = FxTheme.primaryButton("Search");
        searchBtn.setOnAction(e -> refreshRestaurants());

        Button qrScanBtn = FxTheme.accentButton("Scan QR Code (General / Table)");
        qrScanBtn.setOnAction(e -> openQrScannerModal());

        searchRow.getChildren().addAll(searchField, searchBtn, qrScanBtn);
        topCard.getChildren().addAll(FxTheme.h2("Explore Approved Food Vendors & Street Stalls"), searchRow);
        discoveryPane.setTop(topCard);
        BorderPane.setMargin(topCard, new Insets(0, 0, 14, 0));

        VBox centerContent = new VBox(14);
        centerContent.getChildren().addAll(restaurantsBox, dishMatchesBox);
        discoveryPane.setCenter(FxTheme.cleanScroll(centerContent));
    }

    private void buildDetailPane() {
        detailPane.setPadding(new Insets(16));

        VBox header = FxTheme.card(14);
        HBox navRow = new HBox(10);
        navRow.setAlignment(Pos.CENTER_LEFT);
        Button backBtn = FxTheme.outlineButton("<- All Restaurants");
        backBtn.setOnAction(e -> {
            cartQty.clear();
            detailPane.setVisible(false);
            discoveryPane.setVisible(true);
            refreshData();
        });
        Button toggleModeBtn = FxTheme.outlineButton("Switch En-Route / Universal Table QR Mode");
        toggleModeBtn.setOnAction(e -> {
            tableQrMode = !tableQrMode;
            renderRestaurantDetail();
        });
        Button openChatBtn = FxTheme.accentButton("Open Food Spot Chatbot");
        openChatBtn.setOnAction(e -> openChatbotForRestaurant(activeRestaurant));
        navRow.getChildren().addAll(backBtn, toggleModeBtn, openChatBtn, modeBadge);

        tablePickerRow.setAlignment(Pos.CENTER_LEFT);
        tablePickerRow.getChildren().addAll(FxTheme.h3("Select Table #:"), tableCombo);

        header.getChildren().addAll(navRow, detailTitleLbl, detailMetaLbl, tablePickerRow, claimBannerBox);
        detailPane.setTop(header);
        BorderPane.setMargin(header, new Insets(0, 0, 12, 0));

        VBox menuAndReviews = new VBox(14);
        HBox filterBar = new HBox(10);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.getChildren().addAll(FxTheme.h2("Live Menu"), vegOnlyCheck);
        menuAndReviews.getChildren().addAll(filterBar, menuItemsBox, new Separator(), FxTheme.h3("Customer Ratings & Feedback"), reviewsBox);
        detailPane.setCenter(FxTheme.cleanScroll(menuAndReviews));

        stickyCartBar.setBackground(FxTheme.bg(Color.WHITE, 10));
        stickyCartBar.setBorder(new Border(new BorderStroke(FxTheme.PRIMARY, BorderStrokeStyle.SOLID, new CornerRadii(10), new BorderWidths(2, 1, 1, 1))));
        stickyCartBar.setPadding(new Insets(12, 16, 12, 16));
        stickyCartBar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(stickyCartLabel, Priority.ALWAYS);

        Button clearBtn = FxTheme.outlineButton("Clear Cart");
        clearBtn.setOnAction(e -> {
            cartQty.clear();
            renderActiveMenu();
        });
        Button checkoutBtn = FxTheme.primaryButton("Review Cart & Checkout ->");
        checkoutBtn.setOnAction(e -> openCheckoutDialog());
        stickyCartBar.getChildren().addAll(stickyCartLabel, clearBtn, checkoutBtn);
        stickyCartBar.setVisible(false);
        stickyCartBar.setManaged(false);
        detailPane.setBottom(stickyCartBar);
        BorderPane.setMargin(stickyCartBar, new Insets(10, 0, 0, 0));
    }

    private Node buildOrdersTab() {
        VBox root = new VBox(12);
        root.setPadding(new Insets(16));
        HBox top = new HBox(10);
        top.setAlignment(Pos.CENTER_LEFT);
        Label h = FxTheme.title("My Orders, Status Tracking & Receipts");
        HBox.setHgrow(h, Priority.ALWAYS);
        Button refBtn = FxTheme.outlineButton("Refresh Orders");
        refBtn.setOnAction(e -> refreshOrders());
        top.getChildren().addAll(h, refBtn);
        root.getChildren().addAll(top, FxTheme.cleanScroll(ordersListBox));
        return root;
    }

    private Node buildChatbotTab() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(16));

        HBox topBar = FxTheme.hCard(12);
        topBar.setAlignment(Pos.CENTER_LEFT);
        Label lbl = FxTheme.h3("Select Vendor for Chatbot:");
        chatRestCombo.setPrefWidth(280);
        chatRestCombo.setOnAction(e -> {
            RestaurantPublicDto r = chatRestCombo.getValue();
            if (r != null) {
                chatMessagesBox.getChildren().clear();
                addChatBubble(true, "Connected Food Spot Chatbot to " + r.name()
                        + " (strict vendor isolation active). Say 'Hi' or 'Show menu' to start!");
            }
        });
        topBar.getChildren().addAll(lbl, chatRestCombo);
        root.setTop(topBar);
        BorderPane.setMargin(topBar, new Insets(0, 0, 10, 0));

        // Left Quick Prompts + Right Chat Canvas
        VBox quickCol = FxTheme.card(12);
        quickCol.setPrefWidth(240);
        quickCol.getChildren().add(FxTheme.h3("Quick Test Prompts"));
        for (String prompt : List.of("Hi", "Show menu", "What is today's special?",
                "2 Masala Dosa", "1 PM", "Pickup", "Yes", "pay", "What is my order status?")) {
            Button qb = FxTheme.outlineButton(prompt);
            qb.setMaxWidth(Double.MAX_VALUE);
            qb.setOnAction(e -> sendChatPrompt(prompt));
            quickCol.getChildren().add(qb);
        }
        root.setLeft(quickCol);
        BorderPane.setMargin(quickCol, new Insets(0, 12, 0, 0));

        VBox chatCard = FxTheme.card(12);
        VBox.setVgrow(chatScroll, Priority.ALWAYS);
        chatMessagesBox.setPadding(new Insets(6));
        HBox inputRow = new HBox(8);
        chatInput.setPromptText("Message Food Spot Chatbot (e.g., '2 Masala Dosa', '1 PM', 'Yes', 'pay')...");
        HBox.setHgrow(chatInput, Priority.ALWAYS);
        chatInput.setOnAction(e -> sendChatPrompt(chatInput.getText()));
        Button sendBtn = FxTheme.primaryButton("Send");
        sendBtn.setOnAction(e -> sendChatPrompt(chatInput.getText()));
        inputRow.getChildren().addAll(chatInput, sendBtn);
        chatCard.getChildren().addAll(chatScroll, inputRow);
        root.setCenter(chatCard);

        return root;
    }

    private Node buildProfileTab() {
        VBox root = new VBox(14);
        root.setPadding(new Insets(16));

        HBox cols = new HBox(14);
        VBox profCard = FxTheme.card(16);
        HBox.setHgrow(profCard, Priority.ALWAYS);
        profCard.getChildren().addAll(FxTheme.h2("My Profile"), profEmailLabel,
                new Label("Full Name:"), profNameField,
                new Label("Phone:"), profPhoneField);
        Button saveProfBtn = FxTheme.primaryButton("Save Profile");
        saveProfBtn.setOnAction(e -> {
            if (!api.isAuthenticated()) {
                FxTheme.showError("Sign In Required", "Walk-in guests do not have a saved profile.");
                return;
            }
            CompletableFuture.runAsync(() -> {
                try {
                    api.updateMyProfile(profNameField.getText().trim(), profPhoneField.getText().trim());
                    Platform.runLater(() -> {
                        FxTheme.showInfo("Updated", "Profile updated!");
                        navigator.setFooterStatus("Profile updated");
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Update Failed", ex.getMessage()));
                }
            });
        });

        PasswordField curPw = new PasswordField();
        curPw.setPromptText("Current Password");
        PasswordField newPw = new PasswordField();
        newPw.setPromptText("New Password (min 6 chars)");
        Button chgPwBtn = FxTheme.outlineButton("Change Password");
        chgPwBtn.setOnAction(e -> {
            if (!api.isAuthenticated()) return;
            CompletableFuture.runAsync(() -> {
                try {
                    api.changeMyPassword(curPw.getText(), newPw.getText());
                    Platform.runLater(() -> {
                        curPw.clear();
                        newPw.clear();
                        FxTheme.showInfo("Password Changed", "Your password has been updated.");
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Error", ex.getMessage()));
                }
            });
        });
        profCard.getChildren().addAll(saveProfBtn, new Separator(), FxTheme.h3("Change Password"), curPw, newPw, chgPwBtn);

        VBox payCard = FxTheme.card(16);
        HBox.setHgrow(payCard, Priority.ALWAYS);
        payCard.getChildren().addAll(FxTheme.h2("My Payment History (DEMO MODE)"), FxTheme.cleanScroll(paymentHistoryBox));

        cols.getChildren().addAll(profCard, payCard);
        root.getChildren().add(cols);
        return root;
    }

    public void refreshData() {
        refreshRestaurants();
        if (api.isAuthenticated()) {
            refreshOrders();
            refreshProfileAndPayments();
        }
    }

    public void openRestaurant(RestaurantPublicDto restaurant, boolean tableMode) {
        if (restaurant == null) return;
        this.activeRestaurant = restaurant;
        this.tableQrMode = tableMode;
        this.cartQty.clear();
        rootTabs.getSelectionModel().select(browseTab);
        discoveryPane.setVisible(false);
        detailPane.setVisible(true);
        renderRestaurantDetail();
    }

    public void openChatbotForRestaurant(RestaurantPublicDto restaurant) {
        rootTabs.getSelectionModel().select(chatbotTab);
        if (restaurant != null) {
            for (RestaurantPublicDto item : chatRestCombo.getItems()) {
                if (item.id().equals(restaurant.id())) {
                    chatRestCombo.setValue(item);
                    break;
                }
            }
        }
    }

    public void openQrScannerModal() {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Food Spot QR Code Scanner (Two-QR System)");
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox box = new VBox(10);
        box.setPadding(new Insets(12));
        box.setPrefWidth(480);

        Label info = FxTheme.muted("Enter or select a restaurant QR payload.\n"
                + "• General QR: foodspot://restaurant/{code} -> En-Route Preorder\n"
                + "• Universal Table QR: foodspot://table/{code} -> Dine-In / Link Existing Order");

        TextField payloadField = new TextField("foodspot://table/spice-garden");
        ComboBox<String> presets = new ComboBox<>();
        presets.getItems().addAll(
                "foodspot://table/spice-garden",
                "foodspot://restaurant/spice-garden",
                "foodspot://table/coastal-biryani-corner",
                "foodspot://restaurant/coastal-biryani-corner"
        );
        presets.setMaxWidth(Double.MAX_VALUE);
        presets.setOnAction(e -> {
            if (presets.getValue() != null) payloadField.setText(presets.getValue());
        });

        Button scanBtn = FxTheme.primaryButton("Scan & Open Restaurant ->");
        scanBtn.setOnAction(e -> {
            String payload = payloadField.getText().trim();
            CompletableFuture.runAsync(() -> {
                try {
                    QrResolveResponse res = api.resolveQr(payload);
                    Platform.runLater(() -> {
                        dlg.close();
                        boolean tbl = "UNIVERSAL_TABLE".equals(res.qrType());
                        openRestaurant(res.restaurant(), tbl);
                        navigator.setFooterStatus(res.instructions());
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("QR Scan Error", ex.getMessage()));
                }
            });
        });

        box.getChildren().addAll(info, new Label("Quick Demo QR Payloads:"), presets,
                new Label("Or Paste QR Payload:"), payloadField, scanBtn);
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }

    private void refreshRestaurants() {
        String q = searchField.getText().trim();
        CompletableFuture.runAsync(() -> {
            try {
                List<RestaurantPublicDto> list = api.browseRestaurants(q);
                List<MenuItemDto> dishMatches = q.isBlank() ? List.of() : api.searchDishes(q);
                Platform.runLater(() -> {
                    restaurantsBox.getChildren().clear();
                    chatRestCombo.getItems().setAll(list);
                    if (chatRestCombo.getValue() == null && !list.isEmpty()) {
                        chatRestCombo.setValue(list.get(0));
                    }
                    if (list.isEmpty()) {
                        restaurantsBox.getChildren().add(FxTheme.muted("No approved restaurants matched your search."));
                    } else {
                        for (RestaurantPublicDto r : list) {
                            restaurantsBox.getChildren().add(buildRestaurantCard(r));
                        }
                    }

                    dishMatchesBox.getChildren().clear();
                    if (!dishMatches.isEmpty()) {
                        dishMatchesBox.getChildren().add(FxTheme.h3("Matching Dishes (" + dishMatches.size() + ")"));
                        for (MenuItemDto m : dishMatches) {
                            HBox row = FxTheme.hCard(10);
                            row.setAlignment(Pos.CENTER_LEFT);
                            VBox info = new VBox(2);
                            HBox.setHgrow(info, Priority.ALWAYS);
                            info.getChildren().addAll(
                                    FxTheme.h3(m.name() + " — Rs " + String.format(Locale.ROOT, "%.0f", m.priceInr())),
                                    FxTheme.muted(m.category() + " | Prep " + m.prepMinutes() + "m | " + (m.veg() ? "VEG" : "NON-VEG"))
                            );
                            Button goBtn = FxTheme.outlineButton("View Restaurant ->");
                            goBtn.setOnAction(ev -> list.stream()
                                    .filter(rr -> rr.id().equals(m.restaurantId()))
                                    .findFirst().ifPresent(rr -> openRestaurant(rr, false)));
                            row.getChildren().addAll(info, goBtn);
                            dishMatchesBox.getChildren().add(row);
                        }
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> restaurantsBox.getChildren().setAll(FxTheme.muted("Unable to load restaurants: " + ex.getMessage())));
            }
        });
    }

    private Node buildRestaurantCard(RestaurantPublicDto r) {
        HBox card = FxTheme.hCard(14);
        card.setAlignment(Pos.CENTER_LEFT);

        Node avatar;
        if (r.logoBase64() != null && !r.logoBase64().isBlank()) {
            try {
                byte[] bytes = Base64.getDecoder().decode(r.logoBase64());
                ImageView iv = new ImageView(new Image(new ByteArrayInputStream(bytes), 64, 64, true, true));
                avatar = iv;
            } catch (Exception ex) {
                avatar = buildMonogram(r.name());
            }
        } else {
            avatar = buildMonogram(r.name());
        }

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);
        HBox head = new HBox(8);
        head.setAlignment(Pos.CENTER_LEFT);
        Label nameLbl = FxTheme.h2(r.name());
        Label typeBadge = FxTheme.badge(r.vendorType(), FxTheme.SURFACE_ALT, FxTheme.TEXT);
        String ratingText = r.feedbackCount() > 0 ? ("★ " + r.averageRating() + " (" + r.feedbackCount() + ")") : "★ New";
        Label ratingBadge = FxTheme.badge(ratingText, FxTheme.AMBER_SOFT, Color.web("#92400E"));
        head.getChildren().addAll(nameLbl, typeBadge, ratingBadge);

        Label meta = FxTheme.muted(r.cuisines() + "  •  " + r.operatingHours() + "  •  " + r.address());
        Label desc = FxTheme.body(r.description());
        info.getChildren().addAll(head, meta, desc);

        VBox btns = new VBox(6);
        btns.setPrefWidth(210);
        Button openBtn = FxTheme.primaryButton("Open Menu & Pre-Order");
        openBtn.setMaxWidth(Double.MAX_VALUE);
        openBtn.setOnAction(e -> openRestaurant(r, false));

        Button qrBtn = FxTheme.accentButton("Universal Table QR");
        qrBtn.setMaxWidth(Double.MAX_VALUE);
        qrBtn.setOnAction(e -> openRestaurant(r, true));

        Button chatBtn = FxTheme.outlineButton("Food Spot Chatbot");
        chatBtn.setMaxWidth(Double.MAX_VALUE);
        chatBtn.setOnAction(e -> openChatbotForRestaurant(r));

        btns.getChildren().addAll(openBtn, qrBtn, chatBtn);
        card.getChildren().addAll(avatar, info, btns);
        return card;
    }

    private Node buildMonogram(String name) {
        String initial = (name == null || name.isBlank()) ? "F" : name.substring(0, 1).toUpperCase(Locale.ROOT);
        StackPane sp = new StackPane();
        sp.setPrefSize(60, 60);
        sp.setMinSize(60, 60);
        sp.setBackground(FxTheme.bg(FxTheme.PRIMARY_SOFT, 12));
        sp.setBorder(FxTheme.border(FxTheme.PRIMARY, 12, 1));
        Label l = new Label(initial);
        l.setFont(FxTheme.FONT_HERO);
        l.setTextFill(FxTheme.PRIMARY);
        sp.getChildren().add(l);
        return sp;
    }

    private void renderRestaurantDetail() {
        if (activeRestaurant == null) return;
        detailTitleLbl.setText(activeRestaurant.name());
        detailMetaLbl.setText(activeRestaurant.cuisines() + "  •  " + activeRestaurant.address()
                + "  •  Hours: " + activeRestaurant.operatingHours()
                + (activeRestaurant.merchantUpiId() != null && !activeRestaurant.merchantUpiId().isBlank()
                ? "  •  Merchant UPI: " + activeRestaurant.merchantUpiId() : ""));

        if (tableQrMode) {
            modeBadge.setText("UNIVERSAL TABLE QR DINE-IN (NO LOGIN NEEDED)");
            modeBadge.setBackground(FxTheme.bg(FxTheme.ACCENT_SOFT, 20));
            modeBadge.setTextFill(FxTheme.ACCENT_DARK);
            tablePickerRow.setVisible(true);
            tablePickerRow.setManaged(true);
            tableCombo.getItems().setAll(activeRestaurant.tables());
            if (!activeRestaurant.tables().isEmpty()) {
                tableCombo.setValue(activeRestaurant.tables().get(0));
            }
        } else {
            modeBadge.setText("GENERAL RESTAURANT QR — ONLINE PRE-ORDER");
            modeBadge.setBackground(FxTheme.bg(FxTheme.AMBER_SOFT, 20));
            modeBadge.setTextFill(Color.web("#92400E"));
            tablePickerRow.setVisible(false);
            tablePickerRow.setManaged(false);
        }

        claimBannerBox.setVisible(false);
        claimBannerBox.setManaged(false);
        claimBannerBox.getChildren().clear();

        CompletableFuture.runAsync(() -> {
            try {
                List<MenuItemDto> menu = api.getPublicMenu(activeRestaurant.id());
                List<FeedbackDto> feedback = api.getPublicFeedback(activeRestaurant.id());
                List<OrderDto> claimable = (tableQrMode && api.isAuthenticated()
                        && "CUSTOMER".equals(api.getCurrentUser().role()))
                        ? api.getClaimableOrders(activeRestaurant.id())
                        : List.of();

                Platform.runLater(() -> {
                    activeMenu = menu;
                    renderActiveMenu();
                    renderFeedbackList(feedback);
                    renderClaimableBanner(claimable);
                });
            } catch (ApiClientException ex) {
                Platform.runLater(() -> FxTheme.showError("Menu Load Error", ex.getMessage()));
            }
        });
    }

    private void renderClaimableBanner(List<OrderDto> claimable) {
        claimBannerBox.getChildren().clear();
        if (claimable.isEmpty()) {
            claimBannerBox.setVisible(false);
            claimBannerBox.setManaged(false);
            return;
        }
        claimBannerBox.setVisible(true);
        claimBannerBox.setManaged(true);
        OrderDto pre = claimable.get(0);
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        Label lbl = FxTheme.body("Prepaid Advance Booking Found: " + pre.orderNumber()
                + " (Serve " + pre.servingTime().format(TIME_FMT) + "). Link it to your table without paying again!");
        HBox.setHgrow(lbl, Priority.ALWAYS);
        Button linkBtn = FxTheme.accentButton("Link " + pre.orderNumber() + " to Selected Table");
        linkBtn.setOnAction(e -> {
            String tbl = tableCombo.getValue();
            if (tbl == null || tbl.isBlank()) {
                FxTheme.showError("Select Table", "Pick your table number first.");
                return;
            }
            CompletableFuture.runAsync(() -> {
                try {
                    api.linkOrderToTable(pre.orderNumber(), activeRestaurant.id(), tbl);
                    Platform.runLater(() -> {
                        FxTheme.showInfo("Linked to Table " + tbl,
                                "Order " + pre.orderNumber() + " is now linked to Table " + tbl + ". Kitchen has been notified!");
                        renderRestaurantDetail();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Link Failed", ex.getMessage()));
                }
            });
        });
        row.getChildren().addAll(lbl, linkBtn);
        claimBannerBox.getChildren().add(row);
    }

    private void renderActiveMenu() {
        menuItemsBox.getChildren().clear();
        boolean vegOnly = vegOnlyCheck.isSelected();
        for (MenuItemDto item : activeMenu) {
            if (vegOnly && !item.veg()) continue;
            menuItemsBox.getChildren().add(buildDishRow(item));
        }
        if (menuItemsBox.getChildren().isEmpty()) {
            menuItemsBox.getChildren().add(FxTheme.muted("No dishes match your filter."));
        }
        updateStickyCartBar();
    }

    private Node buildDishRow(MenuItemDto item) {
        HBox row = FxTheme.hCard(12);
        row.setAlignment(Pos.CENTER_LEFT);

        Node thumb;
        if (item.imageBase64() != null && !item.imageBase64().isBlank()) {
            try {
                byte[] bytes = Base64.getDecoder().decode(item.imageBase64());
                thumb = new ImageView(new Image(new ByteArrayInputStream(bytes), 64, 64, true, true));
            } catch (Exception ex) {
                thumb = buildDishBadge(item);
            }
        } else {
            thumb = buildDishBadge(item);
        }

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);
        HBox badges = new HBox(6);
        badges.setAlignment(Pos.CENTER_LEFT);
        badges.getChildren().add(FxTheme.badge(item.veg() ? "VEG" : "NON-VEG",
                item.veg() ? FxTheme.ACCENT_SOFT : FxTheme.PRIMARY_SOFT,
                item.veg() ? FxTheme.ACCENT_DARK : FxTheme.PRIMARY_DARK));
        badges.getChildren().add(FxTheme.badge("Prep " + item.prepMinutes() + "m", FxTheme.SURFACE_ALT, FxTheme.TEXT));
        if (item.todaySpecial()) {
            badges.getChildren().add(FxTheme.badge("TODAY'S SPECIAL", FxTheme.AMBER_SOFT, Color.web("#92400E")));
        }

        Label title = FxTheme.h3(item.name() + " — Rs " + String.format(Locale.ROOT, "%.2f", item.priceInr()));
        Label desc = FxTheme.muted(item.category() + "  •  " + item.description());
        info.getChildren().addAll(badges, title, desc);

        HBox controls = new HBox(6);
        controls.setAlignment(Pos.CENTER_RIGHT);
        if (!item.available()) {
            Button out = FxTheme.outlineButton("Out of Stock");
            out.setDisable(true);
            controls.getChildren().add(out);
        } else {
            int q = cartQty.getOrDefault(item.id(), 0);
            if (q == 0) {
                Button add = FxTheme.primaryButton("+ Add");
                add.setOnAction(e -> {
                    cartQty.put(item.id(), 1);
                    renderActiveMenu();
                });
                controls.getChildren().add(add);
            } else {
                Button dec = FxTheme.outlineButton("-");
                dec.setOnAction(e -> {
                    if (q <= 1) cartQty.remove(item.id());
                    else cartQty.put(item.id(), q - 1);
                    renderActiveMenu();
                });
                Label qLbl = FxTheme.h3("  " + q + "  ");
                Button inc = FxTheme.primaryButton("+");
                inc.setOnAction(e -> {
                    cartQty.put(item.id(), q + 1);
                    renderActiveMenu();
                });
                controls.getChildren().addAll(dec, qLbl, inc);
            }
        }
        row.getChildren().addAll(thumb, info, controls);
        return row;
    }

    private Node buildDishBadge(MenuItemDto item) {
        StackPane sp = new StackPane();
        sp.setPrefSize(58, 58);
        sp.setMinSize(58, 58);
        sp.setBackground(FxTheme.bg(item.veg() ? FxTheme.ACCENT_SOFT : FxTheme.PRIMARY_SOFT, 10));
        Label l = new Label(item.name().substring(0, Math.min(2, item.name().length())).toUpperCase(Locale.ROOT));
        l.setFont(FxTheme.FONT_TITLE);
        l.setTextFill(item.veg() ? FxTheme.ACCENT_DARK : FxTheme.PRIMARY_DARK);
        sp.getChildren().add(l);
        return sp;
    }

    private void updateStickyCartBar() {
        int count = 0;
        double sub = 0;
        for (MenuItemDto m : activeMenu) {
            int q = cartQty.getOrDefault(m.id(), 0);
            if (q > 0) {
                count += q;
                sub += q * m.priceInr();
            }
        }
        if (count == 0) {
            stickyCartBar.setVisible(false);
            stickyCartBar.setManaged(false);
            return;
        }
        double tax = Math.round(sub * 0.05 * 100.0) / 100.0;
        double total = Math.round((sub + tax) * 100.0) / 100.0;
        stickyCartLabel.setText(count + (count == 1 ? " item" : " items")
                + "  |  Subtotal Rs " + String.format(Locale.ROOT, "%.2f", sub)
                + " + 5% GST Rs " + String.format(Locale.ROOT, "%.2f", tax)
                + " = Total Rs " + String.format(Locale.ROOT, "%.2f", total));
        stickyCartBar.setVisible(true);
        stickyCartBar.setManaged(true);
    }

    private void renderFeedbackList(List<FeedbackDto> feedback) {
        reviewsBox.getChildren().clear();
        if (feedback.isEmpty()) {
            reviewsBox.getChildren().add(FxTheme.muted("No customer reviews yet."));
            return;
        }
        for (FeedbackDto f : feedback) {
            VBox card = FxTheme.card(10);
            card.getChildren().addAll(
                    FxTheme.h3("★".repeat(Math.max(1, f.rating())) + "  " + f.customerName()),
                    FxTheme.body(f.comment())
            );
            reviewsBox.getChildren().add(card);
        }
    }

    private void openCheckoutDialog() {
        if (!tableQrMode && !api.isAuthenticated()) {
            FxTheme.showError("Login Required", "Sign in as a Customer to place an En-Route Preorder (or switch to Universal Table QR for walk-in guest dining).");
            return;
        }
        if (!tableQrMode && api.isAuthenticated() && !"CUSTOMER".equals(api.getCurrentUser().role())) {
            FxTheme.showError("Exclusive Role Policy", "Your current account is " + api.getCurrentUser().role()
                    + ". Sign in as a Customer to place customer orders, or use Walk-In Table QR mode.");
            return;
        }

        List<Map<String, Object>> itemsPayload = new ArrayList<>();
        StringBuilder summaryLines = new StringBuilder();
        for (MenuItemDto m : activeMenu) {
            int q = cartQty.getOrDefault(m.id(), 0);
            if (q > 0) {
                itemsPayload.add(Map.of("menuItemId", m.id(), "quantity", q));
                summaryLines.append(q).append("x ").append(m.name()).append(" (Rs ")
                        .append(String.format(Locale.ROOT, "%.2f", q * m.priceInr())).append(")\n");
            }
        }
        if (itemsPayload.isEmpty()) return;

        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle(tableQrMode ? "Confirm Table QR Order" : "Confirm En-Route Pre-Order");
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox form = new VBox(10);
        form.setPadding(new Insets(12));
        form.setPrefWidth(470);

        VBox demoNotice = FxTheme.banner(FxTheme.AMBER_SOFT, FxTheme.AMBER);
        demoNotice.getChildren().add(FxTheme.muted("DEMO PAYMENT MODE: Real UPI/gateway onboarding requires merchant KYC. Local demo verifies payments server-side without charging money."));

        TextArea itemsPreview = new TextArea(summaryLines.toString().trim());
        itemsPreview.setEditable(false);
        itemsPreview.setPrefRowCount(3);

        ComboBox<String> serviceCombo = new ComboBox<>();
        serviceCombo.getItems().addAll("PICKUP", "TABLE_SERVICE");
        serviceCombo.setValue(tableQrMode ? "TABLE_SERVICE" : "PICKUP");
        serviceCombo.setDisable(tableQrMode);

        TextField tblField = new TextField(tableQrMode && tableCombo.getValue() != null ? tableCombo.getValue() : "");
        tblField.setPromptText("Table number (if Table Service)");

        ComboBox<Integer> arrivalCombo = new ComboBox<>();
        arrivalCombo.getItems().addAll(15, 25, 35, 45, 60, 90);
        arrivalCombo.setValue(tableQrMode ? 15 : 30);

        ComboBox<String> payMethodCombo = new ComboBox<>();
        if (tableQrMode) {
            payMethodCombo.getItems().addAll("GPAY_UPI", "PHONEPE_UPI", "PAYTM_UPI", "UPI_OTHER", "CARD_NETBANKING");
        } else {
            payMethodCombo.getItems().addAll("GPAY_UPI", "PHONEPE_UPI", "PAYTM_UPI", "UPI_OTHER", "CARD_NETBANKING", "PAY_ON_ARRIVAL");
        }
        payMethodCombo.setValue("GPAY_UPI");

        TextField guestField = new TextField("Walk-In Guest");
        TextField noteField = new TextField(tableQrMode ? "Dine-in table service" : "Arriving on time");

        Button confirmBtn = FxTheme.primaryButton("Place Order ->");
        confirmBtn.setMaxWidth(Double.MAX_VALUE);
        confirmBtn.setOnAction(e -> {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("restaurantId", activeRestaurant.id());
            body.put("items", itemsPayload);
            body.put("serviceType", serviceCombo.getValue());
            if ("TABLE_SERVICE".equals(serviceCombo.getValue())) {
                body.put("tableNumber", tblField.getText().trim());
            }
            body.put("arrivalMinutesFromNow", arrivalCombo.getValue());
            body.put("paymentMethod", payMethodCombo.getValue());
            body.put("kitchenNote", noteField.getText().trim());
            if (!api.isAuthenticated()) body.put("guestName", guestField.getText().trim());

            confirmBtn.setDisable(true);
            CompletableFuture.runAsync(() -> {
                try {
                    OrderDto created = api.placeOrder(tableQrMode, body);
                    Platform.runLater(() -> {
                        dlg.close();
                        cartQty.clear();
                        renderActiveMenu();
                        if ("PENDING_PAYMENT".equals(created.orderStatus())) {
                            openDemoPaymentDialog(created, payMethodCombo.getValue());
                        } else {
                            FxTheme.showInfo("Order Confirmed", "Order " + created.orderNumber()
                                    + " scheduled for Today " + created.servingTime().format(TIME_FMT) + "!");
                        }
                        refreshOrders();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> {
                        confirmBtn.setDisable(false);
                        FxTheme.showError("Order Failed", ex.getMessage());
                    });
                }
            });
        });

        form.getChildren().addAll(demoNotice, new Label("Selected Items:"), itemsPreview,
                new Label("Service Type:"), serviceCombo,
                new Label("Table Number (if Table Service):"), tblField,
                new Label("Serving Time (minutes from now):"), arrivalCombo,
                new Label("UPI-First Payment Method:"), payMethodCombo,
                new Label("Kitchen Note:"), noteField);
        if (!api.isAuthenticated()) {
            form.getChildren().addAll(new Label("Guest Name:"), guestField);
        }
        form.getChildren().add(confirmBtn);

        dlg.getDialogPane().setContent(FxTheme.cleanScroll(form));
        dlg.showAndWait();
    }

    private void openDemoPaymentDialog(OrderDto order, String method) {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("UPI-First Payment Verification (DEMO MODE)");
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox box = new VBox(10);
        box.setPadding(new Insets(14));
        box.setPrefWidth(480);

        VBox banner = FxTheme.banner(FxTheme.AMBER_SOFT, FxTheme.AMBER);
        banner.getChildren().add(FxTheme.h3("DEMO PAYMENT — No Real Banking / UPI PIN Required"));
        banner.getChildren().add(FxTheme.muted("Food Spot never stores UPI PINs, CVVs, or banking passwords. Verification runs server-side with idempotency protection."));

        Label amtLbl = FxTheme.title("Payable Total: Rs " + String.format(Locale.ROOT, "%.2f", order.totalInr())
                + " (" + method + ")");
        TextField payerUpi = new TextField();
        payerUpi.setPromptText("Optional payer UPI ID (e.g. riya@okicici)");
        TextArea deepLinkArea = new TextArea("Click 'Generate UPI Request' to create a server-side payment reference.");
        deepLinkArea.setEditable(false);
        deepLinkArea.setWrapText(true);
        deepLinkArea.setPrefRowCount(3);

        final PaymentDto[] initiatedHolder = new PaymentDto[1];
        Button initBtn = FxTheme.outlineButton("1. Initiate Payment Request");
        Button verifyBtn = FxTheme.accentButton("2. Verify Demo UPI Payment (Server-Side)");
        verifyBtn.setDisable(true);

        initBtn.setOnAction(e -> {
            initBtn.setDisable(true);
            CompletableFuture.runAsync(() -> {
                try {
                    PaymentDto pay = api.initiatePayment(order.orderNumber(), method,
                            "ui-" + order.orderNumber() + "-" + method, payerUpi.getText().trim());
                    initiatedHolder[0] = pay;
                    Platform.runLater(() -> {
                        deepLinkArea.setText("Payment Ref: " + pay.paymentRef()
                                + "\nUPI Intent: " + pay.upiDeepLink()
                                + "\nStatus: " + pay.status() + " (DEMO MODE)");
                        verifyBtn.setDisable(false);
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> {
                        initBtn.setDisable(false);
                        FxTheme.showError("Initiate Failed", ex.getMessage());
                    });
                }
            });
        });

        verifyBtn.setOnAction(e -> {
            PaymentDto p = initiatedHolder[0];
            if (p == null) return;
            verifyBtn.setDisable(true);
            CompletableFuture.runAsync(() -> {
                try {
                    PaymentDto verified = api.verifyDemoPayment(p.paymentRef(), p.verificationToken());
                    Platform.runLater(() -> {
                        dlg.close();
                        FxTheme.showInfo("Payment Verified (DEMO)",
                                "Order " + order.orderNumber() + " confirmed!\nPayment Ref: " + verified.paymentRef()
                                        + "\nKitchen preparation scheduled for " + order.prepStartTime().format(TIME_FMT));
                        refreshOrders();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> {
                        verifyBtn.setDisable(false);
                        FxTheme.showError("Verification Error", ex.getMessage());
                    });
                }
            });
        });

        box.getChildren().addAll(banner, amtLbl, new Label("Optional Payer UPI ID:"), payerUpi,
                initBtn, deepLinkArea, verifyBtn);
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }

    private void refreshOrders() {
        if (!api.isAuthenticated()) {
            ordersListBox.getChildren().setAll(FxTheme.muted("Sign in as a Customer to view saved order history and tracking."));
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                List<OrderDto> list = api.getMyOrders();
                Platform.runLater(() -> {
                    ordersListBox.getChildren().clear();
                    if (list.isEmpty()) {
                        ordersListBox.getChildren().add(FxTheme.muted("No orders yet. Browse a restaurant to place your first order!"));
                        return;
                    }
                    for (OrderDto o : list) {
                        ordersListBox.getChildren().add(buildOrderCard(o));
                    }
                });
            } catch (ApiClientException ex) {
                Platform.runLater(() -> ordersListBox.getChildren().setAll(FxTheme.muted("Orders error: " + ex.getMessage())));
            }
        });
    }

    private Node buildOrderCard(OrderDto o) {
        VBox card = FxTheme.card(12);
        HBox top = new HBox(10);
        top.setAlignment(Pos.CENTER_LEFT);
        Label title = FxTheme.h3(o.orderNumber() + " — " + o.restaurantName()
                + "  |  Rs " + String.format(Locale.ROOT, "%.2f", o.totalInr()));
        HBox.setHgrow(title, Priority.ALWAYS);
        Label statusBadge = FxTheme.badge(o.orderStatus(),
                "CANCELLED".equals(o.orderStatus()) ? FxTheme.PRIMARY_SOFT : FxTheme.BLUE_SOFT,
                "CANCELLED".equals(o.orderStatus()) ? FxTheme.PRIMARY_DARK : FxTheme.BLUE);
        Label payBadge = FxTheme.badge(o.paymentStatus(),
                "VERIFIED_DEMO".equals(o.paymentStatus()) ? FxTheme.ACCENT_SOFT : FxTheme.AMBER_SOFT,
                "VERIFIED_DEMO".equals(o.paymentStatus()) ? FxTheme.ACCENT_DARK : Color.web("#92400E"));
        top.getChildren().addAll(title, statusBadge, payBadge);

        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < o.lines().size(); i++) {
            if (i > 0) lines.append(", ");
            lines.append(o.lines().get(i).quantity()).append("x ").append(o.lines().get(i).dishName());
        }
        String tablePart = o.tableNumber() != null ? ("Table " + o.tableNumber()) : o.serviceType();
        Label meta = FxTheme.muted(o.mode() + "  |  " + tablePart
                + "  |  Serve: " + o.servingTime().format(TIME_FMT)
                + "  |  Prep Start: " + o.prepStartTime().format(TIME_FMT));
        Label itemsLbl = FxTheme.body(lines.toString());

        HBox actions = new HBox(8);
        Button receiptBtn = FxTheme.outlineButton("View / Save Receipt");
        receiptBtn.setOnAction(e -> openReceiptDialog(o.orderNumber()));
        actions.getChildren().add(receiptBtn);

        if ("PENDING_PAYMENT".equals(o.orderStatus())) {
            Button payBtn = FxTheme.accentButton("Complete Demo Payment");
            payBtn.setOnAction(e -> openDemoPaymentDialog(o, o.paymentMethod()));
            actions.getChildren().add(payBtn);
        }

        if ("PENDING_PAYMENT".equals(o.orderStatus()) || "PLACED".equals(o.orderStatus()) || "SCHEDULED".equals(o.orderStatus())) {
            Button cancelBtn = FxTheme.outlineButton("Cancel Order");
            cancelBtn.setOnAction(e -> {
                CompletableFuture.runAsync(() -> {
                    try {
                        api.cancelOrder(o.orderNumber(), "Customer cancelled before preparation");
                        Platform.runLater(() -> {
                            FxTheme.showInfo("Cancelled", "Order " + o.orderNumber() + " cancelled (any demo payment was refunded).");
                            refreshOrders();
                        });
                    } catch (ApiClientException ex) {
                        Platform.runLater(() -> FxTheme.showError("Cannot Cancel", ex.getMessage()));
                    }
                });
            });
            actions.getChildren().add(cancelBtn);
        }

        Button fbBtn = FxTheme.outlineButton("Rate / Report Issue");
        fbBtn.setOnAction(e -> openFeedbackDialog(o));
        actions.getChildren().add(fbBtn);

        card.getChildren().addAll(top, meta, itemsLbl, actions);
        return card;
    }

    private void openReceiptDialog(String orderNumber) {
        CompletableFuture.runAsync(() -> {
            try {
                String receipt = api.getReceipt(orderNumber);
                Platform.runLater(() -> {
                    Dialog<Void> dlg = new Dialog<>();
                    dlg.setTitle("Tax Receipt — " + orderNumber);
                    dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
                    VBox box = new VBox(10);
                    TextArea area = new TextArea(receipt);
                    area.setFont(FxTheme.FONT_MONO);
                    area.setEditable(false);
                    area.setPrefRowCount(18);
                    area.setPrefColumnCount(44);
                    Button saveBtn = FxTheme.primaryButton("Save Receipt (.txt)");
                    saveBtn.setOnAction(ev -> {
                        FileChooser fc = new FileChooser();
                        fc.setInitialFileName("FoodSpot-Receipt-" + orderNumber + ".txt");
                        File f = fc.showSaveDialog(getScene().getWindow());
                        if (f != null) {
                            try {
                                Files.writeString(f.toPath(), receipt, StandardCharsets.UTF_8);
                                navigator.setFooterStatus("Saved receipt to " + f.getName());
                            } catch (Exception ex) {
                                FxTheme.showError("Save Failed", ex.getMessage());
                            }
                        }
                    });
                    box.getChildren().addAll(area, saveBtn);
                    dlg.getDialogPane().setContent(box);
                    dlg.showAndWait();
                });
            } catch (ApiClientException ex) {
                Platform.runLater(() -> FxTheme.showError("Receipt Error", ex.getMessage()));
            }
        });
    }

    private void openFeedbackDialog(OrderDto order) {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Feedback & Ratings — " + order.restaurantName());
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox box = new VBox(10);
        box.setPadding(new Insets(10));
        box.setPrefWidth(380);

        ComboBox<String> typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll("FEEDBACK", "COMPLAINT");
        typeCombo.setValue("FEEDBACK");
        ComboBox<Integer> ratingCombo = new ComboBox<>();
        ratingCombo.getItems().addAll(5, 4, 3, 2, 1);
        ratingCombo.setValue(5);
        TextArea commentArea = new TextArea();
        commentArea.setPromptText("Write your review or issue...");
        commentArea.setPrefRowCount(3);
        Button sendBtn = FxTheme.primaryButton("Submit");
        sendBtn.setOnAction(e -> {
            CompletableFuture.runAsync(() -> {
                try {
                    api.submitFeedback(order.restaurantId(), order.orderNumber(),
                            typeCombo.getValue(), ratingCombo.getValue(), commentArea.getText().trim());
                    Platform.runLater(() -> {
                        dlg.close();
                        FxTheme.showInfo("Thank You", "Your " + typeCombo.getValue().toLowerCase(Locale.ROOT) + " was recorded.");
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Error", ex.getMessage()));
                }
            });
        });

        box.getChildren().addAll(new Label("Type:"), typeCombo,
                new Label("Rating (1-5):"), ratingCombo,
                new Label("Comment:"), commentArea, sendBtn);
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }

    private void sendChatPrompt(String raw) {
        String msg = raw == null ? "" : raw.trim();
        RestaurantPublicDto r = chatRestCombo.getValue();
        if (msg.isEmpty() || r == null) return;
        chatInput.clear();
        addChatBubble(false, msg);

        CompletableFuture.runAsync(() -> {
            try {
                ChatMessageResponse res = api.sendChatbotMessage(r.id(), chatSessionId, msg);
                Platform.runLater(() -> {
                    addChatBubble(true, res.reply());
                    if (res.activeOrderNumber() != null) {
                        navigator.setFooterStatus("Chatbot Order: " + res.activeOrderNumber()
                                + (res.paymentStatus() != null ? " [" + res.paymentStatus() + "]" : ""));
                    }
                });
            } catch (ApiClientException ex) {
                Platform.runLater(() -> addChatBubble(true, "Error: " + ex.getMessage()));
            }
        });
    }

    private void addChatBubble(boolean fromBot, String text) {
        HBox row = new HBox();
        row.setAlignment(fromBot ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
        VBox bubble = new VBox(4);
        bubble.setMaxWidth(520);
        bubble.setPadding(new Insets(10, 12, 10, 12));
        bubble.setBackground(FxTheme.bg(fromBot ? Color.WHITE : FxTheme.WA_BUBBLE, 10));
        bubble.setBorder(FxTheme.border(FxTheme.BORDER, 10, 1));
        Label lbl = FxTheme.body(text);
        Label tag = FxTheme.muted(fromBot ? "Food Spot Java Bot" : "You");
        bubble.getChildren().addAll(lbl, tag);
        row.getChildren().add(bubble);
        chatMessagesBox.getChildren().add(row);
        Platform.runLater(() -> chatScroll.setVvalue(1.0));
    }

    private void refreshProfileAndPayments() {
        UserProfileDto u = api.getCurrentUser();
        if (u == null) return;
        profEmailLabel.setText("Account Email: " + u.email() + "  |  Exclusive Role: " + u.role());
        profNameField.setText(u.fullName());
        profPhoneField.setText(u.phone());

        CompletableFuture.runAsync(() -> {
            try {
                List<PaymentDto> pays = api.getMyPayments();
                Platform.runLater(() -> {
                    paymentHistoryBox.getChildren().clear();
                    if (pays.isEmpty()) {
                        paymentHistoryBox.getChildren().add(FxTheme.muted("No online payments recorded yet."));
                    } else {
                        for (PaymentDto p : pays) {
                            HBox r = FxTheme.hCard(10);
                            r.getChildren().addAll(
                                    FxTheme.h3(p.paymentRef() + " (" + p.orderNumber() + ")"),
                                    FxTheme.muted("Rs " + String.format(Locale.ROOT, "%.2f", p.amountInr()) + " | " + p.method()),
                                    FxTheme.badge(p.status(), FxTheme.ACCENT_SOFT, FxTheme.ACCENT_DARK)
                            );
                            paymentHistoryBox.getChildren().add(r);
                        }
                    }
                });
            } catch (Exception ignored) {}
        });
    }
}
