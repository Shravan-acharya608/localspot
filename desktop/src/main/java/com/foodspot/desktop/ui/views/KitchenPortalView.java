package com.foodspot.desktop.ui.views;

import com.foodspot.desktop.api.DesktopDtos.*;
import com.foodspot.desktop.api.FoodSpotApiClient;
import com.foodspot.desktop.api.FoodSpotApiClient.ApiClientException;
import com.foodspot.desktop.ui.AudioNotifier;
import com.foodspot.desktop.ui.FxTheme;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Hands-Free Kitchen Display & Automatic Preparation Scheduler.
 * Used standalone for KITCHEN_STAFF AND embedded inside OwnerPortalView for solo street vendors.
 */
public class KitchenPortalView extends BorderPane {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final FoodSpotApiClient api;
    private final boolean embeddedMode;
    private Long restaurantId;

    private final Label clockBanner = new Label("Live Kitchen Clock: --:--");
    private final Slider simOffsetSlider = new Slider(0, 60, 0);
    private final Label simOffsetLabel = new Label("+0 mins");
    private final VBox batchesBox = new VBox(8);
    private final VBox duePriorityBox = new VBox(8);
    private final VBox missedBox = new VBox(8);
    private final VBox upcomingBox = new VBox(8);
    private final VBox alertsBox = new VBox(6);

    private final Set<String> announcedBatchSignatures = new HashSet<>();
    private Timeline pollTimeline;

    public KitchenPortalView(FoodSpotApiClient api, boolean embeddedMode) {
        this.api = api;
        this.embeddedMode = embeddedMode;
        setBackground(FxTheme.bg(FxTheme.BG, 0));
        setPadding(new Insets(embeddedMode ? 8 : 16));
        buildUi();
    }

    public void setRestaurantId(Long restaurantId) {
        this.restaurantId = restaurantId;
        refreshData();
    }

    public void startPolling() {
        stopPolling();
        pollTimeline = new Timeline(new KeyFrame(Duration.seconds(6), e -> refreshData()));
        pollTimeline.setCycleCount(Timeline.INDEFINITE);
        pollTimeline.play();
    }

    public void stopPolling() {
        if (pollTimeline != null) {
            pollTimeline.stop();
        }
    }

    private void buildUi() {
        VBox top = new VBox(10);
        top.setBackground(FxTheme.bg(FxTheme.DARK_HEADER, 12));
        top.setPadding(new Insets(14));

        HBox row1 = new HBox(12);
        row1.setAlignment(Pos.CENTER_LEFT);
        VBox titles = new VBox(3);
        HBox.setHgrow(titles, Priority.ALWAYS);
        Label t = new Label(embeddedMode
                ? "Solo Vendor Live Kitchen & Automated Prep Scheduler"
                : "Hands-Free Kitchen Preparation Display & Voice Alerts");
        t.setFont(FxTheme.FONT_TITLE);
        t.setTextFill(Color.WHITE);
        clockBanner.setFont(FxTheme.FONT_BODY);
        clockBanner.setTextFill(Color.web("#86EFAC"));
        titles.getChildren().addAll(t, clockBanner);

        Button speakBtn = FxTheme.accentButton("Speak Due Batches");
        speakBtn.setOnAction(e -> speakCurrentDueBatches(true));

        ToggleButton muteBtn = new ToggleButton("Audio: ON");
        muteBtn.setFont(FxTheme.FONT_BOLD);
        muteBtn.setOnAction(e -> {
            AudioNotifier.setMuted(muteBtn.isSelected());
            muteBtn.setText(muteBtn.isSelected() ? "Audio: MUTED" : "Audio: ON");
        });

        Button refreshBtn = FxTheme.outlineButton("Refresh");
        refreshBtn.setOnAction(e -> refreshData());

        row1.getChildren().addAll(titles, speakBtn, muteBtn, refreshBtn);

        HBox simRow = new HBox(10);
        simRow.setAlignment(Pos.CENTER_LEFT);
        Label simTxt = new Label("Demo Prep-Clock Advance:");
        simTxt.setTextFill(Color.web("#CBD5E1"));
        simOffsetLabel.setTextFill(Color.WHITE);
        simOffsetLabel.setFont(FxTheme.FONT_BOLD);
        simOffsetSlider.setPrefWidth(260);
        simOffsetSlider.valueProperty().addListener((obs, ov, nv) -> {
            int mins = nv.intValue();
            simOffsetLabel.setText("+" + mins + " mins");
            if (!simOffsetSlider.isValueChanging()) {
                refreshData();
            }
        });
        simOffsetSlider.setOnMouseReleased(e -> refreshData());
        simRow.getChildren().addAll(simTxt, simOffsetSlider, simOffsetLabel);

        top.getChildren().addAll(row1, simRow);
        setTop(top);
        BorderPane.setMargin(top, new Insets(0, 0, 12, 0));

        // 2x2 / 2-column responsive layout
        HBox body = new HBox(14);

        VBox leftCol = FxTheme.card(14);
        HBox.setHgrow(leftCol, Priority.ALWAYS);
        leftCol.setPrefWidth(540);
        Label bh = FxTheme.h2("Consolidated Cooking Batches (Auto-Grouped Dishes)");
        Label bhSub = FxTheme.muted("No manual status clicking required — start cooking when the scheduled prep window arrives.");
        leftCol.getChildren().addAll(bh, bhSub, FxTheme.cleanScroll(batchesBox));

        VBox rightCol = new VBox(12);
        HBox.setHgrow(rightCol, Priority.ALWAYS);
        rightCol.setPrefWidth(560);

        VBox dueCard = FxTheme.card(12);
        dueCard.getChildren().addAll(FxTheme.h3("Priority & Due Now"), FxTheme.cleanScroll(duePriorityBox));
        dueCard.setPrefHeight(200);

        VBox missedCard = FxTheme.card(12);
        missedCard.getChildren().addAll(FxTheme.h3("Overdue / Missed Prep Windows"), FxTheme.cleanScroll(missedBox));
        missedCard.setPrefHeight(160);

        VBox upcomingCard = FxTheme.card(12);
        upcomingCard.getChildren().addAll(FxTheme.h3("Upcoming Scheduled Prep"), FxTheme.cleanScroll(upcomingBox));
        upcomingCard.setPrefHeight(180);

        VBox alertsCard = FxTheme.card(12);
        alertsCard.getChildren().addAll(FxTheme.h3("Automatic Kitchen Notification Log"), FxTheme.cleanScroll(alertsBox));
        alertsCard.setPrefHeight(160);

        rightCol.getChildren().addAll(dueCard, missedCard, upcomingCard, alertsCard);
        body.getChildren().addAll(leftCol, rightCol);
        setCenter(FxTheme.cleanScroll(body));
    }

