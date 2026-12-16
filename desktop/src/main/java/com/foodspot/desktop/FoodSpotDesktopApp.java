package com.foodspot.desktop;

import com.foodspot.desktop.api.DesktopDtos.*;
import com.foodspot.desktop.api.FoodSpotApiClient;
import com.foodspot.desktop.ui.FxTheme;
import com.foodspot.desktop.ui.Navigator;
import com.foodspot.desktop.ui.views.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class FoodSpotDesktopApp extends Application implements Navigator {

    private final FoodSpotApiClient api = new FoodSpotApiClient("http://localhost:8080");
    private final BorderPane root = new BorderPane();
    private final StackPane contentHost = new StackPane();

    private final Label sessionBadge = FxTheme.badge("NOT SIGNED IN", FxTheme.SURFACE_ALT, FxTheme.TEXT);
    private final Label backendStatusBadge = FxTheme.badge("Checking Backend...", FxTheme.AMBER_SOFT, Color.web("#92400E"));
    private final Label footerStatus = new Label("Food Spot — Pure JavaFX Desktop Client + Spring Boot Backend");
    private final Button notificationsBtn = FxTheme.outlineButton("Alerts (0)");
    private final Button logoutBtn = FxTheme.outlineButton("Logout / Switch Role");
    private final Button qrQuickBtn = FxTheme.accentButton("Scan QR");

    private WelcomeAuthView welcomeView;
    private CustomerPortalView customerView;
    private OwnerPortalView ownerView;
    private KitchenPortalView kitchenView;
    private AdminPortalView adminView;

    @Override
    public void start(Stage stage) {
        welcomeView = new WelcomeAuthView(api, this);
        customerView = new CustomerPortalView(api, this);
        ownerView = new OwnerPortalView(api, this);
        kitchenView = new KitchenPortalView(api, false);
        adminView = new AdminPortalView(api, this);

        root.setBackground(FxTheme.bg(FxTheme.BG, 0));
        root.setTop(buildTopBar());
        root.setCenter(contentHost);
        root.setBottom(buildFooterBar());

        showView(welcomeView);
        updateHeaderState();
        checkBackendHealth();

        Scene scene = new Scene(root, 1280, 820);
        stage.setTitle("Food Spot — Multi-Vendor Ordering & Kitchen Platform (JavaFX + Spring Boot)");
        stage.setMinWidth(1024);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            ownerView.stopBackgroundTasks();
            kitchenView.stopPolling();
        });
        stage.show();
    }

    private Node buildTopBar() {
        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setBackground(FxTheme.bg(Color.WHITE, 0));
        header.setBorder(new Border(new BorderStroke(
                FxTheme.BORDER, BorderStrokeStyle.SOLID, CornerRadii.EMPTY, new BorderWidths(0, 0, 1, 0))));
        header.setPadding(new Insets(10, 18, 10, 18));

        Label logo = FxTheme.badge(" F ", FxTheme.PRIMARY, Color.WHITE);
        logo.setFont(FxTheme.FONT_TITLE);
        Label brand = FxTheme.title("Food Spot");
        brand.setTextFill(FxTheme.PRIMARY);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        qrQuickBtn.setOnAction(e -> openGuestTableQrScanner());
        notificationsBtn.setOnAction(e -> openNotificationsDialog());
        logoutBtn.setOnAction(e -> onLogout());

        header.getChildren().addAll(logo, brand, sessionBadge, backendStatusBadge, spacer, qrQuickBtn, notificationsBtn, logoutBtn);
        return header;
    }

    private Node buildFooterBar() {
        HBox bar = new HBox(10);
        bar.setBackground(FxTheme.bg(FxTheme.DARK_HEADER, 0));
        bar.setPadding(new Insets(6, 16, 6, 16));
        footerStatus.setFont(FxTheme.FONT_SMALL);
        footerStatus.setTextFill(Color.WHITE);
        bar.getChildren().add(footerStatus);
        return bar;
    }

    private void showView(Node view) {
        contentHost.getChildren().setAll(view);
    }

    private void checkBackendHealth() {
        CompletableFuture.runAsync(() -> {
            boolean ok = api.isBackendHealthy();
            Platform.runLater(() -> {
                if (ok) {
                    backendStatusBadge.setText("API: localhost:8080 ONLINE");
                    backendStatusBadge.setBackground(FxTheme.bg(FxTheme.ACCENT_SOFT, 20));
                    backendStatusBadge.setTextFill(FxTheme.ACCENT_DARK);
                } else {
                    backendStatusBadge.setText("API: OFFLINE");
                    backendStatusBadge.setBackground(FxTheme.bg(FxTheme.PRIMARY_SOFT, 20));
                    backendStatusBadge.setTextFill(FxTheme.PRIMARY_DARK);
                }
            });
        });
    }

    private void updateHeaderState() {
        UserProfileDto u = api.getCurrentUser();
        if (u == null) {
            sessionBadge.setText("Guest / Not Signed In");
            sessionBadge.setBackground(FxTheme.bg(FxTheme.SURFACE_ALT, 20));
            sessionBadge.setTextFill(FxTheme.TEXT);
            notificationsBtn.setVisible(false);
            notificationsBtn.setManaged(false);
        } else {
            sessionBadge.setText(u.role() + ": " + u.fullName());
            sessionBadge.setBackground(FxTheme.bg(FxTheme.ACCENT_SOFT, 20));
            sessionBadge.setTextFill(FxTheme.ACCENT_DARK);
            notificationsBtn.setVisible(true);
            notificationsBtn.setManaged(true);
            refreshNotificationsBadge();
        }
    }

    @Override
    public void onAuthenticated() {
        ownerView.stopBackgroundTasks();
        kitchenView.stopPolling();
        updateHeaderState();
        checkBackendHealth();

        UserProfileDto u = api.getCurrentUser();
        if (u == null) {
            showView(welcomeView);
            return;
        }
        switch (u.role()) {
            case "CUSTOMER" -> {
                showView(customerView);
                customerView.refreshData();
            }
            case "OWNER" -> {
                showView(ownerView);
                ownerView.refreshData();
            }
            case "KITCHEN_STAFF" -> {
                showView(kitchenView);
                kitchenView.setRestaurantId(u.assignedRestaurantId());
                kitchenView.startPolling();
            }
            case "ADMIN" -> {
                showView(adminView);
                adminView.refreshData();
            }
            default -> showView(welcomeView);
        }
        setFooterStatus("Signed in as " + u.fullName() + " (" + u.role() + ")");
    }

    @Override
    public void onLogout() {
        ownerView.stopBackgroundTasks();
        kitchenView.stopPolling();
        api.logout();
        updateHeaderState();
        showView(welcomeView);
        welcomeView.loadDemoAccounts();
        setFooterStatus("Signed out cleanly.");
    }

    @Override
    public void openGuestTableQrScanner() {
        showView(customerView);
        customerView.refreshData();
        customerView.openQrScannerModal();
    }

    @Override
    public void openRestaurantInCustomerMode(RestaurantPublicDto restaurant, boolean tableQrMode) {
        showView(customerView);
        customerView.openRestaurant(restaurant, tableQrMode);
    }

    @Override
    public void openChatbotForRestaurant(RestaurantPublicDto restaurant) {
        showView(customerView);
        customerView.refreshData();
        customerView.openChatbotForRestaurant(restaurant);
    }

    @Override
    public void setFooterStatus(String text) {
        footerStatus.setText(text);
    }

    @Override
    public void refreshNotificationsBadge() {
        if (!api.isAuthenticated()) return;
        CompletableFuture.runAsync(() -> {
            try {
                List<AppNotificationDto> list = api.getMyNotifications();
                long unread = list.stream().filter(n -> !n.read()).count();
                Platform.runLater(() -> notificationsBtn.setText("Alerts (" + unread + ")"));
            } catch (Exception ignored) {}
        });
    }

    private void openNotificationsDialog() {
        if (!api.isAuthenticated()) return;
        CompletableFuture.runAsync(() -> {
            try {
                List<AppNotificationDto> list = api.getMyNotifications();
                Platform.runLater(() -> {
                    Dialog<Void> dlg = new Dialog<>();
                    dlg.setTitle("Notifications");
                    dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
                    VBox box = new VBox(8);
                    box.setPadding(new Insets(10));
                    box.setPrefWidth(460);
                    if (list.isEmpty()) {
                        box.getChildren().add(FxTheme.muted("No notifications yet."));
                    } else {
                        for (AppNotificationDto n : list) {
                            HBox row = FxTheme.hCard(10);
                            VBox info = new VBox(2);
                            HBox.setHgrow(info, Priority.ALWAYS);
                            info.getChildren().addAll(FxTheme.h3(n.title()), FxTheme.muted(n.message()));
                            row.getChildren().add(info);
                            if (!n.read()) {
                                Button mark = FxTheme.outlineButton("Read");
                                mark.setOnAction(e -> CompletableFuture.runAsync(() -> {
                                    api.markNotificationRead(n.id());
                                    Platform.runLater(() -> {
                                        mark.setDisable(true);
                                        refreshNotificationsBadge();
                                    });
                                }));
                                row.getChildren().add(mark);
                            }
                            box.getChildren().add(row);
                        }
                    }
                    dlg.getDialogPane().setContent(FxTheme.cleanScroll(box));
                    dlg.getDialogPane().setPrefHeight(420);
                    dlg.showAndWait();
                });
            } catch (Exception ignored) {}
        });
    }
}
