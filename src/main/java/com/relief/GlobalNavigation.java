package com.relief;

import com.model.HurricaneReliefSystem;
import com.model.User;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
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

    static void install(String page, BorderPane screen) {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        if (user == null || "login".equals(page) || "signup".equals(page)) {
            return;
        }

        addAvatar(page, screen, user);
        Node footer = screen.getBottom();
        HBox bar;
        Map<Item, EventHandler<ActionEvent>> reselectActions = new EnumMap<>(Item.class);
        if (footer instanceof HBox && footer.getStyleClass().contains("bottom-nav")) {
            bar = (HBox) footer;
            HBox accessories = new HBox();
            for (Node child : bar.getChildren()) {
                for (Item item : Item.values()) {
                    if (child instanceof Button && item.label.equals(child.getAccessibleText())
                            && page.equals(destination(item))) {
                        reselectActions.put(item, ((Button) child).getOnAction());
                    }
                }
            }
            bar.getChildren().removeIf(child -> !child.getStyleClass().contains("map-nav-button"));
            if (!bar.getChildren().isEmpty()) {
                accessories.getChildren().setAll(bar.getChildren());
                accessories.getStyleClass().add("navigation-accessories");
                screen.setBottom(null);
                screen.setBottom(new VBox(accessories, bar));
            }
            bar.getStyleClass().remove("map-bottom-nav");
        } else {
            bar = new HBox();
            bar.getStyleClass().add("bottom-nav");
            screen.setBottom(null);
            screen.setBottom(footer == null ? bar : new VBox(footer, bar));
        }

        Item selected = section(page);
        for (Item item : Item.values()) {
            Button button = createButton(item);
            if (item == selected) {
                button.getStyleClass().add("nav-selected");
            }
            EventHandler<ActionEvent> reselect = reselectActions.get(item);
            button.setOnAction(reselect == null ? event -> navigate(item, page, screen) : reselect);
            bar.getChildren().add(button);
        }
    }

    private static Button createButton(Item item) {
        SVGPath icon = new SVGPath();
        icon.setContent(item.icon);
        icon.getStyleClass().add("nav-icon");
        StackPane iconSlot = new StackPane(icon);
        iconSlot.getStyleClass().add("nav-icon-slot");
        Label label = new Label(item.label);
        label.getStyleClass().add("nav-label");
        VBox graphic = new VBox(iconSlot, label);
        graphic.getStyleClass().add("nav-graphic");
        Button button = new Button();
        button.setGraphic(graphic);
        button.setAccessibleText(item.label);
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(button, Priority.ALWAYS);
        return button;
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
            addAccountAction(menu, "View Profile", () -> navigate(Item.PROFILE, page, screen));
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
            case "map":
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

    private static void navigate(Item item, String currentPage, BorderPane screen) {
        String target = destination(item);
        if (!App.hasView(target)) {
            showMessage(Alert.AlertType.INFORMATION, item.label, item.label + " is not available yet.", screen);
            return;
        }
        if (target.equals(currentPage)) {
            return;
        }
        try {
            App.setRoot(target);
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
