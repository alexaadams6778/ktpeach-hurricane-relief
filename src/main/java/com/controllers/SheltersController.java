package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Shelter;
import com.model.User;
import com.relief.App;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Controller for the shelter search and listing screen ({@code shelters.fxml}).
 * Allows residents to adjust their search location, filter open shelters,
 * and sort results by driving distance from their search location.
 */
public class SheltersController {
    @FXML private Label locationSubtitle, locationLabel, matchCountLabel, sortLabel, feedbackLabel, emptyResultsLabel;
    @FXML private Button profileButton;
    @FXML private ToggleButton petsFilter, medicalFilter, capacityFilter;
    @FXML private VBox shelterCards, locationEditor;
    @FXML private TextField addressField, cityField, stateField, zipField;
    private Task<Map<UUID, Double>> distanceTask;
    private boolean closing;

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
            addressField.setText(clean(location.getAddress()));
            cityField.setText(clean(location.getCity()));
            stateField.setText(clean(location.getState()));
            zipField.setText(clean(location.getZipCode()));
        }
        shelterCards.sceneProperty().addListener((observable, previous, current) -> {
            if (previous != null && current == null) {
                closing = true;
                if (distanceTask != null) {
                    distanceTask.cancel();
                }
            }
        });
        setEditorShown(location == null);
        refreshResults();
    }

    @FXML
    private void refreshResults() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        Location location = system.getShelterSearchLocation();
        String area = areaName(location);
        locationLabel.setText(location == null ? "Choose your location" : locationSummary(location));
        locationSubtitle.setText(location == null ? "Add a location to find shelter options."
                : "For residents in " + area);
        if (location == null) {
            cancelDistanceTask();
            sortLabel.setText("Closest first");
            renderMatches(system, location);
            return;
        }

        renderMatches(system, location);
        if (system.hasCachedShelterDistances()) {
            sortLabel.setText("Closest first");
            return;
        }

        sortLabel.setText("Finding closest…");
        showFeedback("");
        startDistanceLookup(system, location);
    }

    private void renderMatches(HurricaneReliefSystem system, Location location) {
        ArrayList<Shelter> matches = system.findSheltersForCurrentUser(
                petsFilter.isSelected(), medicalFilter.isSelected(),
                capacityFilter.isSelected() ? system.getShelterGroupSize() : 1);
        matchCountLabel.setText(matches.size() + (matches.size() == 1 ? " matching shelter" : " matching shelters"));
        shelterCards.getChildren().clear();
        for (int i = 0; i < matches.size(); i++) {
            shelterCards.getChildren().add(shelterCard(matches.get(i), i == 0));
        }
        emptyResultsLabel.setVisible(matches.isEmpty());
        emptyResultsLabel.setManaged(matches.isEmpty());
        emptyResultsLabel.setText(location == null
                ? "Enter a ZIP code or a city and state to search."
                : "No open shelters match these filters. Try changing your filters or search location.");
    }

    private void startDistanceLookup(HurricaneReliefSystem system, Location location) {
        cancelDistanceTask();
        Task<Map<UUID, Double>> task = new Task<>() {
            @Override
            protected Map<UUID, Double> call() throws Exception {
                return system.loadShelterDistancesForCurrentSearch();
            }
        };
        distanceTask = task;
        task.setOnSucceeded(event -> {
            if (closing || distanceTask != task) return;
            distanceTask = null;
            sortLabel.setText("Closest first");
            showFeedback("");
            renderMatches(system, location);
        });
        task.setOnFailed(event -> {
            if (closing || distanceTask != task) return;
            distanceTask = null;
            sortLabel.setText("Same ZIP/city first");
            Throwable error = task.getException();
            String message = error == null || error.getMessage() == null ? "" : error.getMessage();
            if (message.contains("MAP_API_KEY")) {
                showFeedback("Distances unavailable: MAP_API_KEY is not set in your launch environment.");
            } else if (message.contains("HTTP 429")) {
                showFeedback("Distances unavailable: map API limit reached. Wait a little and try again.");
            } else {
                showFeedback("Distances unavailable: check your internet connection or search location.");
            }
        });
        Thread thread = new Thread(task, "ktpeach-shelter-distances");
        thread.setDaemon(true);
        thread.start();
    }

    private void cancelDistanceTask() {
        Task<Map<UUID, Double>> previous = distanceTask;
        distanceTask = null;
        if (previous != null) {
            previous.cancel();
        }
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
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        HelpRequest request = system.getLatestRequestForCurrentUser();
        boolean selected = request != null && request.getSelectedShelter() != null
                && request.getSelectedShelter().getShelterID().equals(shelter.getShelterID());
        if (selected || first) {
            Label badge = label(selected ? "Selected" : "Suggested", "shelter-small-badge");
            badge.setMaxWidth(Region.USE_PREF_SIZE);
            content.getChildren().add(badge);
        }
        content.getChildren().add(label(shelter.getName(), "shelter-result-name"));
        Double distanceMiles = system.getCachedShelterDistanceMiles(shelter);
        String distanceText = distanceMiles != null && Double.isFinite(distanceMiles) && distanceMiles >= 0
                ? String.format(Locale.US, "%.1f mi", distanceMiles)
                : "";
        String areaText = areaName(shelter.getLocation()) + " · Open";
        content.getChildren().add(label(distanceText.isEmpty() ? areaText : distanceText + " · " + areaText,
                "shelter-result-area"));
        int spaces = shelter.getAvailableSpaces();
        content.getChildren().add(label(spaces + (spaces == 1 ? " space available" : " spaces available"), "shelter-result-capacity"));
        content.getChildren().add(label((shelter.getAllowsPets() ? "Pets allowed" : "No pets") + " · "
                + (shelter.hasMedicalStaff() ? "Medical staff" : "No medical staff listed"), "shelter-result-features"));
        content.getChildren().add(label("View shelter details →", "shelter-result-link"));
        card.setGraphic(content);
        card.setAccessibleText(shelter.getName()
                + (distanceText.isEmpty() ? "" : ", " + distanceText + " away")
                + ". " + spaces + " spaces available. View shelter details.");
        card.setOnAction(event -> {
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
            HurricaneReliefSystem.getInstance().setShelterSearchLocation(new Location(
                    addressField.getText().trim(),
                    cityField.getText().trim(),
                    stateField.getText().trim().toUpperCase(Locale.ROOT),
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

    private String locationSummary(Location location) {
        if (location == null) return "Choose your location";
        String address = clean(location.getAddress());
        String area = areaName(location);
        if (address.isEmpty()) return area;
        return "Location not listed".equals(area) ? address : address + ", " + area;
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
