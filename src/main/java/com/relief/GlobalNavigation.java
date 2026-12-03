package com.relief;

import com.model.HurricaneReliefSystem;
import com.model.User;
import java.io.IOException;
import java.util.Locale;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

final class GlobalNavigation {
    private enum Item {
        HOME("Home", "M 1 7 L 8 1 L 15 7 M 3 5 V 15 H 6 V 9 H 10 V 15 H 13 V 5"),
        REQUESTS("Requests", "M 3 1 H 10 L 13 4 V 15 H 3 Z M 5 6 H 11 M 5 9 H 11 M 5 12 H 9"),
        SHELTERS("Shelters", "M 1 7 L 8 1 L 15 7 M 3 5 V 15 H 6 V 9 H 10 V 15 H 13 V 5"),
        PROFILE("Profile", "M 11 4 A 3 3 0 1 1 5 4 A 3 3 0 1 1 11 4 M 2 15 V 13 C 2 8 14 8 14 13 V 15");

        final String label;
        final String icon;

        Item(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    private GlobalNavigation() {
    }

    static void install(String page, BorderPane screen, boolean showDashboardRequests) {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        if (user == null || "login".equals(page) || "signup".equals(page)) {
            return;
        }

        addAvatar(page, screen, user);
        Item selected = showDashboardRequests ? Item.REQUESTS : section(page);
        Node footer = screen.getBottom();
        HBox bar;
        Button mapButton = null;
        EventHandler<ActionEvent> reselectAction = null;
        if (footer instanceof HBox && footer.getStyleClass().contains("bottom-nav")) {
            bar = (HBox) footer;
            if (selected != null) {
                reselectAction = bar.getChildren().stream()
                        .filter(Button.class::isInstance)
                        .map(Button.class::cast)
                        .filter(button -> selected.label.equals(button.getAccessibleText()))
                        .findFirst().map(Button::getOnAction).orElse(null);
            }
            mapButton = (Button) bar.lookup(".map-nav-button");
            bar.getChildren().clear();
        } else {
            bar = new HBox();
            bar.getStyleClass().add("bottom-nav");
            screen.setBottom(null);
            screen.setBottom(footer == null ? bar : new VBox(footer, bar));
        }

        bar.setFillHeight(false);
        for (Item item : Item.values()) {
            if (item == Item.SHELTERS && mapButton != null) {
                mapButton.setGraphic(createGraphic("Map",
                        "M 1 3 L 6 1 L 10 3 L 15 1 V 13 L 10 15 L 6 13 L 1 15 Z M 6 1 V 13 M 10 3 V 15"));
                if ("map".equals(page)) {
                    mapButton.getStyleClass().add("map-nav-selected");
                }
                bar.getChildren().add(mapButton);
            }
            Button button = createButton(item);
            if (item == selected) {
                button.getStyleClass().add("nav-selected");
            }
            button.setOnAction(item == selected && reselectAction != null
                    ? reselectAction : event -> navigate(item, page, selected, screen));
            bar.getChildren().add(button);
        }
        if (showDashboardRequests) {
            Platform.runLater(() -> scrollToDashboardRequests(screen));
        }
    }

    private static void scrollToDashboardRequests(BorderPane screen) {
        if (screen.getScene() == null || !(screen.getCenter() instanceof ScrollPane)) {
            return;
        }
        ScrollPane scroll = (ScrollPane) screen.getCenter();
        Node requestSection = scroll.getContent().lookup("#dashboard-requests");
        if (requestSection == null) {
            return;
        }
        screen.applyCss();
        screen.layout();
        Node content = scroll.getContent();
        double distance = content.getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight();
        if (distance > 0) {
            double sectionY = content.sceneToLocal(requestSection.localToScene(requestSection.getBoundsInLocal())).getMinY();
            scroll.setVvalue(Math.min(1, sectionY / distance));
        }
    }

    private static Button createButton(Item item) {
        Button button = new Button();
        button.setGraphic(createGraphic(item.label, item.icon));
        button.setAccessibleText(item.label);
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(button, Priority.ALWAYS);
        return button;
    }

    private static VBox createGraphic(String text, String path) {
        SVGPath icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add("nav-icon");
        StackPane iconSlot = new StackPane(icon);
        iconSlot.getStyleClass().add("nav-icon-slot");
        Label label = new Label(text);
        label.getStyleClass().add("nav-label");
        VBox graphic = new VBox(iconSlot, label);
        graphic.getStyleClass().add("nav-graphic");
        return graphic;
    }

    private static void addAvatar(String page, BorderPane screen, User user) {
        Node header = screen.getTop();
        if (header == null) {
            return;
        }
        Button avatar;
        Node existing = header.lookup(".avatar");
        if (existing instanceof Button) {
            avatar = (Button) existing;
        } else {
            // The first row in each completed screen header holds its branding or title.
            Node firstRow = header instanceof VBox && !((VBox) header).getChildren().isEmpty()
                    ? ((VBox) header).getChildren().get(0) : header;
            if (!(firstRow instanceof HBox)) {
                return;
            }
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            avatar = new Button();
            avatar.getStyleClass().add("avatar");
            ((HBox) firstRow).getChildren().addAll(spacer, avatar);
        }
        Label identity = new Label();
        CustomMenuItem account = new CustomMenuItem(identity);
        account.setDisable(true);
        account.getStyleClass().add("account-menu-identity");

        ContextMenu menu = new ContextMenu(account, new SeparatorMenuItem());
        menu.getStyleClass().add("account-menu");
        menu.getScene().getRoot().getStylesheets().add(App.class.getResource("styles.css").toExternalForm());
        if (App.hasView("profile")) {
            addAccountAction(menu, "View Profile", () -> navigate(Item.PROFILE, page, section(page), screen));
        }
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        addAccountAction(menu, "Switch account", () -> returnToLogin(system::switchAccount, screen));
        addAccountAction(menu, "Log out", () -> returnToLogin(system::logout, screen));

        updateAccountIdentity(avatar, identity, user);
        menu.setOnShowing(event -> updateAccountIdentity(avatar, identity, user));
        avatar.setContextMenu(menu);
        avatar.setOnAction(event -> {
            if (menu.isShowing()) {
                menu.hide();
            } else {
                menu.show(avatar, Side.BOTTOM, 0, 6);
            }
        });
    }

    private static void updateAccountIdentity(Button avatar, Label identity, User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName().strip();
        String last = user.getLastName() == null ? "" : user.getLastName().strip();
        String name = (first + " " + last).strip();
        String username = user.getUsername() == null ? "" : user.getUsername().strip();
        String displayName = name.isEmpty() ? (username.isEmpty() ? "Signed-in account" : "@" + username) : name;
        identity.setText(displayName);
        String initials = initial(first) + initial(last);
        avatar.setText(initials.isEmpty() ? "?" : initials.toUpperCase(Locale.ROOT));
        avatar.setAccessibleText("Open account menu for " + displayName);
    }

    private static void addAccountAction(ContextMenu menu, String label, Runnable action) {
        MenuItem item = new MenuItem(label);
        item.setOnAction(event -> {
            menu.hide();
            action.run();
        });
        menu.getItems().add(item);
    }

    private static void returnToLogin(Runnable endSession, BorderPane screen) {
        try {
            App.returnToLogin(endSession);
        } catch (IOException e) {
            showMessage(Alert.AlertType.ERROR, "Account", "Could not open the login screen. Please try again.", screen);
        }
    }

    private static String initial(String name) {
        return name.isEmpty() ? "" : name.substring(0, name.offsetByCodePoints(0, 1));
    }

    private static Item section(String page) {
        switch (page) {
            case "home":
            case "volunteer-home":
            case "admin-home":
                return Item.HOME;
            case "requests":
            case "volunteer-requests":
            case "volunteer-request-details":
            case "volunteer-assignment":
            case "admin-requests":
            case "createRequest":
            case "request-status":
            case "edit-request":
                return Item.REQUESTS;
            case "shelters":
            case "shelter-details":
                return Item.SHELTERS;
            case "profile":
                return Item.PROFILE;
            default:
                return null;
        }
    }

    private static String destination(Item item) {
        switch (item) {
            case HOME:
                return App.getHomePage();
            case REQUESTS:
                String home = App.getHomePage();
                if ("home".equals(home)) {
                    return "requests";
                }
                if ("volunteer-home".equals(home)) {
                    if (App.hasView("volunteer-requests")) {
                        return "volunteer-requests";
                    }
                    if (HurricaneReliefSystem.getInstance().getActiveAssignmentForCurrentVolunteer() != null
                            && App.hasView("volunteer-assignment")) {
                        return "volunteer-assignment";
                    }
                    return home;
                }
                String roleRequests = "admin-requests";
                return App.hasView(roleRequests) ? roleRequests : home;
            case SHELTERS:
                return "shelters";
            case PROFILE:
                return "profile";
            default:
                throw new IllegalArgumentException("Unknown navigation item " + item);
        }
    }

    private static void navigate(Item item, String currentPage, Item selected, BorderPane screen) {
        String target = destination(item);
        if (!App.hasView(target)) {
            showMessage(Alert.AlertType.INFORMATION, item.label, item.label + " is not available yet.", screen);
            return;
        }
        if (target.equals(currentPage) && item == selected) {
            return;
        }
        try {
            // Volunteer and manager dashboards already contain their request lists.
            boolean showDashboardRequests = item == Item.REQUESTS && target.equals(App.getHomePage());
            App.setRoot(target, showDashboardRequests);
        } catch (IOException e) {
            showMessage(Alert.AlertType.ERROR, item.label, "Could not open " + item.label + ".", screen);
        }
    }

    private static void showMessage(Alert.AlertType type, String title, String message, BorderPane screen) {
        Alert alert = new Alert(type, message);
        alert.initOwner(screen.getScene().getWindow());
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
