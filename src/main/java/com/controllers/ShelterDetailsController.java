package com.controllers;

import static com.controllers.DetailsTextExporter.field;

import java.io.IOException;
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

/**
 * Controller for the shelter details screen ({@code shelter-details.fxml}).
 * Displays shelter availability, distance from the search location when available,
 * resources, and selection or direction actions.
 */
public class ShelterDetailsController {
    @FXML private Label openStatusLabel, shelterNameLabel, addressLabel, distanceLabel, capacityLabel, groupLabel;
    @FXML private Label petPolicyLabel, medicalStaffLabel, resourcesLabel, feedbackLabel;
    @FXML private Label availabilityNote;
    @FXML private Button profileButton, directionsButton, selectButton, exportButton;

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
            exportButton.setDisable(true);
            showFeedback("Choose a shelter from the list first.");
            return;
        }
        openStatusLabel.setText(!shelter.isOpen() ? "Closed to arrivals"
                : shelter.getAvailableSpaces() <= 0 ? "Currently full" : "Open for arrivals");
        shelterNameLabel.setText(shelter.getName());
        addressLabel.setText(address(shelter.getLocation()));
        Double distanceMiles = system.getCachedShelterDistanceMiles(shelter);
        if (distanceMiles != null && Double.isFinite(distanceMiles) && distanceMiles >= 0) {
            distanceLabel.setText(String.format(Locale.US, "%.1f mi driving from your search location", distanceMiles));
            distanceLabel.setVisible(true);
            distanceLabel.setManaged(true);
        } else {
            distanceLabel.setText("");
            distanceLabel.setVisible(false);
            distanceLabel.setManaged(false);
        }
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

    @FXML
    private void exportConfirmation() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        Shelter shelter = system.getCurrentShelter();
        if (shelter == null || system.getCurrentUser() == null) return;

        HelpRequest request = system.getLatestRequestForCurrentUser();
        Shelter selected = request == null ? null : request.getSelectedShelter();
        boolean selectedForRequest = selected != null && selected.getShelterID().equals(shelter.getShelterID());
        DetailsTextExporter.save(exportButton.getScene().getWindow(), "Shelter confirmation", "shelter-confirmation.txt",
                field("Shelter", shelterNameLabel.getText()),
                field("Address", addressLabel.getText()),
                field("Distance", distanceLabel.getText()),
                field("Status", openStatusLabel.getText()),
                field("Selection", selectedForRequest
                        ? "Selected for request #" + RequestDisplayController.id(request)
                        : "Shelter has not been selected for your current request."),
                field("Spaces available", capacityLabel.getText()),
                field("Group capacity", groupLabel.getText()),
                field("Pet policy", petPolicyLabel.getText()),
                field("Medical staff", medicalStaffLabel.getText()),
                field("Available resources", resourcesLabel.getText()),
                field("Availability note", availabilityNote.getText()));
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
        Shelter shelter = HurricaneReliefSystem.getInstance().getCurrentShelter();
        if (shelter == null) return;
        try {
            App.openMap(shelter, "shelter-details");
        } catch (IOException e) {
            showFeedback("The map screen could not be opened.");
        }
    }

    @FXML private void showMap() throws IOException { App.openMap(null, "shelter-details"); }

    @FXML private void showShelters() throws IOException { App.setRoot("shelters"); }
    @FXML private void showHome() throws IOException { App.setRoot(App.getHomePage()); }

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
    @FXML private void showRequests() throws IOException { App.setRoot("requests"); }
}
