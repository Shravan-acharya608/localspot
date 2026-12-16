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
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class OwnerPortalView extends BorderPane {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final FoodSpotApiClient api;
    private final Navigator navigator;

    private final ComboBox<RestaurantOwnerDto> venueCombo = new ComboBox<>();
    private final Label statusPill = FxTheme.badge("APPROVED", FxTheme.ACCENT_SOFT, FxTheme.ACCENT_DARK);

    // Reports
    private final Label kpiTotalOrders = new Label("0");
    private final Label kpiPaidOrders = new Label("0");
    private final Label kpiUnpaidOrders = new Label("0");
    private final Label kpiPaidRevenue = new Label("Rs 0");
    private final BarChart<String, Number> salesChart;
    private final VBox topDishesBox = new VBox(6);

    // Orders
    private final ComboBox<String> orderFilterCombo = new ComboBox<>();
    private final VBox ordersBox = new VBox(8);

    // Menu
    private final VBox menuBox = new VBox(8);
    private String pendingNewDishImageBase64;

    // Dual QRs
    private final ImageView generalQrImage = new ImageView();
    private final ImageView tableQrImage = new ImageView();
    private final Label generalPayloadLbl = FxTheme.muted("");
    private final Label tablePayloadLbl = FxTheme.muted("");
    private final Label tablesSummaryLbl = FxTheme.h3("");

    // WhatsApp
    private final Label waStatusBadge = FxTheme.badge("DISCONNECTED", FxTheme.AMBER_SOFT, Color.web("#92400E"));
    private final Label waDisclosureLbl = FxTheme.muted("");
    private final TextField waPhoneField = new TextField();
    private final CheckBox waConsentCheck = new CheckBox("I consent as Vendor Owner to link this WhatsApp number for Food Spot automated ordering (zero passwords/OTPs collected, no personal chats stored).");
    private final ImageView waPairQrView = new ImageView();
    private final VBox waSimChatBox = new VBox(8);
    private final ScrollPane waChatScroll = FxTheme.cleanScroll(waSimChatBox);
    private final TextField waChatInput = new TextField();
    private final String waCustomerSession = "wa-cust-demo-1";

    // Profile & Payouts
    private final TextField profNameF = new TextField();
    private final TextField profTypeF = new TextField();
    private final TextField profCuisinesF = new TextField();
    private final TextField profAddressF = new TextField();
    private final TextField profPhoneF = new TextField();
    private final TextField profHoursF = new TextField();
    private final TextArea profDescF = new TextArea();
    private String uploadedLogoBase64;

    private final TextField mobileLookupF = new TextField();
    private final ComboBox<String> appLookupCombo = new ComboBox<>();
    private final FlowPane upiChipsPane = new FlowPane(6, 6);
    private final TextField upiField = new TextField();
    private final TextField bankHolderF = new TextField();
    private final TextField bankAccF = new TextField();
    private final TextField ifscF = new TextField();

    // Embedded Solo Kitchen
    private final KitchenPortalView embeddedKitchenView;

    public OwnerPortalView(FoodSpotApiClient api, Navigator navigator) {
        this.api = api;
        this.navigator = navigator;
        this.embeddedKitchenView = new KitchenPortalView(api, true);

        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("Dish");
        yAxis.setLabel("Revenue (INR)");
        this.salesChart = new BarChart<>(xAxis, yAxis);
        this.salesChart.setTitle("Top Dish Sales Revenue");
        this.salesChart.setLegendVisible(false);
        this.salesChart.setPrefHeight(280);

        setBackground(FxTheme.bg(FxTheme.BG, 0));
        setPadding(new Insets(14));
        buildUi();
    }

    private void buildUi() {
        HBox top = FxTheme.hCard(12);
        top.setAlignment(Pos.CENTER_LEFT);
        Label title = FxTheme.h2("Restaurant Owner & Solo Vendor Hub");
        HBox.setHgrow(title, Priority.ALWAYS);
        venueCombo.setPrefWidth(260);
        venueCombo.setOnAction(e -> refreshSelectedVenue());
        Button regBtn = FxTheme.primaryButton("+ Register New Venue");
        regBtn.setOnAction(e -> openRegisterRestaurantDialog());
        Button refBtn = FxTheme.outlineButton("Refresh");
        refBtn.setOnAction(e -> refreshData());
        top.getChildren().addAll(title, venueCombo, statusPill, regBtn, refBtn);
        setTop(top);
        BorderPane.setMargin(top, new Insets(0, 0, 12, 0));

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(
                new Tab("Sales Reports", buildReportsTab()),
                new Tab("Orders", buildOrdersTab()),
                new Tab("Menu Studio", buildMenuTab()),
                new Tab("Dual QR Studio", buildQrTab()),
                new Tab("WhatsApp Bot (Simulated)", buildWhatsAppTab()),
                new Tab("Profile, UPI & Staff", buildProfilePayoutTab()),
                new Tab("Solo Kitchen Display", embeddedKitchenView)
        );
        setCenter(tabs);
    }

    private Node buildReportsTab() {
        VBox box = new VBox(14);
        box.setPadding(new Insets(14));

        HBox kpis = new HBox(12);
        kpis.getChildren().addAll(
                FxTheme.kpiCard("Total Orders", kpiTotalOrders, FxTheme.DARK_HEADER),
                FxTheme.kpiCard("Paid Orders", kpiPaidOrders, FxTheme.ACCENT),
                FxTheme.kpiCard("Pay-on-Arrival (Unpaid)", kpiUnpaidOrders, FxTheme.AMBER),
                FxTheme.kpiCard("Verified Paid Revenue", kpiPaidRevenue, FxTheme.PRIMARY)
        );

        VBox chartCard = FxTheme.card(14);
        chartCard.getChildren().addAll(salesChart, FxTheme.h3("Dish Performance Breakdown"), topDishesBox);

        box.getChildren().addAll(kpis, chartCard);
        return FxTheme.cleanScroll(box);
    }

    private Node buildOrdersTab() {
        VBox box = new VBox(12);
        box.setPadding(new Insets(14));
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        orderFilterCombo.getItems().addAll("ALL", "PAID ONLY", "UNPAID (PAY ON ARRIVAL)", "SCHEDULED / ACTIVE");
        orderFilterCombo.setValue("ALL");
        orderFilterCombo.setOnAction(e -> refreshOrdersOnly());
        bar.getChildren().addAll(FxTheme.h3("Incoming, Paid & Scheduled Orders"), orderFilterCombo);
        box.getChildren().addAll(bar, FxTheme.cleanScroll(ordersBox));
        return box;
    }

    private Node buildMenuTab() {
        HBox split = new HBox(14);
        split.setPadding(new Insets(14));

        VBox left = FxTheme.card(14);
        HBox.setHgrow(left, Priority.ALWAYS);
        left.setPrefWidth(560);
        left.getChildren().addAll(FxTheme.h2("Restaurant Menu Items"), FxTheme.cleanScroll(menuBox));

        VBox right = FxTheme.card(14);
        right.setPrefWidth(430);
        Label ah = FxTheme.h2("Add Dish (With Prep Duration & Photo)");
        TextField catF = new TextField("Mains");
        TextField nameF = new TextField();
        nameF.setPromptText("Dish name");
        TextField descF = new TextField();
        descF.setPromptText("Short description");
        TextField priceF = new TextField("80");
        TextField prepF = new TextField("15");
        CheckBox vegCheck = new CheckBox("Vegetarian");
        vegCheck.setSelected(true);
        CheckBox specialCheck = new CheckBox("Feature as Today's Special");
        Label imgStatus = FxTheme.muted("No food photo selected (optional)");
        Button uploadImgBtn = FxTheme.outlineButton("Upload Food Photo...");
        uploadImgBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
            File f = fc.showOpenDialog(getScene().getWindow());
            if (f != null) {
                try {
                    byte[] bytes = Files.readAllBytes(f.toPath());
                    pendingNewDishImageBase64 = Base64.getEncoder().encodeToString(bytes);
                    imgStatus.setText("Attached: " + f.getName());
                } catch (Exception ex) {
                    FxTheme.showError("Image Error", ex.getMessage());
                }
            }
        });

        Button addBtn = FxTheme.primaryButton("+ Publish Dish");
        addBtn.setMaxWidth(Double.MAX_VALUE);
        addBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null) return;
            try {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("category", catF.getText().trim());
                body.put("name", nameF.getText().trim());
                body.put("description", descF.getText().trim());
                body.put("priceInr", Double.parseDouble(priceF.getText().trim()));
                body.put("prepMinutes", Integer.parseInt(prepF.getText().trim()));
                body.put("veg", vegCheck.isSelected());
                body.put("available", true);
                body.put("todaySpecial", specialCheck.isSelected());
                body.put("mediaLabel", pendingNewDishImageBase64 != null ? "Uploaded Photo" : "Kitchen Dish");
                if (pendingNewDishImageBase64 != null) body.put("imageBase64", pendingNewDishImageBase64);

                CompletableFuture.runAsync(() -> {
                    try {
                        api.addDish(r.id(), body);
                        Platform.runLater(() -> {
                            nameF.clear();
                            descF.clear();
                            pendingNewDishImageBase64 = null;
                            imgStatus.setText("No food photo selected (optional)");
                            refreshSelectedVenue();
                            navigator.setFooterStatus("Dish published to " + r.name());
                        });
                    } catch (ApiClientException ex) {
                        Platform.runLater(() -> FxTheme.showError("Add Dish Failed", ex.getMessage()));
                    }
                });
            } catch (NumberFormatException ex) {
                FxTheme.showError("Validation", "Enter valid numbers for price and cooking minutes.");
            }
        });

        right.getChildren().addAll(ah,
                new Label("Category:"), catF,
                new Label("Dish Name *:"), nameF,
                new Label("Description:"), descF,
                new Label("Price (INR) *:"), priceF,
                new Label("Cooking Duration (minutes) *:"), prepF,
                vegCheck, specialCheck, uploadImgBtn, imgStatus, addBtn);

        split.getChildren().addAll(left, FxTheme.cleanScroll(right));
        return split;
    }

    private Node buildQrTab() {
        VBox root = new VBox(14);
        root.setPadding(new Insets(14));

        HBox cards = new HBox(14);
        // Card 1: General Restaurant QR
        VBox c1 = FxTheme.card(14);
        HBox.setHgrow(c1, Priority.ALWAYS);
        c1.setAlignment(Pos.TOP_CENTER);
        generalQrImage.setFitWidth(230);
        generalQrImage.setFitHeight(230);
        generalQrImage.setPreserveRatio(true);
        Button dl1 = FxTheme.primaryButton("Save General QR PNG");
        dl1.setOnAction(e -> saveQrPng("/general.png", "general-restaurant-qr.png"));
        Button sim1 = FxTheme.outlineButton("Simulate Customer Scan ->");
        sim1.setOnAction(e -> simulateQrOpen(false));
        c1.getChildren().addAll(
                FxTheme.badge("QR CODE 1 • GENERAL RESTAURANT QR", FxTheme.PRIMARY_SOFT, FxTheme.PRIMARY_DARK),
                FxTheme.muted("Share on WhatsApp, Instagram, Google Business Profile, posters, and notice boards. Contains unique restaurant ID for direct preorders."),
                generalQrImage, generalPayloadLbl, new HBox(8, dl1, sim1)
        );

        // Card 2: Universal Table QR
        VBox c2 = FxTheme.card(14);
        HBox.setHgrow(c2, Priority.ALWAYS);
        c2.setAlignment(Pos.TOP_CENTER);
        tableQrImage.setFitWidth(230);
        tableQrImage.setFitHeight(230);
        tableQrImage.setPreserveRatio(true);
        Button dl2 = FxTheme.accentButton("Save Universal Table QR PNG");
        dl2.setOnAction(e -> saveQrPng("/table.png", "universal-table-qr.png"));
        Button sim2 = FxTheme.outlineButton("Simulate Table Scan ->");
        sim2.setOnAction(e -> simulateQrOpen(true));
        c2.getChildren().addAll(
                FxTheme.badge("QR CODE 2 • UNIVERSAL TABLE QR", FxTheme.ACCENT_SOFT, FxTheme.ACCENT_DARK),
                FxTheme.muted("Print this SAME single QR across ALL tables. Never creates separate per-table QRs. Customers choose table # or claim a prepaid order."),
                tableQrImage, tablePayloadLbl, new HBox(8, dl2, sim2)
        );

        cards.getChildren().addAll(c1, c2);

        HBox tableBar = FxTheme.hCard(12);
        tableBar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(tablesSummaryLbl, Priority.ALWAYS);
        TextField newTableField = new TextField();
        newTableField.setPromptText("New table # (e.g. 7 or Balcony)");
        Button addTblBtn = FxTheme.outlineButton("+ Add Table");
        addTblBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null || newTableField.getText().isBlank()) return;
            CompletableFuture.runAsync(() -> {
                try {
                    api.addTable(r.id(), newTableField.getText().trim());
                    Platform.runLater(() -> {
                        newTableField.clear();
                        refreshData();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Error", ex.getMessage()));
                }
            });
        });
        tableBar.getChildren().addAll(tablesSummaryLbl, newTableField, addTblBtn);

        root.getChildren().addAll(cards, tableBar);
        return FxTheme.cleanScroll(root);
    }

    private Node buildWhatsAppTab() {
        HBox split = new HBox(14);
        split.setPadding(new Insets(14));

        // Left: Session Setup & QR Pairing + Honest Technical Disclosure
        VBox left = FxTheme.card(14);
        left.setPrefWidth(480);
        VBox disclaimer = FxTheme.banner(FxTheme.AMBER_SOFT, FxTheme.AMBER);
        waDisclosureLbl.setWrapText(true);
        disclaimer.getChildren().addAll(FxTheme.h3("Honest Technical & Privacy Disclosure"), waDisclosureLbl);

        waPhoneField.setPromptText("Existing WhatsApp Number (+91...)");
        waConsentCheck.setWrapText(true);

        waPairQrView.setFitWidth(180);
        waPairQrView.setFitHeight(180);
        waPairQrView.setPreserveRatio(true);

        Button startQrBtn = FxTheme.primaryButton("1. Generate Pairing QR (Consent Required)");
        startQrBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null) return;
            CompletableFuture.runAsync(() -> {
                try {
                    WhatsAppSessionDto s = api.startWhatsAppQr(r.id(), waPhoneField.getText().trim(), waConsentCheck.isSelected());
                    byte[] qrBytes = api.fetchBytes("/api/owner/restaurants/" + r.id() + "/whatsapp/qr.png");
                    Platform.runLater(() -> {
                        renderWhatsAppSession(s);
                        waPairQrView.setImage(new Image(new ByteArrayInputStream(qrBytes)));
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("WhatsApp Pairing", ex.getMessage()));
                }
            });
        });

        Button confirmSimBtn = FxTheme.accentButton("2. Complete Simulated QR Scan");
        confirmSimBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null) return;
            CompletableFuture.runAsync(() -> {
                try {
                    WhatsAppSessionDto s = api.confirmSimulatedWhatsApp(r.id());
                    Platform.runLater(() -> renderWhatsAppSession(s));
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Error", ex.getMessage()));
                }
            });
        });

        Button discBtn = FxTheme.outlineButton("Disconnect WhatsApp Session");
        discBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null) return;
            CompletableFuture.runAsync(() -> {
                try {
                    WhatsAppSessionDto s = api.disconnectWhatsApp(r.id());
                    Platform.runLater(() -> {
                        waPairQrView.setImage(null);
                        renderWhatsAppSession(s);
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Error", ex.getMessage()));
                }
            });
        });

        left.getChildren().addAll(
                new HBox(8, FxTheme.h2("WhatsApp Business Integration"), waStatusBadge),
                disclaimer,
                new Label("Vendor WhatsApp Number:"), waPhoneField,
                waConsentCheck,
                new HBox(8, startQrBtn, confirmSimBtn),
                waPairQrView,
                discBtn
        );

        // Right: Simulated WhatsApp Customer Chat Tester
        VBox right = FxTheme.card(14);
        HBox.setHgrow(right, Priority.ALWAYS);
        VBox simHeader = FxTheme.banner(FxTheme.ACCENT_SOFT, FxTheme.WA_GREEN);
        simHeader.getChildren().addAll(
                FxTheme.h3("SIMULATED CHAT — Local WhatsApp Customer Simulator"),
                FxTheme.muted("Messages go to Food Spot's Java Backend -> Food Spot's own ChatbotEngine -> Automated Reply (vendorId isolated).")
        );
        VBox.setVgrow(waChatScroll, Priority.ALWAYS);
        waSimChatBox.setPadding(new Insets(6));

        HBox quickRow = new HBox(6);
        for (String cmd : List.of("Hi", "Show menu", "2 Masala Dosa", "1 PM", "Pickup", "Yes", "pay", "status")) {
            Button qb = FxTheme.outlineButton(cmd);
            qb.setOnAction(e -> sendSimulatedWhatsApp(cmd));
            quickRow.getChildren().add(qb);
        }

        HBox inputRow = new HBox(8);
        waChatInput.setPromptText("Simulate customer WhatsApp message (e.g., 'Show menu', '2 Masala Dosa', '1 PM')...");
        HBox.setHgrow(waChatInput, Priority.ALWAYS);
        waChatInput.setOnAction(e -> sendSimulatedWhatsApp(waChatInput.getText()));
        Button sendWaBtn = FxTheme.accentButton("Send Simulated Msg");
        sendWaBtn.setOnAction(e -> sendSimulatedWhatsApp(waChatInput.getText()));
        inputRow.getChildren().addAll(waChatInput, sendWaBtn);

        right.getChildren().addAll(simHeader, quickRow, waChatScroll, inputRow);
        split.getChildren().addAll(FxTheme.cleanScroll(left), right);
        return split;
    }

    private Node buildProfilePayoutTab() {
        HBox cols = new HBox(14);
        cols.setPadding(new Insets(14));

        VBox profCard = FxTheme.card(14);
        HBox.setHgrow(profCard, Priority.ALWAYS);
        profDescF.setPrefRowCount(2);
        Button logoBtn = FxTheme.outlineButton("Upload Restaurant Logo...");
        Label logoStatus = FxTheme.muted("Optional logo PNG/JPG");
        logoBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
            File f = fc.showOpenDialog(getScene().getWindow());
            if (f != null) {
                try {
                    uploadedLogoBase64 = Base64.getEncoder().encodeToString(Files.readAllBytes(f.toPath()));
                    logoStatus.setText("Logo selected: " + f.getName());
                } catch (Exception ex) {
                    FxTheme.showError("Logo Error", ex.getMessage());
                }
            }
        });
        Button saveProfBtn = FxTheme.primaryButton("Save Restaurant Profile");
        saveProfBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null) return;
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", profNameF.getText().trim());
            body.put("vendorType", profTypeF.getText().trim());
            body.put("cuisines", profCuisinesF.getText().trim());
            body.put("address", profAddressF.getText().trim());
            body.put("phone", profPhoneF.getText().trim());
            body.put("operatingHours", profHoursF.getText().trim());
            body.put("description", profDescF.getText().trim());
            if (uploadedLogoBase64 != null) body.put("logoBase64", uploadedLogoBase64);
            CompletableFuture.runAsync(() -> {
                try {
                    api.updateRestaurant(r.id(), body);
                    Platform.runLater(() -> {
                        FxTheme.showInfo("Saved", "Restaurant profile updated.");
                        refreshData();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Save Error", ex.getMessage()));
                }
            });
        });
        profCard.getChildren().addAll(FxTheme.h2("Restaurant Profile"),
                new Label("Name:"), profNameF,
                new Label("Venue Type:"), profTypeF,
                new Label("Cuisines:"), profCuisinesF,
                new Label("Address:"), profAddressF,
                new Label("Phone:"), profPhoneF,
                new Label("Operating Hours:"), profHoursF,
                new Label("Description:"), profDescF,
                logoBtn, logoStatus, saveProfBtn);

        VBox payCard = FxTheme.card(14);
        HBox.setHgrow(payCard, Priority.ALWAYS);
        appLookupCombo.getItems().addAll("AUTO", "PHONEPE", "GPAY", "PAYTM", "BHIM");
        appLookupCombo.setValue("AUTO");
        Button fetchUpiBtn = FxTheme.outlineButton("Fetch UPI Handles");
        fetchUpiBtn.setOnAction(e -> {
            CompletableFuture.runAsync(() -> {
                try {
                    List<String> handles = api.lookupUpiHandles(mobileLookupF.getText().trim(), appLookupCombo.getValue());
                    Platform.runLater(() -> {
                        upiChipsPane.getChildren().clear();
                        if (!handles.isEmpty()) upiField.setText(handles.get(0));
                        for (String h : handles) {
                            Button chip = FxTheme.outlineButton(h);
                            chip.setOnAction(ev -> upiField.setText(h));
                            upiChipsPane.getChildren().add(chip);
                        }
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("UPI Lookup", ex.getMessage()));
                }
            });
        });

        Button savePayBtn = FxTheme.accentButton("Save Merchant UPI & Bank Details");
        savePayBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null) return;
            CompletableFuture.runAsync(() -> {
                try {
                    api.updatePayout(r.id(), Map.of(
                            "merchantUpiId", upiField.getText().trim(),
                            "accountHolderName", bankHolderF.getText().trim(),
                            "maskedBankAccount", bankAccF.getText().trim(),
                            "ifscCode", ifscF.getText().trim()
                    ));
                    Platform.runLater(() -> {
                        FxTheme.showInfo("Saved", "Payout details saved.");
                        refreshData();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Save Error", ex.getMessage()));
                }
            });
        });

        // Create Kitchen Staff sub-panel
        TextField kNameF = new TextField(); kNameF.setPromptText("Chef / Staff Name");
        TextField kEmailF = new TextField(); kEmailF.setPromptText("Staff Email");
        TextField kPhoneF = new TextField(); kPhoneF.setPromptText("Phone");
        PasswordField kPassF = new PasswordField(); kPassF.setPromptText("Initial Password (min 6 chars)");
        Button addStaffBtn = FxTheme.darkButton("Create Kitchen Staff Account");
        addStaffBtn.setOnAction(e -> {
            RestaurantOwnerDto r = venueCombo.getValue();
            if (r == null) return;
            CompletableFuture.runAsync(() -> {
                try {
                    UserProfileDto staff = api.createKitchenStaff(r.id(), Map.of(
                            "fullName", kNameF.getText().trim(),
                            "email", kEmailF.getText().trim(),
                            "phone", kPhoneF.getText().trim(),
                            "password", kPassF.getText()
                    ));
                    Platform.runLater(() -> {
                        kNameF.clear(); kEmailF.clear(); kPhoneF.clear(); kPassF.clear();
                        FxTheme.showInfo("Staff Created", "Kitchen Staff account created for " + staff.fullName() + " (" + staff.email() + ")");
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Error", ex.getMessage()));
                }
            });
        });

        payCard.getChildren().addAll(
                FxTheme.h2("UPI & Settlement Configuration"),
                new HBox(8, mobileLookupF, appLookupCombo, fetchUpiBtn),
                upiChipsPane,
                new Label("Merchant UPI ID:"), upiField,
                new Label("Account Holder Name:"), bankHolderF,
                new Label("Masked Bank Account (e.g. XXXX 1098):"), bankAccF,
                new Label("IFSC Code:"), ifscF,
                savePayBtn,
                new Separator(),
                FxTheme.h3("Add Kitchen Staff for This Restaurant"),
                kNameF, kEmailF, kPhoneF, kPassF, addStaffBtn
        );

        cols.getChildren().addAll(FxTheme.cleanScroll(profCard), FxTheme.cleanScroll(payCard));
        return cols;
    }

    public void refreshData() {
        CompletableFuture.runAsync(() -> {
            try {
                List<RestaurantOwnerDto> mine = api.getOwnerRestaurants();
                Platform.runLater(() -> {
                    RestaurantOwnerDto prev = venueCombo.getValue();
                    venueCombo.getItems().setAll(mine);
                    if (prev != null) {
                        mine.stream().filter(r -> r.id().equals(prev.id())).findFirst()
                                .ifPresentOrElse(venueCombo::setValue, () -> {
                                    if (!mine.isEmpty()) venueCombo.setValue(mine.get(0));
                                });
                    } else if (!mine.isEmpty()) {
                        venueCombo.setValue(mine.get(0));
                    }
                    refreshSelectedVenue();
                });
            } catch (ApiClientException ex) {
                Platform.runLater(() -> navigator.setFooterStatus("Owner load error: " + ex.getMessage()));
            }
        });
    }

    public void stopBackgroundTasks() {
        embeddedKitchenView.stopPolling();
    }

    private void refreshSelectedVenue() {
        RestaurantOwnerDto r = venueCombo.getValue();
        if (r == null) return;

        statusPill.setText(r.status());
        boolean approved = "APPROVED".equals(r.status());
        statusPill.setBackground(FxTheme.bg(approved ? FxTheme.ACCENT_SOFT : FxTheme.AMBER_SOFT, 20));
        statusPill.setTextFill(approved ? FxTheme.ACCENT_DARK : Color.web("#92400E"));

        // Populate profile & payouts
        profNameF.setText(r.name());
        profTypeF.setText(r.vendorType());
        profCuisinesF.setText(r.cuisines());
        profAddressF.setText(r.address());
        profPhoneF.setText(r.phone());
        profHoursF.setText(r.operatingHours());
        profDescF.setText(r.description() == null ? "" : r.description());
        mobileLookupF.setText(r.phone());
        upiField.setText(r.merchantUpiId() == null ? "" : r.merchantUpiId());
        bankHolderF.setText(r.accountHolderName() == null ? "" : r.accountHolderName());
        bankAccF.setText(r.maskedBankAccount() == null ? "" : r.maskedBankAccount());
        ifscF.setText(r.ifscCode() == null ? "" : r.ifscCode());

        generalPayloadLbl.setText("Payload: " + r.generalQrPayload());
        tablePayloadLbl.setText("Payload: " + r.universalTableQrPayload());
        tablesSummaryLbl.setText("Configured Tables (" + r.tables().size() + "): " + String.join(", ", r.tables()));

        embeddedKitchenView.setRestaurantId(r.id());
        embeddedKitchenView.startPolling();

        CompletableFuture.runAsync(() -> {
            try {
                SalesReportDto report = api.getSalesReport(r.id());
                List<OrderDto> orders = api.getOwnerOrders(r.id());
                List<MenuItemDto> menu = api.getOwnerMenu(r.id());
                byte[] genQr = api.fetchBytes("/api/qr/" + r.id() + "/general.png");
                byte[] tblQr = api.fetchBytes("/api/qr/" + r.id() + "/table.png");
                WhatsAppSessionDto wa = api.getWhatsAppSession(r.id());

                Platform.runLater(() -> {
                    renderReport(report);
                    renderOrdersList(orders);
                    renderMenuList(menu);
                    generalQrImage.setImage(new Image(new ByteArrayInputStream(genQr)));
                    tableQrImage.setImage(new Image(new ByteArrayInputStream(tblQr)));
                    renderWhatsAppSession(wa);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> navigator.setFooterStatus("Venue sync warning: " + ex.getMessage()));
            }
        });
    }

    private void renderReport(SalesReportDto rep) {
        kpiTotalOrders.setText(String.valueOf(rep.totalOrders()));
        kpiPaidOrders.setText(String.valueOf(rep.paidOrders()));
        kpiUnpaidOrders.setText(String.valueOf(rep.unpaidPayOnArrivalOrders()));
        kpiPaidRevenue.setText("Rs " + String.format(Locale.ROOT, "%.0f", rep.totalPaidRevenueInr()));

        salesChart.getData().clear();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        topDishesBox.getChildren().clear();
        for (DishSalesRow row : rep.topDishes()) {
            series.getData().add(new XYChart.Data<>(row.dishName(), row.revenueInr()));
            topDishesBox.getChildren().add(FxTheme.muted("• " + row.dishName()
                    + ": " + row.quantitySold() + " sold (Rs " + String.format(Locale.ROOT, "%.2f", row.revenueInr()) + ")"));
        }
        salesChart.getData().add(series);
    }

    private void refreshOrdersOnly() {
        RestaurantOwnerDto r = venueCombo.getValue();
        if (r == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                List<OrderDto> orders = api.getOwnerOrders(r.id());
                Platform.runLater(() -> renderOrdersList(orders));
            } catch (Exception ignored) {}
        });
    }

    private void renderOrdersList(List<OrderDto> orders) {
        ordersBox.getChildren().clear();
        String filter = orderFilterCombo.getValue();
        for (OrderDto o : orders) {
            if ("PAID ONLY".equals(filter) && !"VERIFIED_DEMO".equals(o.paymentStatus())) continue;
            if ("UNPAID (PAY ON ARRIVAL)".equals(filter) && !"UNPAID_PAY_ON_ARRIVAL".equals(o.paymentStatus())) continue;
            if ("SCHEDULED / ACTIVE".equals(filter) && ("CANCELLED".equals(o.orderStatus()) || "SERVED".equals(o.orderStatus()))) continue;

            VBox card = FxTheme.card(10);
            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label h = FxTheme.h3(o.orderNumber() + "  |  " + o.customerName()
                    + "  |  Rs " + String.format(Locale.ROOT, "%.2f", o.totalInr()));
            HBox.setHgrow(h, Priority.ALWAYS);
            boolean paid = "VERIFIED_DEMO".equals(o.paymentStatus());
            Label payB = FxTheme.badge(o.paymentStatus(),
                    paid ? FxTheme.ACCENT_SOFT : FxTheme.AMBER_SOFT,
                    paid ? FxTheme.ACCENT_DARK : Color.web("#92400E"));
            Label stB = FxTheme.badge(o.orderStatus(), FxTheme.BLUE_SOFT, FxTheme.BLUE);
            top.getChildren().addAll(h, stB, payB);

            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < o.lines().size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(o.lines().get(i).quantity()).append("x ").append(o.lines().get(i).dishName());
            }
            Label meta = FxTheme.muted(o.mode() + " | Serve: " + o.servingTime().format(TIME_FMT)
                    + (o.tableNumber() != null ? " | Table " + o.tableNumber() : " | " + o.serviceType())
                    + " | Items: " + sb);

            HBox acts = new HBox(6);
            for (String nextSt : List.of("PREPARING", "READY", "SERVED")) {
                Button b = FxTheme.outlineButton("Mark " + nextSt);
                b.setOnAction(e -> CompletableFuture.runAsync(() -> {
                    try {
                        api.updateOrderStatus(o.orderNumber(), nextSt);
                        Platform.runLater(this::refreshOrdersOnly);
                    } catch (ApiClientException ex) {
                        Platform.runLater(() -> FxTheme.showError("Error", ex.getMessage()));
                    }
                }));
                acts.getChildren().add(b);
            }
            card.getChildren().addAll(top, meta, acts);
            ordersBox.getChildren().add(card);
        }
        if (ordersBox.getChildren().isEmpty()) {
            ordersBox.getChildren().add(FxTheme.muted("No orders match the selected filter."));
        }
    }

    private void renderMenuList(List<MenuItemDto> menu) {
        menuBox.getChildren().clear();
        for (MenuItemDto m : menu) {
            HBox row = FxTheme.hCard(10);
            row.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            info.getChildren().addAll(
                    FxTheme.h3(m.name() + " — Rs " + String.format(Locale.ROOT, "%.0f", m.priceInr()) + " (Prep " + m.prepMinutes() + "m)"),
                    FxTheme.muted(m.category() + " | " + (m.veg() ? "VEG" : "NON-VEG")
                            + (m.todaySpecial() ? " | TODAY'S SPECIAL" : "")
                            + (m.available() ? " | AVAILABLE" : " | OUT OF STOCK"))
            );
            Button tog = FxTheme.outlineButton(m.available() ? "Disable" : "Enable");
            tog.setOnAction(e -> CompletableFuture.runAsync(() -> {
                api.toggleDishAvailability(m.id());
                Platform.runLater(this::refreshSelectedVenue);
            }));
            Button edit = FxTheme.outlineButton("Edit");
            edit.setOnAction(e -> openEditDishDialog(m));
            Button del = FxTheme.outlineButton("Delete");
            del.setOnAction(e -> CompletableFuture.runAsync(() -> {
                api.deleteDish(m.id());
                Platform.runLater(this::refreshSelectedVenue);
            }));
            row.getChildren().addAll(info, tog, edit, del);
            menuBox.getChildren().add(row);
        }
    }

    private void openEditDishDialog(MenuItemDto m) {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Edit Dish — " + m.name());
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox box = new VBox(8);
        box.setPadding(new Insets(10));
        box.setPrefWidth(360);
        TextField catF = new TextField(m.category());
        TextField nameF = new TextField(m.name());
        TextField descF = new TextField(m.description());
        TextField priceF = new TextField(String.valueOf(m.priceInr()));
        TextField prepF = new TextField(String.valueOf(m.prepMinutes()));
        CheckBox vegC = new CheckBox("Vegetarian");
        vegC.setSelected(m.veg());
        CheckBox spC = new CheckBox("Today's Special");
        spC.setSelected(m.todaySpecial());
        Button saveB = FxTheme.primaryButton("Save Changes");
        saveB.setOnAction(e -> {
            CompletableFuture.runAsync(() -> {
                try {
                    api.updateDish(m.id(), Map.of(
                            "category", catF.getText().trim(),
                            "name", nameF.getText().trim(),
                            "description", descF.getText().trim(),
                            "priceInr", Double.parseDouble(priceF.getText().trim()),
                            "prepMinutes", Integer.parseInt(prepF.getText().trim()),
                            "veg", vegC.isSelected(),
                            "available", m.available(),
                            "todaySpecial", spC.isSelected()
                    ));
                    Platform.runLater(() -> {
                        dlg.close();
                        refreshSelectedVenue();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> FxTheme.showError("Update Failed", ex.getMessage()));
                }
            });
        });
        box.getChildren().addAll(new Label("Category:"), catF, new Label("Name:"), nameF,
                new Label("Description:"), descF, new Label("Price (INR):"), priceF,
                new Label("Prep Minutes:"), prepF, vegC, spC, saveB);
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }

    private void renderWhatsAppSession(WhatsAppSessionDto s) {
        waStatusBadge.setText(s.status() + " (" + s.connectionMode() + ")");
        boolean conn = "SIMULATED_CONNECTED".equals(s.status());
        waStatusBadge.setBackground(FxTheme.bg(conn ? FxTheme.ACCENT_SOFT : FxTheme.AMBER_SOFT, 20));
        waStatusBadge.setTextFill(conn ? FxTheme.ACCENT_DARK : Color.web("#92400E"));
        waDisclosureLbl.setText(s.technicalDisclosure());
    }

    private void sendSimulatedWhatsApp(String raw) {
        RestaurantOwnerDto r = venueCombo.getValue();
        String msg = raw == null ? "" : raw.trim();
        if (r == null || msg.isEmpty()) return;
        waChatInput.clear();
        addWaBubble(false, msg);
        CompletableFuture.runAsync(() -> {
            try {
                ChatMessageResponse res = api.simulateIncomingWhatsApp(r.id(), waCustomerSession, msg);
                Platform.runLater(() -> {
                    addWaBubble(true, res.reply());
                    refreshOrdersOnly();
                });
            } catch (ApiClientException ex) {
                Platform.runLater(() -> addWaBubble(true, "WhatsApp Gateway: " + ex.getMessage()));
            }
        });
    }

    private void addWaBubble(boolean fromBot, String text) {
        HBox row = new HBox();
        row.setAlignment(fromBot ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
        VBox b = new VBox(3);
        b.setMaxWidth(460);
        b.setPadding(new Insets(8, 12, 8, 12));
        b.setBackground(FxTheme.bg(fromBot ? Color.WHITE : FxTheme.WA_BUBBLE, 10));
        b.setBorder(FxTheme.border(FxTheme.BORDER, 10, 1));
        b.getChildren().addAll(FxTheme.body(text), FxTheme.muted(fromBot ? "Food Spot Bot (SIMULATED CHAT)" : "WhatsApp Customer"));
        row.getChildren().add(b);
        waSimChatBox.getChildren().add(row);
        Platform.runLater(() -> waChatScroll.setVvalue(1.0));
    }

    private void saveQrPng(String suffix, String fileName) {
        RestaurantOwnerDto r = venueCombo.getValue();
        if (r == null) return;
        FileChooser fc = new FileChooser();
        fc.setInitialFileName(r.restaurantCode() + "-" + fileName);
        File f = fc.showSaveDialog(getScene().getWindow());
        if (f == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                byte[] bytes = api.fetchBytes("/api/qr/" + r.id() + suffix + "?size=420");
                Files.write(f.toPath(), bytes);
                Platform.runLater(() -> navigator.setFooterStatus("Saved QR PNG to " + f.getName()));
            } catch (Exception ex) {
                Platform.runLater(() -> FxTheme.showError("Export Error", ex.getMessage()));
            }
        });
    }

    private void simulateQrOpen(boolean tableMode) {
        RestaurantOwnerDto r = venueCombo.getValue();
        if (r == null) return;
        String payload = tableMode ? r.universalTableQrPayload() : r.generalQrPayload();
        CompletableFuture.runAsync(() -> {
            try {
                QrResolveResponse res = api.resolveQr(payload);
                Platform.runLater(() -> navigator.openRestaurantInCustomerMode(res.restaurant(), tableMode));
            } catch (ApiClientException ex) {
                Platform.runLater(() -> FxTheme.showError("QR Simulation", ex.getMessage()));
            }
        });
    }

    private void openRegisterRestaurantDialog() {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Register New Restaurant / Food Stall");
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox box = new VBox(8);
        box.setPadding(new Insets(10));
        box.setPrefWidth(420);
        TextField nF = new TextField();
        TextField tF = new TextField("Street Food Stall");
        TextField cF = new TextField("Snacks, Chaat, Tea");
        TextField aF = new TextField();
        TextField pF = new TextField(api.getCurrentUser() != null ? api.getCurrentUser().phone() : "");
        TextField uF = new TextField();
        Button subBtn = FxTheme.primaryButton("Submit for Admin Approval");
        subBtn.setOnAction(e -> {
            CompletableFuture.runAsync(() -> {
                try {
                    api.registerRestaurant(Map.of(
                            "name", nF.getText().trim(),
                            "vendorType", tF.getText().trim(),
                            "cuisines", cF.getText().trim(),
                            "address", aF.getText().trim(),
                            "phone", pF.getText().trim(),
                            "merchantUpiId", uF.getText().trim()
                    ));
                    Platform.runLater(() -> {
                        dlg.close();
                        refreshData();
                        FxTheme.showInfo("Submitted", "Restaurant submitted with PENDING status. Approve it in Admin Console to make it public.");
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> FxTheme.showError("Registration Error", ex.getMessage()));
                }
            });
        });
        box.getChildren().addAll(
                new Label("Restaurant / Stall Name *:"), nF,
                new Label("Venue Type *:"), tF,
                new Label("Cuisines *:"), cF,
                new Label("Address *:"), aF,
                new Label("Phone *:"), pF,
                new Label("Merchant UPI ID (optional):"), uF,
                subBtn
        );
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }
}
