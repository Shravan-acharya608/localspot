package com.foodspot.desktop.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Pure JavaFX design system (no external CSS, HTML, or JS files).
 */
public final class FxTheme {

    public static final Color BG = Color.web("#F8FAFC");
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_ALT = Color.web("#F1F5F9");
    public static final Color BORDER = Color.web("#E2E8F0");
    public static final Color PRIMARY = Color.web("#E23744");
    public static final Color PRIMARY_DARK = Color.web("#B91C1C");
    public static final Color PRIMARY_SOFT = Color.web("#FEF2F2");
    public static final Color ACCENT = Color.web("#16A34A");
    public static final Color ACCENT_DARK = Color.web("#15803D");
    public static final Color ACCENT_SOFT = Color.web("#DCFCE7");
    public static final Color AMBER = Color.web("#D97706");
    public static final Color AMBER_SOFT = Color.web("#FEF3C7");
    public static final Color BLUE = Color.web("#1D4ED8");
    public static final Color BLUE_SOFT = Color.web("#EFF6FF");
    public static final Color WA_GREEN = Color.web("#075E54");
    public static final Color WA_BUBBLE = Color.web("#DCF8C6");
    public static final Color WA_BG = Color.web("#ECE5DD");
    public static final Color DARK_HEADER = Color.web("#0F172A");
    public static final Color TEXT = Color.web("#0F172A");
    public static final Color MUTED = Color.web("#64748B");

    public static final Font FONT_HERO = Font.font("Segoe UI", FontWeight.BOLD, 24);
    public static final Font FONT_TITLE = Font.font("Segoe UI", FontWeight.BOLD, 19);
    public static final Font FONT_H2 = Font.font("Segoe UI", FontWeight.BOLD, 15);
    public static final Font FONT_H3 = Font.font("Segoe UI", FontWeight.BOLD, 13.5);
    public static final Font FONT_BODY = Font.font("Segoe UI", FontWeight.NORMAL, 13);
    public static final Font FONT_BOLD = Font.font("Segoe UI", FontWeight.BOLD, 13);
    public static final Font FONT_SMALL = Font.font("Segoe UI", FontWeight.NORMAL, 11.5);
    public static final Font FONT_MONO = Font.font("Consolas", FontWeight.NORMAL, 12);

    private FxTheme() {}

    public static Background bg(Color c, double radius) {
        return new Background(new BackgroundFill(c, new CornerRadii(radius), Insets.EMPTY));
    }

    public static Border border(Color c, double radius, double width) {
        return new Border(new BorderStroke(c, BorderStrokeStyle.SOLID, new CornerRadii(radius), new BorderWidths(width)));
    }

    public static VBox card(double padding) {
        VBox box = new VBox(10);
        box.setBackground(bg(SURFACE, 12));
        box.setBorder(border(BORDER, 12, 1));
        box.setPadding(new Insets(padding));
        DropShadow shadow = new DropShadow(10, 0, 2, Color.rgb(15, 23, 42, 0.06));
        box.setEffect(shadow);
        return box;
    }

    public static HBox hCard(double padding) {
        HBox box = new HBox(12);
        box.setBackground(bg(SURFACE, 12));
        box.setBorder(border(BORDER, 12, 1));
        box.setPadding(new Insets(padding));
        box.setEffect(new DropShadow(8, 0, 2, Color.rgb(15, 23, 42, 0.05)));
        return box;
    }

    public static VBox banner(Color bgColor, Color borderColor) {
        VBox box = new VBox(6);
        box.setBackground(bg(bgColor, 10));
        box.setBorder(new Border(new BorderStroke(
                borderColor, BorderStrokeStyle.SOLID, new CornerRadii(10), new BorderWidths(1, 1, 1, 4))));
        box.setPadding(new Insets(10, 14, 10, 14));
        return box;
    }

    public static Label h1(String text) {
        Label l = new Label(text);
        l.setFont(FONT_HERO);
        l.setTextFill(TEXT);
        return l;
    }

    public static Label title(String text) {
        Label l = new Label(text);
        l.setFont(FONT_TITLE);
        l.setTextFill(TEXT);
        return l;
    }

    public static Label h2(String text) {
        Label l = new Label(text);
        l.setFont(FONT_H2);
        l.setTextFill(TEXT);
        return l;
    }

    public static Label h3(String text) {
        Label l = new Label(text);
        l.setFont(FONT_H3);
        l.setTextFill(TEXT);
        return l;
    }

    public static Label muted(String text) {
        Label l = new Label(text);
        l.setFont(FONT_SMALL);
        l.setTextFill(MUTED);
        l.setWrapText(true);
        return l;
    }

    public static Label body(String text) {
        Label l = new Label(text);
        l.setFont(FONT_BODY);
        l.setTextFill(TEXT);
        l.setWrapText(true);
        return l;
    }

    public static Label badge(String text, Color bgColor, Color fgColor) {
        Label l = new Label(text);
        l.setFont(Font.font("Segoe UI", FontWeight.BOLD, 11));
        l.setTextFill(fgColor);
        l.setBackground(bg(bgColor, 20));
        l.setPadding(new Insets(3, 10, 3, 10));
        return l;
    }

    public static Button primaryButton(String text) {
        return styledButton(text, PRIMARY, PRIMARY_DARK, Color.WHITE, PRIMARY_DARK);
    }

    public static Button accentButton(String text) {
        return styledButton(text, ACCENT, ACCENT_DARK, Color.WHITE, ACCENT_DARK);
    }

    public static Button darkButton(String text) {
        return styledButton(text, DARK_HEADER, Color.web("#1E293B"), Color.WHITE, DARK_HEADER);
    }

    public static Button outlineButton(String text) {
        return styledButton(text, Color.WHITE, SURFACE_ALT, TEXT, BORDER);
    }

    public static Button styledButton(String text, Color normalBg, Color hoverBg, Color fg, Color borderColor) {
        Button b = new Button(text);
        b.setFont(FONT_BOLD);
        b.setTextFill(fg);
        b.setBackground(bg(normalBg, 8));
        b.setBorder(border(borderColor, 8, 1));
        b.setPadding(new Insets(8, 14, 8, 14));
        b.setCursor(Cursor.HAND);
        b.setOnMouseEntered(e -> b.setBackground(bg(hoverBg, 8)));
        b.setOnMouseExited(e -> b.setBackground(bg(normalBg, 8)));
        return b;
    }

    public static ScrollPane cleanScroll(Node content) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setBackground(bg(BG, 0));
        sp.setBorder(Border.EMPTY);
        return sp;
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static VBox kpiCard(String label, Label valueLabel, Color accent) {
        VBox box = new VBox(4);
        box.setBackground(bg(SURFACE, 10));
        box.setBorder(new Border(new BorderStroke(
                accent, BorderStrokeStyle.SOLID, new CornerRadii(10), new BorderWidths(1, 1, 1, 4))));
        box.setPadding(new Insets(12, 14, 12, 14));
        box.setAlignment(Pos.CENTER_LEFT);
        valueLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 22));
        valueLabel.setTextFill(accent);
        Label t = muted(label);
        box.getChildren().addAll(valueLabel, t);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }
}