    public final void refreshData() {
        Long targetId = restaurantId;
        if (targetId == null && api.getCurrentUser() != null) {
            targetId = api.getCurrentUser().assignedRestaurantId();
        }
        if (targetId == null) return;
        Long finalId = targetId;
        int offset = (int) simOffsetSlider.getValue();

        CompletableFuture.runAsync(() -> {
            try {
                KitchenDashboardDto dto = api.getKitchenDashboard(finalId, offset);
                Platform.runLater(() -> renderDashboard(dto));
            } catch (ApiClientException ex) {
                Platform.runLater(() -> clockBanner.setText("Kitchen error: " + ex.getMessage()));
            }
        });
    }

    private void renderDashboard(KitchenDashboardDto dto) {
        clockBanner.setText(dto.restaurantName() + "  |  Effective Clock: "
                + (dto.effectiveClock() != null ? dto.effectiveClock().format(TIME_FMT) : "--:--")
                + "  |  Auto-Polling Active");

        batchesBox.getChildren().clear();
        if (dto.consolidatedBatches().isEmpty()) {
            batchesBox.getChildren().add(FxTheme.muted("No dishes due in the next 25 minutes. Slide Prep-Clock forward to preview upcoming batches."));
        } else {
            for (ConsolidatedBatchDto b : dto.consolidatedBatches()) {
                VBox card = FxTheme.banner(
                        b.includesUnpaid() ? FxTheme.AMBER_SOFT : FxTheme.ACCENT_SOFT,
                        b.includesUnpaid() ? FxTheme.AMBER : FxTheme.ACCENT);
                HBox head = new HBox(8);
                head.setAlignment(Pos.CENTER_LEFT);
                Label dishTitle = FxTheme.h3(b.totalQuantity() + "x " + b.dishName());
                Label prepBadge = FxTheme.badge("Start Prep: " + b.earliestPrepStart().format(TIME_FMT), Color.WHITE, FxTheme.TEXT);
                head.getChildren().addAll(dishTitle, prepBadge);
                if (b.includesUnpaid()) {
                    head.getChildren().add(FxTheme.badge("INCLUDES PAY-ON-ARRIVAL (UNPAID)", FxTheme.AMBER, Color.WHITE));
                }
                Label cmd = FxTheme.body(b.voiceCommand());
                card.getChildren().addAll(head, cmd);
                batchesBox.getChildren().add(card);
            }
        }

        renderTaskList(duePriorityBox, dto.dueAndPriorityTasks(), "No active due tasks right now.", FxTheme.ACCENT_SOFT, FxTheme.ACCENT);
        renderTaskList(missedBox, dto.missedTasks(), "Zero missed prep windows!", FxTheme.PRIMARY_SOFT, FxTheme.PRIMARY);
        renderTaskList(upcomingBox, dto.upcomingTasks(), "No later tasks queued.", FxTheme.BLUE_SOFT, FxTheme.BLUE);

        alertsBox.getChildren().clear();
        if (dto.recentAlerts().isEmpty()) {
            alertsBox.getChildren().add(FxTheme.muted("No automatic alerts logged yet."));
        } else {
            for (String a : dto.recentAlerts()) {
                alertsBox.getChildren().add(FxTheme.muted("• " + a));
            }
        }

        // Auto-announce newly due batches once
        speakNewBatchesIfAny(dto);
    }

