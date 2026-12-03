package com.relief;

import com.model.HurricaneReliefSystem;
import com.model.User;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/**
 * Installs the shared account avatar menu and five-slot bottom navigation bar
 * across logged-in {@link BorderPane} views.
 *
 * @author Nick Juneau
 */
final class GlobalNavigation {
    private static final String MAP_ICON = "M 3 5 L 9 2 L 15 5 L 21 2 L 21 19 L 15 22 L 9 19 L 3 22 Z M 9 2 L 9 19 M 15 5 L 15 22";
    private static final String MAP_ACCESSIBLE_TEXT = "Map to your selected or suggested shelter";

    private enum Item {
        HOME("Home", "M 2 10 L 12 2 L 22 10 M 5 8 V 22 H 10 V 14 H 14 V 22 H 19 V 8"),
        REQUESTS("Requests", "M 6 2 H 16 L 20 6 V 22 H 6 Z M 9 9 H 17 M 9 13 H 17 M 9 17 H 15"),
        SHELTERS("Shelters", "M 2 10 L 12 2 L 22 10 M 5 8 V 22 H 10 V 14 H 14 V 22 H 19 V 8"),
        PROFILE("Profile", "M 16 6 A 4 4 0 1 1 8 6 A 4 4 0 1 1 16 6 M 4 22 V 19 C 4 13 20 13 20 19 V 22");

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
        // Keep existing FXML bottom bars (and fx:id references) while ensuring the 5-slot Map layout.
        if (footer instanceof HBox && footer.getStyleClass().contains("bottom-nav")) {
            bar = (HBox) footer;
        } else {
            bar = new HBox(8);
            bar.getStyleClass().add("bottom-nav");
            screen.setBottom(footer == null ? bar : new VBox(footer, bar));
        }
        bar.setAlignment(Pos.CENTER);
        bar.setFillHeight(false);
        if (!bar.getStyleClass().contains("map-bottom-nav")) {
            bar.getStyleClass().add("map-bottom-nav");
        }

        List<Node> ordered = new ArrayList<>(5);
        for (Item item : Item.values()) {
            if (item == Item.SHELTERS) {
                ordered.add(configureMapButton(bar, page, screen));
            }
            Button button = bar.getChildren().stream()
                    .filter(Button.class::isInstance)
                    .map(Button.class::cast)
                    .filter(candidate -> item.label.equals(candidate.getAccessibleText()))
                    .findFirst().orElse(null);
            if (button == null) {
                button = createButton(item);
            }
            button.getStyleClass().remove("nav-selected");
            if (item == section(page)) {
                button.getStyleClass().add("nav-selected");
            }
            // Existing same-screen refresh actions keep their current behavior.
            if (!page.equals(destination(item)) || button.getOnAction() == null) {
                button.setOnAction(event -> navigate(item, page, screen));
            }
            ordered.add(button);
        }
        if (!bar.getChildren().equals(ordered)) {
            bar.getChildren().setAll(ordered);
        }
    }

    private static Button configureMapButton(HBox bar, String page, BorderPane screen) {
        Button mapButton = bar.getChildren().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(candidate -> candidate.getStyleClass().contains("map-nav-button"))
                .findFirst().orElse(null);
        if (mapButton == null) {
            mapButton = createMapButton();
        }
        mapButton.getStyleClass().remove("map-nav-selected");
        if ("map".equals(page)) {
            mapButton.getStyleClass().add("map-nav-selected");
        }
        if (!"map".equals(page) || mapButton.getOnAction() == null) {
            mapButton.setOnAction(event -> openMap(page, screen));
        }
        return mapButton;
    }

    private static Button createMapButton() {
        SVGPath icon = new SVGPath();
        icon.setContent(MAP_ICON);
        icon.getStyleClass().add("map-nav-icon");
        Label label = new Label("Map");
        label.getStyleClass().add("map-nav-label");
        VBox graphic = new VBox(2, icon, label);
        graphic.setAlignment(Pos.CENTER);
        Button button = new Button();
        button.setGraphic(graphic);
        button.setAccessibleText(MAP_ACCESSIBLE_TEXT);
        button.getStyleClass().add("map-nav-button");
        button.setMinSize(64, 64);
        button.setPrefSize(64, 64);
        button.setMaxSize(64, 64);
        return button;
    }

    private static Button createButton(Item item) {
        SVGPath icon = new SVGPath();
        icon.setContent(item.icon);
        icon.getStyleClass().add("icon");
        Label label = new Label(item.label);
        label.getStyleClass().add("nav-label");
        VBox graphic = new VBox(5, icon, label);
        graphic.setAlignment(Pos.CENTER);
        Button button = new Button();
        button.setGraphic(graphic);
        button.setAccessibleText(item.label);
        button.getStyleClass().add("nav-button");
        button.setMinSize(0, 44);
        button.setPrefSize(0, 44);
        button.setMaxSize(Double.MAX_VALUE, 44);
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
            screen.requestFocus();
            return;
        }
        if (target.equals(currentPage)) {
            if (item != section(currentPage)) {
                showMessage(Alert.AlertType.INFORMATION, item.label, item.label + " is not available yet.", screen);
                screen.requestFocus();
            }
            return;
        }
        try {
            App.setRoot(target);
        } catch (IOException e) {
            showMessage(Alert.AlertType.ERROR, item.label, "Could not open " + item.label + ".", screen);
        }
    }

    private static void openMap(String currentPage, BorderPane screen) {
        try {
            App.openMap(null, currentPage);
        } catch (IOException e) {
            showMessage(Alert.AlertType.ERROR, "Map", "Could not open the map.", screen);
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
