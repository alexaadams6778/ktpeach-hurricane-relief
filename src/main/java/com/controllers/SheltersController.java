package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Shelter;
import com.model.User;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class SheltersController {
    @FXML private Label locationSubtitle, locationLabel, matchCountLabel, feedbackLabel, emptyResultsLabel;
    @FXML private Button profileButton;
    @FXML private ToggleButton petsFilter, medicalFilter, capacityFilter;
    @FXML private VBox shelterCards, locationEditor;
    @FXML private TextField cityField, stateField, zipField;

    @FXML
    private void initialize() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        String initials = "?";
        if (user != null) {
            String first = user.getFirstName().trim();
            String last = user.getLastName().trim();
            initials = (first.isEmpty() ? "" : first.substring(0, 1))
                    + (last.isEmpty() ? "" : last.substring(0, 1));
        }
        profileButton.setText(initials.isEmpty() ? "?" : initials.toUpperCase(Locale.ROOT));
        petsFilter.setSelected(system.needsPetFriendlyShelter());
        medicalFilter.setSelected(system.needsMedicalShelter());
        capacityFilter.setSelected(true);
        capacityFilter.setText("Capacity: " + system.getShelterGroupSize() + "+");
        Location location = system.getShelterSearchLocation();
        if (location != null) {
            cityField.setText(clean(location.getCity()));
            stateField.setText(clean(location.getState()));
            zipField.setText(clean(location.getZipCode()));
        }
        setEditorShown(location == null);
        refreshResults();
    }

    @FXML
    private void refreshResults() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        Location location = system.getShelterSearchLocation();
        String area = areaName(location);
        locationLabel.setText(location == null ? "Choose your location" : area);
        locationSubtitle.setText(location == null ? "Add a location to find shelter options."
                : "For residents in " + area);
        ArrayList<Shelter> matches = system.findSheltersForCurrentUser(
                petsFilter.isSelected(), medicalFilter.isSelected(),
                capacityFilter.isSelected() ? system.getShelterGroupSize() : 1);
        matchCountLabel.setText(matches.size() + (matches.size() == 1 ? " matching shelter" : " matching shelters"));
        shelterCards.getChildren().clear();
        for (int i = 0; i < matches.size(); i++) shelterCards.getChildren().add(shelterCard(matches.get(i), i == 0));
        emptyResultsLabel.setVisible(matches.isEmpty());
        emptyResultsLabel.setManaged(matches.isEmpty());
        emptyResultsLabel.setText(location == null
                ? "Enter a ZIP code or a city and state to search."
                : "No open shelters match this area and these filters. Try changing your location or filters.");
    }

    private Button shelterCard(Shelter shelter, boolean first) {
        Button card = new Button();
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMinWidth(0);
        card.setMinHeight(Region.USE_PREF_SIZE);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("shelter-result-card");
        VBox content = new VBox(9);
        content.prefWidthProperty().bind(card.widthProperty().subtract(30));
        HelpRequest request = HurricaneReliefSystem.getInstance().getLatestRequestForCurrentUser();
        boolean selected = request != null && request.getSelectedShelter() != null
                && request.getSelectedShelter().getShelterID().equals(shelter.getShelterID());
        if (selected || first) {
            Label badge = label(selected ? "Selected" : "Suggested", "shelter-small-badge");
            badge.setMaxWidth(Region.USE_PREF_SIZE);
            content.getChildren().add(badge);
        }
        content.getChildren().add(label(shelter.getName(), "shelter-result-name"));
        content.getChildren().add(label(areaName(shelter.getLocation()) + " · Open", "shelter-result-area"));
        int spaces = shelter.getAvailableSpaces();
        content.getChildren().add(label(spaces + (spaces == 1 ? " space available" : " spaces available"), "shelter-result-capacity"));
        content.getChildren().add(label((shelter.getAllowsPets() ? "Pets allowed" : "No pets") + " · "
                + (shelter.hasMedicalStaff() ? "Medical staff" : "No medical staff listed"), "shelter-result-features"));
        content.getChildren().add(label("View shelter details →", "shelter-result-link"));
        card.setGraphic(content);
        card.setAccessibleText(shelter.getName() + ". " + spaces + " spaces available. View shelter details.");
        card.setOnAction(event -> {
            HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
            if (!system.viewShelter(shelter)) {
                showFeedback("This shelter is no longer available in the list.");
                refreshResults();
                return;
            }
            try {
                App.setRoot("shelter-details");
            } catch (IOException e) {
                showFeedback("The shelter details screen could not be opened.");
            }
        });
        return card;
    }

    private Label label(String text, String styleClass) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinWidth(0);
        label.getStyleClass().add(styleClass);
        return label;
    }

    @FXML private void changeLocation() { setEditorShown(!locationEditor.isVisible()); }

    @FXML
    private void applyLocation() {
        try {
            HurricaneReliefSystem.getInstance().setShelterSearchLocation(new Location("",
                    cityField.getText().trim(), stateField.getText().trim().toUpperCase(Locale.ROOT),
                    zipField.getText().trim()));
            showFeedback("");
            setEditorShown(false);
            refreshResults();
        } catch (IllegalArgumentException e) {
            showFeedback(e.getMessage());
        }
    }

    @FXML private void showMap() throws IOException { App.openMap(null, "shelters"); }

    @FXML private void showHome() throws IOException { App.setRoot(App.getHomePage()); }

    private void setEditorShown(boolean shown) {
        locationEditor.setVisible(shown);
        locationEditor.setManaged(shown);
    }

    private String areaName(Location location) {
        if (location == null) return "Location not listed";
        String city = clean(location.getCity());
        String state = clean(location.getState());
        if (!city.isEmpty() && !state.isEmpty()) return city + ", " + state;
        if (!city.isEmpty()) return city;
        if (!state.isEmpty()) return state;
        return clean(location.getZipCode()).isEmpty() ? "Location not listed" : "ZIP " + clean(location.getZipCode());
    }

    private String clean(String text) { return text == null ? "" : text.trim(); }

    private void showFeedback(String text) {
        feedbackLabel.setText(text);
        feedbackLabel.setVisible(!text.isEmpty());
        feedbackLabel.setManaged(!text.isEmpty());
    }
    @FXML private void showRequests() throws IOException { App.setRoot("requests"); }
}