    private void renderTaskList(VBox container, java.util.List<KitchenTaskDto> tasks, String emptyMsg, Color bgCol, Color borderCol) {
        container.getChildren().clear();
        if (tasks.isEmpty()) {
            container.getChildren().add(FxTheme.muted(emptyMsg));
            return;
        }
        for (KitchenTaskDto t : tasks) {
            HBox row = FxTheme.hCard(10);
            row.setBackground(FxTheme.bg(bgCol, 8));
            row.setBorder(FxTheme.border(borderCol, 8, 1));
            row.setAlignment(Pos.CENTER_LEFT);

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label title = FxTheme.h3(t.orderNumber() + " • " + t.quantity() + "x " + t.dishName());
            String tbl = (t.tableNumber() != null && !t.tableNumber().isBlank()) ? ("Table " + t.tableNumber()) : "Pickup";
            Label meta = FxTheme.muted("Prep Start: " + t.prepStartTime().format(TIME_FMT)
                    + " | Serve: " + t.servingTime().format(TIME_FMT)
                    + " | " + tbl + " | " + (t.paid() ? "PAID" : "UNPAID - Pay on Arrival"));
            info.getChildren().addAll(title, meta);

            HBox btns = new HBox(6);
            if (!"IN_PROGRESS".equals(t.taskStatus())) {
                Button startBtn = FxTheme.outlineButton("Cooking");
                startBtn.setOnAction(e -> updateTaskStatus(t.id(), "IN_PROGRESS"));
                btns.getChildren().add(startBtn);
            }
            Button doneBtn = FxTheme.accentButton("Done");
            doneBtn.setOnAction(e -> updateTaskStatus(t.id(), "COMPLETED"));
            btns.getChildren().add(doneBtn);

            row.getChildren().addAll(info, btns);
            container.getChildren().add(row);
        }
    }

    private void updateTaskStatus(Long taskId, String status) {
        CompletableFuture.runAsync(() -> {
            try {
                api.updateKitchenTaskStatus(taskId, status);
                Platform.runLater(this::refreshData);
            } catch (ApiClientException ex) {
                Platform.runLater(() -> FxTheme.showError("Kitchen Update Error", ex.getMessage()));
            }
        });
    }

    private void speakNewBatchesIfAny(KitchenDashboardDto dto) {
        StringBuilder toSpeak = new StringBuilder();
        for (ConsolidatedBatchDto b : dto.consolidatedBatches()) {
            String sig = dto.restaurantId() + "::" + b.voiceCommand();
            if (!announcedBatchSignatures.contains(sig)) {
                announcedBatchSignatures.add(sig);
                if (!toSpeak.isEmpty()) toSpeak.append(" ");
                toSpeak.append(b.voiceCommand());
            }
        }
        if (!toSpeak.isEmpty()) {
            AudioNotifier.announceAsync(toSpeak.toString());
        }
    }

    private void speakCurrentDueBatches(boolean force) {
        if (restaurantId == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                KitchenDashboardDto dto = api.getKitchenDashboard(restaurantId, (int) simOffsetSlider.getValue());
                if (!dto.consolidatedBatches().isEmpty()) {
                    String msg = dto.consolidatedBatches().stream()
                            .map(ConsolidatedBatchDto::voiceCommand)
                            .reduce("", (a, b) -> a.isEmpty() ? b : a + " " + b);
                    AudioNotifier.announceAsync(msg);
                } else if (force) {
                    Platform.runLater(() -> FxTheme.showInfo("Kitchen Audio", "No due dishes in the current prep window."));
                }
            } catch (Exception ignored) {}
        });
    }
}
