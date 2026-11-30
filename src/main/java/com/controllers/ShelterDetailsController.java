package com.controllers;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Resource;
import com.model.Shelter;
import com.model.User;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

public class ShelterDetailsController {
    @FXML private Label openStatusLabel, shelterNameLabel, addressLabel, capacityLabel, groupLabel;
    @FXML private Label petPolicyLabel, medicalStaffLabel, resourcesLabel, feedbackLabel;
    @FXML private Button profileButton, directionsButton, selectButton;

    @FXML
    private void initialize() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        if (user != null) {
            String first = user.getFirstName().trim();
            String last = user.getLastName().trim();
            String initials = (first.isEmpty() ? "" : first.substring(0, 1))
                    + (last.isEmpty() ? "" : last.substring(0, 1));
            profileButton.setText(initials.isEmpty() ? "?" : initials.toUpperCase(Locale.ROOT));
        }
        Shelter shelter = system.getCurrentShelter();
        if (shelter == null || user == null) {
            directionsButton.setDisable(true);
            selectButton.setDisable(true);
            showFeedback("Choose a shelter from the list first.");
            return;
        }
        openStatusLabel.setText(!shelter.isOpen() ? "Closed to arrivals"
                : shelter.getAvailableSpaces() <= 0 ? "Currently full" : "Open for arrivals");
        shelterNameLabel.setText(shelter.getName());
        addressLabel.setText(address(shelter.getLocation()));
        capacityLabel.setText(String.valueOf(Math.max(0, shelter.getAvailableSpaces())));
        int group = system.getShelterGroupSize();
        groupLabel.setText((shelter.getAvailableSpaces() >= group ? "Capacity for your group of "
                : "Not enough space for your group of ") + group);
        petPolicyLabel.setText(shelter.getAllowsPets() ? "Pets allowed." : "Pets are not allowed at this shelter.");
        medicalStaffLabel.setText(shelter.hasMedicalStaff()
                ? "Medical staff listed at this shelter." : "No medical staff listed at this shelter.");
        StringBuilder resources = new StringBuilder();
        for (Resource resource : shelter.getAvailableResources()) {
            if (resources.length() > 0) resources.append("\n");
            resources.append(resource.getName()).append(" — ").append(resource.getQuantity());
            if (resource.getUnit() != null && !resource.getUnit().isBlank()) resources.append(" ").append(resource.getUnit());
        }
        resourcesLabel.setText(resources.length() == 0 ? "No resources listed." : resources.toString());
        directionsButton.setDisable(shelter.getLocation() == null || address(shelter.getLocation()).isEmpty());
        updateSelection();
    }

    private void updateSelection() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        String problem = system.getShelterSelectionProblem();
        selectButton.setDisable(problem != null);
        selectButton.setText("Select shelter →");
        if (problem != null) {
            showFeedback(problem);
            return;
        }
        HelpRequest request = system.getLatestRequestForCurrentUser();
        if (request.getSelectedShelter() != null && request.getSelectedShelter().getShelterID()
                .equals(system.getCurrentShelter().getShelterID())) {
            selectButton.setText("Selected");
            selectButton.setDisable(true);
            showFeedback("Selected for your request. This does not reserve a space.");
        } else {
            showFeedback("");
        }
    }

    @FXML
    private void selectShelter() {
        try {
            HurricaneReliefSystem.getInstance().selectShelterForLatestRequest();
            updateSelection();
        } catch (IllegalArgumentException e) {
            showFeedback(e.getMessage());
            selectButton.setDisable(true);
        } catch (IOException e) {
            showFeedback("Your selection could not be saved. Please try again.");
        }
    }

    @FXML
    private void getDirections() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        Shelter shelter = system.getCurrentShelter();
        if (shelter == null || shelter.getLocation() == null) return;
        String destination = address(shelter.getLocation());
        if (destination.isEmpty()) return;
        String url = "https://www.google.com/maps/dir/?api=1&destination="
                + URLEncoder.encode(destination, StandardCharsets.UTF_8);
        Location origin = system.getShelterSearchLocation();
        if (origin != null && !address(origin).isEmpty()) {
            url += "&origin=" + URLEncoder.encode(address(origin), StandardCharsets.UTF_8);
        }
        try {
            App.openWebPage(url);
        } catch (RuntimeException e) {
            showFeedback("Directions could not be opened in your browser.");
        }
    }

    @FXML private void showShelters() throws IOException { App.setRoot("shelters"); }
    @FXML private void showHome() throws IOException { App.setRoot("home"); }

    private String address(Location location) {
        if (location == null) return "";
        String result = "";
        for (String part : new String[]{location.getAddress(), location.getCity(), location.getState(), location.getZipCode()}) {
            if (part != null && !part.isBlank()) result += (result.isEmpty() ? "" : ", ") + part.trim();
        }
        return result;
    }

    private void showFeedback(String text) {
        feedbackLabel.setText(text);
        feedbackLabel.setVisible(!text.isEmpty());
        feedbackLabel.setManaged(!text.isEmpty());
    }
}
