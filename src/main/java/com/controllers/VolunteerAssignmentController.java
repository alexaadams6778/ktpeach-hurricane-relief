package com.controllers;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Shelter;
import com.model.Status;
import com.model.Urgency;
import com.model.User;
import com.model.Volunteer;
import com.relief.App;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Controller for the volunteer assignment screen ({@code volunteer-assignment.fxml}).
 * Displays the signed-in volunteer's active assignment status banner, vehicle and
 * driver summary, pickup-to-shelter route card, trip export action, and status
 * progression control.
 *
 * @author Nick Juneau
 */
public class VolunteerAssignmentController {

    @FXML private Button profileButton;
    @FXML private Button exportButton;
    @FXML private Button updateStatusButton;
    @FXML private Label volunteerNameLabel;
    @FXML private Label feedbackLabel;
    @FXML private Label statusTitleLabel;
    @FXML private Label statusBannerLabel;
    @FXML private Label familyTitleLabel;
    @FXML private Label summaryMetaLabel;
    @FXML private Label vehicleLabel;
    @FXML private Label driverLabel;
    @FXML private Label pickupTitleLabel;
    @FXML private Label pickupAddressLabel;
    @FXML private Label destinationTitleLabel;
    @FXML private Label destinationAddressLabel;
    @FXML private Label actionHintLabel;
    @FXML private Label updateStatusButtonLabel;
    @FXML private VBox assignmentContent;

    private HelpRequest activeRequest;
    private boolean closing;

    /**
     * Initializes the assignment view from the signed-in volunteer's active
     * request in {@link HurricaneReliefSystem}.
     */
    @FXML
    private void initialize() {
        showFeedback("", false);

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        updateAvatar(currentUser);
        updateVolunteerSubtitle(currentUser);

        assignmentContent.sceneProperty().addListener((observable, previous, current) -> {
            if (previous != null && current == null) {
                closing = true;
            }
        });

        if (!(currentUser instanceof Volunteer)) {
            showEmptyState("Sign in as a volunteer to view your active assignment.");
            return;
        }

        Volunteer volunteer = (Volunteer) currentUser;
        activeRequest = system.getActiveAssignmentForCurrentVolunteer();
        if (activeRequest == null) {
            showEmptyState("No active assignment yet. Accept a request from Volunteer Home to get started.");
            return;
        }

        assignmentContent.setVisible(true);
        assignmentContent.setManaged(true);
        populateAssignment(system, volunteer, activeRequest);
    }

    /**
     * Advances the active assignment from {@link Status#ASSIGNED} to
     * {@link Status#IN_PROGRESS} through {@link HurricaneReliefSystem}.
     */
    @FXML
    private void updateStatus() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        if (!(currentUser instanceof Volunteer) || activeRequest == null) {
            showFeedback("No active assignment is available to update.", true);
            return;
        }

        if (system.updateRequestStatus(currentUser, activeRequest)) {
            updateStatusSection(activeRequest);
            showFeedback("Assignment status updated to In Progress.", false);
            return;
        }

