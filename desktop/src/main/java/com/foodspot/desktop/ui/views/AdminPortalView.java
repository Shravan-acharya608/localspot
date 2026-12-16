package com.foodspot.desktop.ui.views;

import com.foodspot.desktop.api.DesktopDtos.*;
import com.foodspot.desktop.api.FoodSpotApiClient;
import com.foodspot.desktop.api.FoodSpotApiClient.ApiClientException;
import com.foodspot.desktop.ui.FxTheme;
import com.foodspot.desktop.ui.Navigator;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class AdminPortalView extends BorderPane {

    private final FoodSpotApiClient api;
    private final Navigator navigator;

    private final Label kpiPending = new Label("0");
    private final Label kpiApproved = new Label("0");
    private final Label kpiOrders = new Label("0");
    private final Label kpiRevenue = new Label("Rs 0");
    private final Label kpiComplaints = new Label("0");
    private final Label kpiUsers = new Label("0");
    private final Label firebaseBadge = FxTheme.badge("LOCAL H2 MODE", FxTheme.BLUE_SOFT, FxTheme.BLUE);

    private final VBox pendingBox = new VBox(10);
    private final VBox restaurantsBox = new VBox(8);
    private final VBox usersBox = new VBox(8);
    private final TableView<OrderDto> ordersTable = new TableView<>();
    private final TableView<PaymentDto> paymentsTable = new TableView<>();
    private final VBox feedbackBox = new VBox(8);
    private final VBox auditBox = new VBox(6);

    private final TextField cfgGstF = new TextField();
    private final TextField cfgAdvMinsF = new TextField();
    private final CheckBox cfgDemoCheck = new CheckBox("Demo Mode Enabled");
    private final TextField cfgSupportF = new TextField();

    public AdminPortalView(FoodSpotApiClient api, Navigator navigator) {
        this.api = api;
        this.navigator = navigator;
        setBackground(FxTheme.bg(FxTheme.BG, 0));
        setPadding(new Insets(14));
        buildUi();
    }

    private void buildUi() {
        VBox top = new VBox(10);
        HBox head = new HBox(10);
        head.setAlignment(Pos.CENTER_LEFT);
        Label title = FxTheme.title("Platform Administration & Governance Console");
        HBox.setHgrow(title, Priority.ALWAYS);
        Button refBtn = FxTheme.outlineButton("Refresh All");
        refBtn.setOnAction(e -> refreshData());
        head.getChildren().addAll(title, firebaseBadge, refBtn);

        HBox kpis = new HBox(10);
        kpis.getChildren().addAll(
                FxTheme.kpiCard("Pending Approvals", kpiPending, FxTheme.AMBER),
                FxTheme.kpiCard("Approved Vendors", kpiApproved, FxTheme.ACCENT),
                FxTheme.kpiCard("Total Orders", kpiOrders, FxTheme.PRIMARY),
                FxTheme.kpiCard("Verified Revenue", kpiRevenue, FxTheme.BLUE),
                FxTheme.kpiCard("Open Complaints", kpiComplaints, FxTheme.PRIMARY_DARK),
                FxTheme.kpiCard("Accounts", kpiUsers, FxTheme.DARK_HEADER)
        );
        top.getChildren().addAll(head, kpis);
        setTop(top);
        BorderPane.setMargin(top, new Insets(0, 0, 12, 0));

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(
                new Tab("Pending Vendor Approvals", FxTheme.cleanScroll(padded(pendingBox))),
                new Tab("Restaurants & Vendors", FxTheme.cleanScroll(padded(restaurantsBox))),
                new Tab("Customer & Staff Accounts", FxTheme.cleanScroll(padded(usersBox))),
                new Tab("Platform Orders", buildOrdersTablePane()),
                new Tab("Payment Records", buildPaymentsTablePane()),
                new Tab("Feedback & Complaints", FxTheme.cleanScroll(padded(feedbackBox))),
                new Tab("Activity & Audit Logs", FxTheme.cleanScroll(padded(auditBox))),
                new Tab("Platform Config", buildConfigPane())
        );
        setCenter(tabs);
    }

    private Node padded(VBox box) {
        box.setPadding(new Insets(14));
        return box;
    }

    private Node buildOrdersTablePane() {
        TableColumn<OrderDto, String> c1 = new TableColumn<>("Order #");
        c1.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().orderNumber()));
        TableColumn<OrderDto, String> c2 = new TableColumn<>("Restaurant");
        c2.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().restaurantName()));
        TableColumn<OrderDto, String> c3 = new TableColumn<>("Customer");
        c3.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().customerName()));
        TableColumn<OrderDto, String> c4 = new TableColumn<>("Mode");
        c4.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mode()));
        TableColumn<OrderDto, String> c5 = new TableColumn<>("Total (INR)");
        c5.setCellValueFactory(d -> new SimpleStringProperty(String.format(Locale.ROOT, "%.2f", d.getValue().totalInr())));
        TableColumn<OrderDto, String> c6 = new TableColumn<>("Order Status");
        c6.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().orderStatus()));
        TableColumn<OrderDto, String> c7 = new TableColumn<>("Payment Status");
        c7.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentStatus()));

        ordersTable.getColumns().setAll(List.of(c1, c2, c3, c4, c5, c6, c7));
        ordersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox wrap = new VBox(ordersTable);
        wrap.setPadding(new Insets(12));
        VBox.setVgrow(ordersTable, Priority.ALWAYS);
        return wrap;
    }

    private Node buildPaymentsTablePane() {
        TableColumn<PaymentDto, String> c1 = new TableColumn<>("Payment Ref");
        c1.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentRef()));
        TableColumn<PaymentDto, String> c2 = new TableColumn<>("Order #");
        c2.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().orderNumber()));
        TableColumn<PaymentDto, String> c3 = new TableColumn<>("Method");
        c3.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().method()));
        TableColumn<PaymentDto, String> c4 = new TableColumn<>("Amount (INR)");
        c4.setCellValueFactory(d -> new SimpleStringProperty(String.format(Locale.ROOT, "%.2f", d.getValue().amountInr())));
        TableColumn<PaymentDto, String> c5 = new TableColumn<>("Status");
        c5.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status()));
        TableColumn<PaymentDto, String> c6 = new TableColumn<>("Mode");
        c6.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().demoMode() ? "DEMO" : "LIVE"));

        paymentsTable.getColumns().setAll(List.of(c1, c2, c3, c4, c5, c6));
        paymentsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox wrap = new VBox(paymentsTable);
        wrap.setPadding(new Insets(12));
        VBox.setVgrow(paymentsTable, Priority.ALWAYS);
        return wrap;
    }

    private Node buildConfigPane() {
        VBox card = FxTheme.card(16);
        card.setMaxWidth(480);
        Button saveBtn = FxTheme.primaryButton("Save Platform Configuration");
        saveBtn.setOnAction(e -> {
            CompletableFuture.runAsync(() -> {
                try {
                    api.updateAdminConfig(Map.of(
                            "gstRate", Double.parseDouble(cfgGstF.getText().trim()),
                            "maxAdvanceOrderMinutes", Integer.parseInt(cfgAdvMinsF.getText().trim()),
                            "demoModeEnabled", cfgDemoCheck.isSelected(),
                            "supportPhone", cfgSupportF.getText().trim()
                    ));
                    Platform.runLater(() -> {
                        FxTheme.showInfo("Saved", "Platform configuration updated.");
                        refreshData();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> FxTheme.showError("Config Error", ex.getMessage()));
                }
            });
        });
        card.getChildren().addAll(FxTheme.h2("Platform Configuration"),
                new Label("GST Rate (e.g. 0.05 for 5%):"), cfgGstF,
                new Label("Max Advance Order Window (minutes):"), cfgAdvMinsF,
                cfgDemoCheck,
                new Label("Support Phone:"), cfgSupportF,
                saveBtn);
        VBox wrap = new VBox(card);
        wrap.setPadding(new Insets(14));
        return wrap;
    }

    public void refreshData() {
        CompletableFuture.runAsync(() -> {
            try {
                AdminOverviewDto ov = api.getAdminOverview();
                List<RestaurantOwnerDto> pending = api.getAdminRestaurants("PENDING");
                List<RestaurantOwnerDto> allRests = api.getAdminRestaurants(null);
                List<UserProfileDto> users = api.getAdminUsers();
                List<OrderDto> orders = api.getAdminOrders();
                List<PaymentDto> payments = api.getAdminPayments();
                List<FeedbackDto> feedback = api.getAdminFeedback();
                List<AuditLogDto> logs = api.getAdminAuditLogs();
                PlatformConfigDto cfg = api.getAdminConfig();

                Platform.runLater(() -> {
                    kpiPending.setText(String.valueOf(ov.pendingVendors()));
                    kpiApproved.setText(String.valueOf(ov.approvedRestaurants()));
                    kpiOrders.setText(String.valueOf(ov.totalOrders()));
                    kpiRevenue.setText("Rs " + String.format(Locale.ROOT, "%.0f", ov.totalVerifiedRevenueInr()));
                    kpiComplaints.setText(String.valueOf(ov.openComplaints()));
                    kpiUsers.setText(String.valueOf(ov.totalUsers()));
                    firebaseBadge.setText(ov.firebaseEnabled() ? "FIREBASE ADMIN CONNECTED" : "LOCAL H2 DEMO MODE");

                    renderPending(pending);
                    renderRestaurants(allRests);
                    renderUsers(users);
                    ordersTable.getItems().setAll(orders);
                    paymentsTable.getItems().setAll(payments);
                    renderFeedback(feedback);
                    renderLogs(logs);

                    cfgGstF.setText(String.valueOf(cfg.gstRate()));
                    cfgAdvMinsF.setText(String.valueOf(cfg.maxAdvanceOrderMinutes()));
                    cfgDemoCheck.setSelected(cfg.demoModeEnabled());
                    cfgSupportF.setText(cfg.supportPhone());
                });
            } catch (ApiClientException ex) {
                Platform.runLater(() -> navigator.setFooterStatus("Admin sync error: " + ex.getMessage()));
            }
        });
    }

    private void renderPending(List<RestaurantOwnerDto> pending) {
        pendingBox.getChildren().clear();
        if (pending.isEmpty()) {
            pendingBox.getChildren().add(FxTheme.muted("No pending vendor registration requests."));
            return;
        }
        for (RestaurantOwnerDto r : pending) {
            HBox row = FxTheme.hCard(12);
            row.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            info.getChildren().addAll(
                    FxTheme.h3(r.name() + " (" + r.vendorType() + ") — " + r.cuisines()),
                    FxTheme.muted("Address: " + r.address() + " | Phone: " + r.phone() + " | UPI: " + r.merchantUpiId())
            );
            Button appBtn = FxTheme.accentButton("Approve");
            appBtn.setOnAction(e -> CompletableFuture.runAsync(() -> {
                api.approveRestaurant(r.id());
                Platform.runLater(() -> {
                    navigator.setFooterStatus("Approved " + r.name());
                    refreshData();
                });
            }));
            Button rejBtn = FxTheme.primaryButton("Reject");
            rejBtn.setOnAction(e -> {
                TextInputDialog tid = new TextInputDialog("Incomplete hygiene / address verification");
                tid.setTitle("Reject Vendor");
                tid.setHeaderText("Enter rejection reason for " + r.name());
                tid.showAndWait().ifPresent(reason -> CompletableFuture.runAsync(() -> {
                    api.rejectRestaurant(r.id(), reason);
                    Platform.runLater(this::refreshData);
                }));
            });
            row.getChildren().addAll(info, appBtn, rejBtn);
            pendingBox.getChildren().add(row);
        }
    }

    private void renderRestaurants(List<RestaurantOwnerDto> all) {
        restaurantsBox.getChildren().clear();
        for (RestaurantOwnerDto r : all) {
            HBox row = FxTheme.hCard(10);
            row.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(2);
            HBox.setHgrow(info, Priority.ALWAYS);
            info.getChildren().addAll(
                    FxTheme.h3(r.name() + " [" + r.restaurantCode() + "]"),
                    FxTheme.muted("Status: " + r.status() + " | " + r.address())
            );
            boolean active = "APPROVED".equals(r.status());
            Button togBtn = FxTheme.outlineButton(active ? "Suspend" : "Activate");
            togBtn.setOnAction(e -> CompletableFuture.runAsync(() -> {
                api.toggleRestaurantActive(r.id(), !active);
                Platform.runLater(this::refreshData);
            }));
            row.getChildren().addAll(info, togBtn);
            restaurantsBox.getChildren().add(row);
        }
    }

    private void renderUsers(List<UserProfileDto> users) {
        usersBox.getChildren().clear();
        for (UserProfileDto u : users) {
            HBox row = FxTheme.hCard(10);
            row.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(2);
            HBox.setHgrow(info, Priority.ALWAYS);
            info.getChildren().addAll(
                    FxTheme.h3(u.fullName() + " (" + u.email() + ")"),
                    FxTheme.muted("Exclusive Role: " + u.role() + " | Phone: " + u.phone())
            );
            Label badge = FxTheme.badge(u.active() ? "ACTIVE" : "SUSPENDED",
                    u.active() ? FxTheme.ACCENT_SOFT : FxTheme.PRIMARY_SOFT,
                    u.active() ? FxTheme.ACCENT_DARK : FxTheme.PRIMARY_DARK);
            row.getChildren().addAll(info, badge);
            if (!"ADMIN".equals(u.role())) {
                Button tog = FxTheme.outlineButton(u.active() ? "Suspend Account" : "Reactivate");
                tog.setOnAction(e -> CompletableFuture.runAsync(() -> {
                    api.toggleUserActive(u.uid(), !u.active());
                    Platform.runLater(this::refreshData);
                }));
                row.getChildren().add(tog);
            }
            usersBox.getChildren().add(row);
        }
    }

    private void renderFeedback(List<FeedbackDto> list) {
        feedbackBox.getChildren().clear();
        if (list.isEmpty()) {
            feedbackBox.getChildren().add(FxTheme.muted("No feedback or complaints yet."));
            return;
        }
        for (FeedbackDto f : list) {
            HBox row = FxTheme.hCard(10);
            row.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            info.getChildren().addAll(
                    FxTheme.h3("[" + f.type() + "] " + f.restaurantName() + " — " + f.rating() + "/5 (" + f.status() + ")"),
                    FxTheme.body(f.comment() + " — by " + f.customerName())
            );
            row.getChildren().add(info);
            if ("OPEN".equals(f.status())) {
                Button resBtn = FxTheme.accentButton("Resolve");
                resBtn.setOnAction(e -> CompletableFuture.runAsync(() -> {
                    api.resolveFeedback(f.id());
                    Platform.runLater(this::refreshData);
                }));
                row.getChildren().add(resBtn);
            }
            feedbackBox.getChildren().add(row);
        }
    }

    private void renderLogs(List<AuditLogDto> logs) {
        auditBox.getChildren().clear();
        for (AuditLogDto l : logs) {
            auditBox.getChildren().add(FxTheme.muted("[" + l.createdAt() + "] "
                    + l.actorRole() + " (" + l.actorUid() + ") -> "
                    + l.action() + " " + l.targetType() + ":" + l.targetId()
                    + (l.details() != null ? " — " + l.details() : "")));
        }
    }
}
