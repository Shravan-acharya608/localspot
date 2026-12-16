package com.foodspot.desktop.ui.views;

import com.foodspot.desktop.api.DesktopDtos.DemoAccountDto;
import com.foodspot.desktop.api.DesktopDtos.ForgotPasswordDemoResponse;
import com.foodspot.desktop.api.FoodSpotApiClient;
import com.foodspot.desktop.api.FoodSpotApiClient.ApiClientException;
import com.foodspot.desktop.ui.FxTheme;
import com.foodspot.desktop.ui.Navigator;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class WelcomeAuthView extends BorderPane {

    private final FoodSpotApiClient api;
    private final Navigator navigator;
    private final VBox demoCardsBox = new VBox(8);

    public WelcomeAuthView(FoodSpotApiClient api, Navigator navigator) {
        this.api = api;
        this.navigator = navigator;
        setBackground(FxTheme.bg(FxTheme.BG, 0));
        setPadding(new Insets(20));
        buildUi();
        loadDemoAccounts();
    }

    private void buildUi() {
        // Hero Banner
        VBox hero = FxTheme.card(18);
        hero.setBackground(FxTheme.bg(FxTheme.DARK_HEADER, 14));
        hero.setBorder(Border.EMPTY);
        Label badge = FxTheme.badge("NATIVE JAVAFX DESKTOP CLIENT  •  SPRING BOOT REST BACKEND", FxTheme.PRIMARY, Color.WHITE);
        Label h1 = new Label("Food Spot — Multi-Vendor Street Food & Restaurant Platform");
        h1.setFont(FxTheme.FONT_HERO);
        h1.setTextFill(Color.WHITE);
        h1.setWrapText(true);
        Label sub = new Label("Preorder fresh meals en-route, dine via Universal Table QR without waiting, "
                + "chat with Food Spot's rule-driven Java chatbot, automate kitchen preparation times, "
                + "and pay via UPI-first Demo Mode.");
        sub.setFont(FxTheme.FONT_BODY);
        sub.setTextFill(Color.web("#CBD5E1"));
        sub.setWrapText(true);

        HBox heroActions = new HBox(10);
        Button walkInBtn = FxTheme.accentButton("Walk-In Guest: Scan QR (No Login Required)");
        walkInBtn.setOnAction(e -> navigator.openGuestTableQrScanner());
        Button refreshDemoBtn = FxTheme.outlineButton("Reconnect / Load Demo Accounts");
        refreshDemoBtn.setOnAction(e -> loadDemoAccounts());
        heroActions.getChildren().addAll(walkInBtn, refreshDemoBtn);

        hero.getChildren().addAll(badge, h1, sub, heroActions);
        setTop(hero);
        BorderPane.setMargin(hero, new Insets(0, 0, 16, 0));

        // 2-Column Main Area: Left = Login + Registration | Right = 1-Click Demo Role Access
        HBox grid = new HBox(16);
        grid.setAlignment(Pos.TOP_LEFT);

        // Left Column: Tabs for Login & Register
        VBox authCard = FxTheme.card(18);
        HBox.setHgrow(authCard, Priority.ALWAYS);
        authCard.setPrefWidth(560);

        TabPane authTabs = new TabPane();
        authTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        authTabs.getTabs().addAll(
                new Tab("Sign In", buildLoginPane()),
                new Tab("Create Exclusive Account", buildRegisterPane())
        );
        authCard.getChildren().add(authTabs);

        // Right Column: Quick Demo Access for Evaluation
        VBox demoCard = FxTheme.card(18);
        HBox.setHgrow(demoCard, Priority.ALWAYS);
        demoCard.setPrefWidth(560);
        Label dBadge = FxTheme.badge("LOCAL DEMO MODE  •  ZERO CREDENTIALS NEEDED", FxTheme.AMBER_SOFT, Color.web("#92400E"));
        Label dTitle = FxTheme.h2("1-Click Demo Login (All 4 Exclusive Roles)");
        Label dDesc = FxTheme.muted("Test strict vendor isolation, Dual QR workflow, Kitchen Voice Scheduling, "
                + "Simulated WhatsApp Chatbot, and Admin Vendor Approvals immediately.");
        demoCard.getChildren().addAll(dBadge, dTitle, dDesc, FxTheme.cleanScroll(demoCardsBox));

        grid.getChildren().addAll(authCard, demoCard);
        setCenter(FxTheme.cleanScroll(grid));
    }

    private VBox buildLoginPane() {
        VBox box = new VBox(12);
        box.setPadding(new Insets(16, 4, 4, 4));

        Label lbl = FxTheme.h2("Sign In to Food Spot");
        TextField emailField = new TextField();
        emailField.setPromptText("Email address (e.g. riya@foodspot.demo)");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Password");

        Label statusMsg = FxTheme.muted("");
        Button loginBtn = FxTheme.primaryButton("Sign In ->");
        loginBtn.setMaxWidth(Double.MAX_VALUE);

        Runnable doLogin = () -> {
            String em = emailField.getText().trim();
            String pw = passField.getText();
            if (em.isEmpty() || pw.isEmpty()) {
                statusMsg.setText("Enter both email and password.");
                statusMsg.setTextFill(FxTheme.PRIMARY_DARK);
                return;
            }
            loginBtn.setDisable(true);
            statusMsg.setText("Signing in...");
            statusMsg.setTextFill(FxTheme.MUTED);
            CompletableFuture.runAsync(() -> {
                try {
                    api.login(em, pw);
                    Platform.runLater(() -> {
                        loginBtn.setDisable(false);
                        navigator.onAuthenticated();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> {
                        loginBtn.setDisable(false);
                        statusMsg.setText(ex.getMessage());
                        statusMsg.setTextFill(FxTheme.PRIMARY_DARK);
                    });
                }
            });
        };

        loginBtn.setOnAction(e -> doLogin.run());
        passField.setOnAction(e -> doLogin.run());

        Button forgotBtn = FxTheme.outlineButton("Forgot / Reset Password");
        forgotBtn.setOnAction(e -> openResetPasswordDialog(emailField.getText().trim()));

        box.getChildren().addAll(lbl, new Label("Email:"), emailField, new Label("Password:"), passField, statusMsg, loginBtn, forgotBtn);
        return box;
    }

    private VBox buildRegisterPane() {
        VBox box = new VBox(10);
        box.setPadding(new Insets(16, 4, 4, 4));

        VBox note = FxTheme.banner(FxTheme.BLUE_SOFT, FxTheme.BLUE);
        note.getChildren().add(FxTheme.muted("Exclusive Role Policy: One email account can register as either Customer OR Restaurant Owner (never both)."));

        TextField nameF = new TextField();
        nameF.setPromptText("Full Name");
        TextField emailF = new TextField();
        emailF.setPromptText("Email Address");
        TextField phoneF = new TextField();
        phoneF.setPromptText("10-digit Mobile Number");
        PasswordField passF = new PasswordField();
        passF.setPromptText("Password (min 6 chars)");
        ComboBox<String> roleCombo = new ComboBox<>();
        roleCombo.getItems().addAll("CUSTOMER", "OWNER");
        roleCombo.setValue("CUSTOMER");
        roleCombo.setMaxWidth(Double.MAX_VALUE);

        Label errLbl = FxTheme.muted("");
        Button regBtn = FxTheme.accentButton("Create Account & Enter");
        regBtn.setMaxWidth(Double.MAX_VALUE);
        regBtn.setOnAction(e -> {
            String n = nameF.getText().trim();
            String em = emailF.getText().trim();
            String ph = phoneF.getText().trim();
            String pw = passF.getText();
            if (n.isEmpty() || em.isEmpty() || ph.isEmpty() || pw.length() < 6) {
                errLbl.setText("Fill all fields (password must be at least 6 characters).");
                errLbl.setTextFill(FxTheme.PRIMARY_DARK);
                return;
            }
            regBtn.setDisable(true);
            CompletableFuture.runAsync(() -> {
                try {
                    api.register(n, em, ph, pw, roleCombo.getValue());
                    Platform.runLater(() -> {
                        regBtn.setDisable(false);
                        navigator.onAuthenticated();
                    });
                } catch (ApiClientException ex) {
                    Platform.runLater(() -> {
                        regBtn.setDisable(false);
                        errLbl.setText(ex.getMessage());
                        errLbl.setTextFill(FxTheme.PRIMARY_DARK);
                    });
                }
            });
        });

        box.getChildren().addAll(note,
                new Label("Full Name:"), nameF,
                new Label("Email:"), emailF,
                new Label("Phone:"), phoneF,
                new Label("Password:"), passF,
                new Label("Account Role:"), roleCombo,
                errLbl, regBtn);
        return box;
    }

    public final void loadDemoAccounts() {
        demoCardsBox.getChildren().setAll(FxTheme.muted("Connecting to Food Spot backend at http://localhost:8080..."));
        CompletableFuture.runAsync(() -> {
            try {
                List<DemoAccountDto> accounts = api.getDemoAccounts();
                Platform.runLater(() -> {
                    demoCardsBox.getChildren().clear();
                    for (DemoAccountDto acc : accounts) {
                        HBox row = FxTheme.hCard(12);
                        row.setAlignment(Pos.CENTER_LEFT);
                        VBox info = new VBox(3);
                        HBox.setHgrow(info, Priority.ALWAYS);
                        Label title = FxTheme.h3(acc.label());
                        Label meta = FxTheme.muted(acc.email() + "  |  Role: " + acc.role() + "  |  " + acc.notes());
                        info.getChildren().addAll(title, meta);

                        Button btn = FxTheme.outlineButton("Enter ->");
                        btn.setOnAction(ev -> {
                            btn.setDisable(true);
                            CompletableFuture.runAsync(() -> {
                                try {
                                    api.login(acc.email(), acc.demoPassword());
                                    Platform.runLater(() -> {
                                        btn.setDisable(false);
                                        navigator.onAuthenticated();
                                    });
                                } catch (ApiClientException ex) {
                                    Platform.runLater(() -> {
                                        btn.setDisable(false);
                                        FxTheme.showError("Login Failed", ex.getMessage());
                                    });
                                }
                            });
                        });
                        row.getChildren().addAll(info, btn);
                        demoCardsBox.getChildren().add(row);
                    }
                    navigator.setFooterStatus("Backend connected — ready for local demo.");
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    demoCardsBox.getChildren().clear();
                    VBox err = FxTheme.banner(FxTheme.PRIMARY_SOFT, FxTheme.PRIMARY);
                    err.getChildren().addAll(
                            FxTheme.h3("Backend Server Offline"),
                            FxTheme.muted("Start the Spring Boot backend (run-backend.bat or ./gradlew :backend:run) and click 'Reconnect'.")
                    );
                    demoCardsBox.getChildren().add(err);
                    navigator.setFooterStatus("Backend unreachable at http://localhost:8080");
                });
            }
        });
    }

    private void openResetPasswordDialog(String prefillEmail) {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Password Reset (Local Demo Mode)");
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox content = new VBox(10);
        content.setPadding(new Insets(12));
        content.setPrefWidth(420);

        TextField emailF = new TextField(prefillEmail);
        emailF.setPromptText("Account Email");
        Label codeInfo = FxTheme.muted("Step 1: Request a 6-digit demo reset code.");
        Button sendCodeBtn = FxTheme.outlineButton("Generate Reset Code");

        TextField codeF = new TextField();
        codeF.setPromptText("6-digit Reset Code");
        PasswordField newPassF = new PasswordField();
        newPassF.setPromptText("New Password (min 6 chars)");
        Button resetBtn = FxTheme.primaryButton("Reset Password");

        sendCodeBtn.setOnAction(e -> {
            try {
                ForgotPasswordDemoResponse res = api.forgotPassword(emailF.getText().trim());
                codeInfo.setText(res.notice() + " Code: " + res.demoResetCode());
                codeInfo.setTextFill(FxTheme.ACCENT_DARK);
                codeF.setText(res.demoResetCode());
            } catch (ApiClientException ex) {
                codeInfo.setText(ex.getMessage());
                codeInfo.setTextFill(FxTheme.PRIMARY_DARK);
            }
        });

        resetBtn.setOnAction(e -> {
            try {
                api.resetPassword(emailF.getText().trim(), codeF.getText().trim(), newPassF.getText());
                FxTheme.showInfo("Success", "Password updated! You can now sign in with your new password.");
                dlg.close();
            } catch (ApiClientException ex) {
                FxTheme.showError("Reset Failed", ex.getMessage());
            }
        });

        content.getChildren().addAll(
                new Label("Email:"), emailF, sendCodeBtn, codeInfo,
                new Separator(),
                new Label("Reset Code:"), codeF,
                new Label("New Password:"), newPassF,
                resetBtn
        );
        dlg.getDialogPane().setContent(content);
        dlg.showAndWait();
    }
}