        if (activeRequest.getStatus() == Status.IN_PROGRESS) {
            updateStatusSection(activeRequest);
            showFeedback("This assignment is already in progress.", false);
        } else {
            updateStatusSection(activeRequest);
            showFeedback("Could not update assignment status.", true);
        }
    }

    /**
     * Prompts for a destination text file and exports the active assignment's trip
     * details via {@link HurricaneReliefSystem}.
     */
    @FXML
    private void exportTrip() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        if (!(currentUser instanceof Volunteer) || activeRequest == null) {
            showFeedback("No active assignment is available to export.", true);
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Trip Details");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Text files", "*.txt"));
        chooser.setInitialFileName(buildExportFileName(activeRequest));

        Window owner = exportButton.getScene() == null ? null : exportButton.getScene().getWindow();
        File selectedFile = chooser.showSaveDialog(owner);
        if (selectedFile == null) {
            return;
        }
        File exportFile = ensureTextExtension(selectedFile);

        exportButton.setDisable(true);
        showFeedback("Exporting trip details...", false);

        HelpRequest requestSnapshot = activeRequest;
        Task<Void> exportTask = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                system.exportTripInfo(currentUser, requestSnapshot, exportFile.getAbsolutePath());
                return null;
            }
        };

        exportTask.setOnSucceeded(event -> {
            if (closing) {
                return;
            }
            exportButton.setDisable(false);
            showFeedback("Trip details exported to " + exportFile.getName() + ".", false);
        });

        exportTask.setOnFailed(event -> {
            if (closing) {
                return;
            }
            exportButton.setDisable(false);
            Throwable error = exportTask.getException();
            String message = error == null || clean(error.getMessage()).isEmpty()
                    ? "Could not export trip details."
                    : "Could not export trip details: " + error.getMessage();
            showFeedback(message, true);
        });

        Thread exportThread = new Thread(exportTask, "ktpeach-trip-export");
        exportThread.setDaemon(true);
        exportThread.start();
    }

    /**
     * Navigates back to the user's home dashboard.
     */
    @FXML
    private void goBack() {
        navigate(App.getHomePage());
    }

    /**
     * Opens the user's home dashboard from the bottom navigation bar.
     */
    @FXML
    private void showHome() {
        navigate(App.getHomePage());
    }

    /**
     * Handles the Requests tab on the bottom navigation bar when already on the assignment view.
     */
    @FXML
    private void showRequests() {
        if (App.hasView("volunteer-requests")) {
            navigate("volunteer-requests");
            return;
        }
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        if (activeRequest != null && currentUser instanceof Volunteer) {
            populateAssignment(system, (Volunteer) currentUser, activeRequest);
            showFeedback("", false);
        }
    }

    /**
     * Opens the shelter map screen from the bottom navigation bar.
     */
    @FXML
    private void showMap() {
        try {
            App.openMap(null, "volunteer-assignment");
        } catch (IOException e) {
            showFeedback("The map could not be opened.", false);
        }
    }

    /**
     * Opens the shared shelters search screen from the bottom navigation bar.
     */
    @FXML
    private void showShelters() {
        navigate("shelters");
    }

    /**
     * Opens the profile view when available, or displays inline feedback.
     */
    @FXML
    private void showProfile() {
        if (App.hasView("profile")) {
            navigate("profile");
        } else {
            showFeedback("Profile view is not available yet.", false);
        }
    }

    /**
     * Populates all cards, labels, and action controls for the active assignment.
     *
     * @param system the system facade
     * @param volunteer the signed-in volunteer
     * @param request the active help request
     */
    private void populateAssignment(HurricaneReliefSystem system, Volunteer volunteer, HelpRequest request) {
        updateStatusSection(request);

        String family = familyTitle(request);
        familyTitleLabel.setText(family);
        summaryMetaLabel.setText(buildSummaryMeta(request));

        String vehicle = clean(volunteer.getVehicleDescription());
        if (!vehicle.isEmpty()) {
            vehicleLabel.setText(vehicle);
        } else {
            vehicleLabel.setText(volunteer.hasVehicle() ? "Personal vehicle" : "No vehicle listed");
        }

        String driverName = fullName(volunteer);
        driverLabel.setText("Driver: " + (driverName.isEmpty() ? "Volunteer" : driverName));

        pickupTitleLabel.setText(pickupTitle(request));
        pickupAddressLabel.setText(formatLocation(request.getLocation()));

        Shelter shelter = request.getSelectedShelter() != null
                ? request.getSelectedShelter()
                : system.getRecommendedShelter(request);
        if (shelter != null) {
            String shelterName = clean(shelter.getName());
            destinationTitleLabel.setText(shelterName.isEmpty() ? "Assigned shelter" : shelterName);
            destinationAddressLabel.setText(formatLocation(shelter.getLocation()));
        } else {
            destinationTitleLabel.setText("No destination shelter selected");
            destinationAddressLabel.setText("Coordinate destination directly with the resident.");
        }
    }

    /**
     * Updates the status banner and primary action button to reflect the request's current status.
     *
     * @param request the active help request
     */
    private void updateStatusSection(HelpRequest request) {
        Status status = request.getStatus() == null ? Status.ASSIGNED : request.getStatus();
        String family = familyTitle(request);

        if (status == Status.ASSIGNED) {
            statusTitleLabel.setText("Assigned");
            statusBannerLabel.setText("Assigned to " + family);
            actionHintLabel.setText("Start the trip when you're ready to help.");
            updateStatusButton.setDisable(false);
            updateStatusButtonLabel.setText("Update status: In Progress");
            updateStatusButton.setAccessibleText("Update status: In Progress");
        } else if (status == Status.IN_PROGRESS) {
            statusTitleLabel.setText("In Progress");
            statusBannerLabel.setText("In progress for " + family);
            actionHintLabel.setText("Trip in progress. A shelter manager will complete this request upon arrival.");
            updateStatusButton.setDisable(true);
            updateStatusButtonLabel.setText("Status: In Progress");
            updateStatusButton.setAccessibleText("Status: In Progress");
        } else if (status == Status.COMPLETE) {
            statusTitleLabel.setText("Complete");
            statusBannerLabel.setText("Completed for " + family);
            actionHintLabel.setText("This relief assignment has been completed.");
            updateStatusButton.setDisable(true);
            updateStatusButtonLabel.setText("Status: Complete");
            updateStatusButton.setAccessibleText("Status: Complete");
        } else {
            statusTitleLabel.setText(status.label);
            statusBannerLabel.setText("Status for " + family + ": " + status.label);
            actionHintLabel.setText("Status updates are unavailable for this request.");
            updateStatusButton.setDisable(true);
            updateStatusButtonLabel.setText("Status: " + status.label);
            updateStatusButton.setAccessibleText("Status: " + status.label);
        }
    }

    /**
     * Hides the assignment cards and displays an explanatory empty-state banner.
     *
     * @param message the message to display
     */
    private void showEmptyState(String message) {
        assignmentContent.setVisible(false);
        assignmentContent.setManaged(false);
        showFeedback(message, true);
    }

    /**
     * Updates the header subtitle with the signed-in volunteer's name and role.
     *
     * @param user the signed-in user
     */
    private void updateVolunteerSubtitle(User user) {
        String name = fullName(user);
        volunteerNameLabel.setText(name.isEmpty() ? "Volunteer" : name + " · Volunteer");
    }

    /**
     * Updates the header profile avatar button with the user's initials.
     *
     * @param user the signed-in user, or null
     */
    private void updateAvatar(User user) {
        if (user == null) {
            profileButton.setText("?");
            return;
        }
        String first = clean(user.getFirstName());
        String last = clean(user.getLastName());
        String initials = (first.isEmpty() ? "" : first.substring(0, 1))
                + (last.isEmpty() ? "" : last.substring(0, 1));
        profileButton.setText(initials.isEmpty() ? "?" : initials.toUpperCase(Locale.ROOT));
        String name = fullName(user);
        profileButton.setAccessibleText(name.isEmpty() ? "Open profile" : "Open profile for " + name);
    }

    /**
     * Switches the current application root to the target FXML view.
     *
     * @param fxml the target FXML file name without extension
     */
    private void navigate(String fxml) {
        try {
            App.setRoot(fxml);
        } catch (IOException e) {
            showFeedback("The screen could not be opened. Please try again.", true);
        }
    }

    /**
     * Displays or hides the inline feedback banner.
     *
     * @param message the message to display, or blank to hide
     * @param isError true for warning styling, false for confirmation styling
     */
    private void showFeedback(String message, boolean isError) {
        String text = clean(message);
        feedbackLabel.setText(text);
        feedbackLabel.getStyleClass().removeAll("requests-feedback", "volunteer-detail-success");
        feedbackLabel.getStyleClass().add(isError ? "requests-feedback" : "volunteer-detail-success");
        feedbackLabel.setVisible(!text.isEmpty());
        feedbackLabel.setManaged(!text.isEmpty());
    }

    /**
     * Builds the people, pet, and urgency summary line under the family title.
     *
     * @param request the active help request
     * @return formatted summary metadata
     */
    private String buildSummaryMeta(HelpRequest request) {
        ArrayList<String> parts = new ArrayList<String>();
        int people = request.getNumberOfPeople();
        parts.add(people + (people == 1 ? " person" : " people"));

        int pets = request.getNumberOfPets();
        if (pets > 0) {
            String petInfo = clean(request.getPetInfo());
            parts.add(petInfo.isEmpty() ? pets + (pets == 1 ? " pet" : " pets") : petInfo);
        }

        Urgency urgency = request.getUrgency();
        if (urgency != null) {
            parts.add(urgency.label + " urgency");
        }
        return String.join(" · ", parts);
    }

    /**
     * Formats the family or resident title for the assignment.
     *
     * @param request the help request
     * @return the formatted family title
     */
    private String familyTitle(HelpRequest request) {
        if (request == null || request.getAuthor() == null) {
            return "Guest request";
        }
        User author = request.getAuthor();
        String lastName = clean(author.getLastName());
        if (!lastName.isEmpty()) {
            return lastName + " family";
        }
        String firstName = clean(author.getFirstName());
        if (!firstName.isEmpty()) {
            return firstName;
        }
        String username = clean(author.getUsername());
        return username.isEmpty() ? "Resident request" : username;
    }

    /**
     * Formats the pickup card heading for the resident's address.
     *
     * @param request the help request
     * @return the pickup title (e.g., {@code "Carter home"})
     */
    private String pickupTitle(HelpRequest request) {
        if (request != null && request.getAuthor() != null) {
            String lastName = clean(request.getAuthor().getLastName());
            if (!lastName.isEmpty()) {
                return lastName + " home";
            }
            String firstName = clean(request.getAuthor().getFirstName());
            if (!firstName.isEmpty()) {
                return firstName + "'s location";
            }
        }
        return "Pickup location";
    }

    /**
     * Formats a {@link Location} as a readable address line.
     *
     * @param location the location to format
     * @return the formatted address string, or a fallback notice when missing
     */
    private String formatLocation(Location location) {
        if (location == null) {
            return "Address not provided";
        }
        String street = clean(location.getAddress());
        String city = clean(location.getCity());
        String state = clean(location.getState());
        String zip = clean(location.getZipCode());

        String region = (state + " " + zip).trim();
        ArrayList<String> parts = new ArrayList<String>();
        if (!street.isEmpty()) {
            parts.add(street);
        }
        if (!city.isEmpty()) {
            parts.add(city);
        }
        if (!region.isEmpty()) {
            parts.add(region);
        }
        return parts.isEmpty() ? "Address not provided" : String.join(", ", parts);
    }

    /**
     * Generates a safe default filename for exporting trip details.
     *
     * @param request the active help request
     * @return a default {@code .txt} filename
     */
    private String buildExportFileName(HelpRequest request) {
        String slug = familyTitle(request).toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        return (slug.isEmpty() ? "assignment" : slug) + "-trip.txt";
    }

    /**
     * Ensures the destination export file uses a {@code .txt} extension.
     *
     * @param file the chosen destination file
     * @return the file with {@code .txt} appended when missing
     */
    private File ensureTextExtension(File file) {
        if (file.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) {
            return file;
        }
        return new File(file.getParentFile(), file.getName() + ".txt");
    }

    /**
     * Returns the user's trimmed full name.
     *
     * @param user the user, or null
     * @return the combined first and last name
     */
    private String fullName(User user) {
        if (user == null) {
            return "";
        }
        return (clean(user.getFirstName()) + " " + clean(user.getLastName())).trim();
    }

    /**
     * Trims a nullable string safely.
     *
     * @param text the string to trim
     * @return the trimmed string, or an empty string if null
     */
    private String clean(String text) {
        return text == null ? "" : text.trim();
    }
}
