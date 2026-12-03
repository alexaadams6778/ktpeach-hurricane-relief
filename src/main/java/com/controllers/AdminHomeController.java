package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Shelter;
import com.model.ShelterManager;
import com.model.Status;
import com.model.Urgency;
import com.model.User;
import com.model.Volunteer;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/**
 * Controller for the shelter manager home dashboard ({@code admin-home.fxml}).
 * Displays the signed-in manager's assigned shelter capacity and arrival status,
 * active incoming relief requests targeting that shelter, family check-in and
 * request completion controls, and bottom-bar navigation.
 *
 * @author Nick Juneau
 */
public class AdminHomeController {

    @FXML private Label greetingLabel;
    @FXML private Label adminNameLabel;
    @FXML private Label shelterNameLabel;
    @FXML private Label shelterStatusLabel;
    @FXML private Label requestCountLabel;
    @FXML private Label feedbackLabel;
    @FXML private Label emptyStateLabel;
    @FXML private Button profileButton;
    @FXML private VBox requestsBox;

    /**
     * Initializes the shelter manager dashboard when loaded by JavaFX.
     */
    @FXML
    private void initialize() {
        refresh();
    }

    /**
     * Reloads the manager header, assigned shelter summary, and active incoming
     * relief requests from {@link HurricaneReliefSystem}.
     */
    @FXML
    public void refresh() {
        showFeedback("", false);
        requestsBox.getChildren().clear();
        requestCountLabel.setText("0 active requests");
        setEmptyStateVisible(true);

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        if (user == null) {
            greetingLabel.setText("Hi!");
            adminNameLabel.setText("Shelter Manager");
            profileButton.setText("?");
            profileButton.setAccessibleText("Open profile");
            shelterNameLabel.setText("No current shelter information");
            setShelterStatus("");
            return;
        }

        if (!system.verifyShelterManager(user)) {
            updateUserHeader(user, system.verifyAdmin(user) ? "System Admin" : "Account");
            shelterNameLabel.setText("No assigned shelter");
            setShelterStatus(system.verifyAdmin(user)
                    ? "System administrators oversee all shelters."
                    : "Sign in as a shelter manager to view incoming arrivals.");
            return;
        }

        ShelterManager manager = (ShelterManager) user;
        updateUserHeader(manager, "Shelter Manager");

        Shelter assignedShelter = system.getAssignedShelter(manager);
        updateShelterCard(assignedShelter);

        ArrayList<HelpRequest> incomingRequests = system.getIncomingRequestsForManager(manager);
        int count = incomingRequests.size();
        requestCountLabel.setText(count + (count == 1 ? " active request" : " active requests"));
        setEmptyStateVisible(incomingRequests.isEmpty());

        for (HelpRequest request : incomingRequests) {
            requestsBox.getChildren().add(createRequestEntry(request, assignedShelter));
        }
    }

    /**
     * Opens the shelter map screen from the bottom navigation bar.
     */
    @FXML
    private void showMap() {
        try {
            App.openMap(null, "admin-home");
        } catch (IOException e) {
            showFeedback("The map could not be opened.", true);
        }
    }

    /**
     * Opens the shared shelters search screen from the bottom navigation bar.
     */
    @FXML
    private void showShelters() {
        try {
            App.setRoot("shelters");
        } catch (IOException e) {
            showFeedback("The shelters screen could not be opened.", true);
        }
    }

    /**
     * Opens the shelter manager requests screen when available, or shows safe feedback.
     */
    @FXML
    private void showRequests() {
        if (App.hasView("admin-requests")) {
            try {
                App.setRoot("admin-requests");
            } catch (IOException e) {
                showFeedback("The requests screen could not be opened.", true);
            }
        } else {
            showFeedback("Admin requests view is not available yet.", false);
        }
    }

    /**
     * Opens the profile screen when available, or shows safe feedback.
     */
    @FXML
    private void showProfile() {
        if (App.hasView("profile")) {
            try {
                App.setRoot("profile");
            } catch (IOException e) {
                showFeedback("The profile screen could not be opened.", true);
            }
        } else {
            showFeedback("Profile view is not available yet.", false);
        }
    }

    /**
     * Updates the greeting, role subtitle, and initials avatar button.
     *
     * @param user the currently signed-in user
     * @param roleLabel the role label shown beside the user's name
     */
    private void updateUserHeader(User user, String roleLabel) {
        String firstName = clean(user.getFirstName());
        String lastName = clean(user.getLastName());
        String fullName = (firstName + " " + lastName).trim();

        greetingLabel.setText(firstName.isEmpty() ? "Hi!" : "Hi, " + firstName + ".");
        adminNameLabel.setText(fullName.isEmpty() ? roleLabel : fullName + " · " + roleLabel);

        String initials = firstName.isEmpty() ? "" : firstName.substring(0, 1);
        if (!lastName.isEmpty()) {
            initials += lastName.substring(0, 1);
        }
        profileButton.setText(initials.isEmpty() ? "?" : initials.toUpperCase(Locale.ROOT));
        profileButton.setAccessibleText(fullName.isEmpty() ? "Open profile" : "Open profile for " + fullName);
    }

    /**
     * Updates the assigned shelter summary card with name, available spaces, and arrival status.
     *
     * @param shelter the shelter assigned to the current manager, or null when unassigned
     */
    private void updateShelterCard(Shelter shelter) {
        if (shelter == null) {
            shelterNameLabel.setText("No assigned shelter");
            setShelterStatus("Contact an administrator to assign a shelter.");
            return;
        }

        String name = clean(shelter.getName());
        shelterNameLabel.setText(name.isEmpty() ? "Assigned shelter" : name);

        int available = shelter.getAvailableSpaces();
        String spacesText = available + (available == 1 ? " space available" : " spaces available");
        String arrivalStatus;
        if (!shelter.isOpen()) {
            arrivalStatus = "Closed to arrivals";
        } else if (available <= 0) {
            arrivalStatus = "Full";
        } else {
            arrivalStatus = "Receiving arrivals";
        }

        setShelterStatus(spacesText + " · " + arrivalStatus);
    }

    /**
     * Builds an incoming request card paired with its check-in confirmation and
     * "Mark complete" action button.
     *
     * @param request the active incoming help request
     * @param assignedShelter the manager's assigned shelter
     * @return a container holding the request card and its completion controls
     */
    private VBox createRequestEntry(HelpRequest request, Shelter assignedShelter) {
        Label statusPill = createLabel(statusText(request), "volunteer-recommended-badge");
        statusPill.setMaxWidth(Region.USE_PREF_SIZE);

        Label urgencyPill = createLabel(urgencyText(request), "volunteer-urgency-pill");
        urgencyPill.setMaxWidth(Region.USE_PREF_SIZE);
        if (isHighUrgency(request)) {
            urgencyPill.getStyleClass().add("volunteer-urgency-high");
        }

        Region pillSpacer = new Region();
        HBox.setHgrow(pillSpacer, Priority.ALWAYS);
        HBox badgeRow = new HBox(8, statusPill, pillSpacer, urgencyPill);
        badgeRow.setAlignment(Pos.CENTER_LEFT);
        badgeRow.setFillHeight(false);

        Label familyLabel = createWrappingLabel(familyDisplayName(request), "volunteer-card-title");
        Label groupLabel = createWrappingLabel(groupSummary(request), "volunteer-card-meta");
        Label descriptionLabel = createWrappingLabel(requestSummary(request), "volunteer-card-support");

        Label volunteerEyebrow = createLabel("ASSIGNED VOLUNTEER", "admin-card-eyebrow");
        Label volunteerLine = createWrappingLabel(volunteerSummary(request), "volunteer-card-support");
        Label pickupLine = createWrappingLabel("Pickup: " + pickupLocationText(request), "volunteer-card-meta");
        Label destinationLine = createWrappingLabel(
                "Destination: " + destinationShelterName(request, assignedShelter), "volunteer-card-meta");

        VBox volunteerSection = new VBox(5, volunteerEyebrow, volunteerLine, pickupLine, destinationLine);
        volunteerSection.getStyleClass().add("admin-card-divider");

        VBox card = new VBox(8, badgeRow, familyLabel, groupLabel, descriptionLabel, volunteerSection);
        card.getStyleClass().add("admin-request-card");
        card.setMinWidth(0);
        card.setMaxWidth(Double.MAX_VALUE);

        Label confirmHint = createWrappingLabel(
                "Confirm the family has arrived safely before completing this request.", "muted");
        Button completeButton = createMarkCompleteButton(request);
        Label permissionNote = createWrappingLabel(
                "Only shelter managers can complete relief requests.", "admin-permission-note");

        VBox entry = new VBox(10, card, confirmHint, completeButton, permissionNote);
        entry.setMinWidth(0);
        entry.setMaxWidth(Double.MAX_VALUE);
        return entry;
    }

    /**
     * Creates the full-width "Mark complete" button for an active incoming request.
     *
     * @param request the request to check in and complete when clicked
     * @return the configured action button
     */
    private Button createMarkCompleteButton(HelpRequest request) {
        Button button = new Button();
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinWidth(0);
        button.getStyleClass().add("create-button");

        Label text = createLabel("Mark complete", "create-label");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        SVGPath arrow = new SVGPath();
        arrow.setContent("M 3 12 L 21 12 M 14 5 L 21 12 L 14 19");
        arrow.getStyleClass().add("icon");

        HBox graphic = new HBox(10, text, spacer, arrow);
        graphic.setAlignment(Pos.CENTER_LEFT);
        graphic.prefWidthProperty().bind(button.widthProperty().subtract(30));

        button.setGraphic(graphic);
        button.setAccessibleText("Mark complete for " + familyDisplayName(request));
        button.setOnAction(event -> handleMarkComplete(request));
        return button;
    }

    /**
     * Verifies shelter manager permissions, checks the family and pets into the
     * shelter, transitions the request to complete, persists both updates via
     * {@link HurricaneReliefSystem}, and refreshes the dashboard.
     *
     * @param request the incoming help request to complete
     */
    private void handleMarkComplete(HelpRequest request) {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        if (!system.verifyShelterManager(currentUser)) {
            showFeedback("Only shelter managers can complete relief requests.", true);
            return;
        }

        ShelterManager manager = (ShelterManager) currentUser;
        Shelter targetShelter = system.getAssignedShelter(manager);
        if (targetShelter == null && request != null) {
            targetShelter = request.getSelectedShelter();
        }

        ArrayList<String> memberNames = request == null
                ? new ArrayList<String>() : buildMemberNames(request);
        String petInfo = request == null ? null : buildPetCheckInText(request);

        try {
            Shelter shelter = system.completeRequestAndCheckIn(
                    currentUser, request, targetShelter, memberNames, petInfo);
            String family = familyDisplayName(request);
            String shelterName = clean(shelter.getName());
            refresh();
            showFeedback("Checked " + family + " into "
                    + (shelterName.isEmpty() ? "shelter" : shelterName)
                    + " and marked the request complete.", false);
        } catch (IllegalArgumentException e) {
            refresh();
            showFeedback(e.getMessage(), true);
        } catch (IOException e) {
            refresh();
            showFeedback("Could not save the shelter check-in or request update. Please try again.", true);
        }
    }

    /**
     * Builds the occupant names list sized to match the request's group count so
     * {@link HurricaneReliefSystem#checkInFamily} updates occupancy accurately.
     *
     * @param request the help request being checked in
     * @return the list of family member names for shelter check-in
     */
    private ArrayList<String> buildMemberNames(HelpRequest request) {
        ArrayList<String> names = new ArrayList<String>();
        int people = Math.max(0, request.getNumberOfPeople());
        if (people == 0) {
            return names;
        }

        String primaryName = requesterFullName(request);
        names.add(primaryName);
        for (int i = 2; i <= people; i++) {
            names.add(primaryName + " (Member " + i + ")");
        }
        return names;
    }

    /**
     * Builds the pet string passed to {@link HurricaneReliefSystem#checkInFamily},
     * returning {@code null} when no pets are in the request.
     *
     * @param request the help request being checked in
     * @return the pet description, or null when there are zero pets
     */
    private String buildPetCheckInText(HelpRequest request) {
        int pets = request.getNumberOfPets();
        if (pets <= 0) {
            return null;
        }
        String petInfo = clean(request.getPetInfo());
        return petInfo.isEmpty() ? pets + (pets == 1 ? " pet" : " pets") : petInfo;
    }

    /**
     * Returns the requester's full name, or a fallback label for guest requests.
     *
     * @param request the help request
     * @return the requester's full name
     */
    private String requesterFullName(HelpRequest request) {
        if (request == null || request.getAuthor() == null) {
            return "Guest";
        }
        User author = request.getAuthor();
        String firstName = clean(author.getFirstName());
        String lastName = clean(author.getLastName());
        String fullName = (firstName + " " + lastName).trim();
        if (!fullName.isEmpty()) {
            return fullName;
        }
        String username = clean(author.getUsername());
        return username.isEmpty() ? "Resident" : username;
    }

    /**
     * Formats the family or requester heading displayed on an incoming request card.
     *
     * @param request the help request
     * @return a readable family or requester title
     */
    private String familyDisplayName(HelpRequest request) {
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
     * Formats the people and pet summary line for an incoming request card.
     *
     * @param request the help request
     * @return the formatted group size summary
     */
    private String groupSummary(HelpRequest request) {
        int people = request.getNumberOfPeople();
        String peopleText = people + (people == 1 ? " person" : " people");

        int pets = request.getNumberOfPets();
        if (pets > 0) {
            String petInfo = clean(request.getPetInfo());
            String petText = petInfo.isEmpty() ? pets + (pets == 1 ? " pet" : " pets") : petInfo;
            return peopleText + " · " + petText;
        }
        return peopleText + " · 0 pets";
    }

    /**
     * Returns a concise description or support summary for an incoming request card.
     *
     * @param request the help request
     * @return the request summary text
     */
    private String requestSummary(HelpRequest request) {
        String description = clean(request.getDescription());
        if (!description.isEmpty()) {
            return description;
        }
        return RequestDisplayController.support(request);
    }

    /**
     * Formats the assigned volunteer's name and vehicle description.
     *
     * @param request the help request
     * @return the volunteer and vehicle summary
     */
    private String volunteerSummary(HelpRequest request) {
        User assigned = request.getAssignedVolunteer();
        if (assigned == null) {
            return "Unassigned";
        }

        String name = (clean(assigned.getFirstName()) + " " + clean(assigned.getLastName())).trim();
        if (name.isEmpty()) {
            name = clean(assigned.getUsername());
        }
        if (name.isEmpty()) {
            name = "Assigned volunteer";
        }

        if (assigned instanceof Volunteer) {
            Volunteer volunteer = (Volunteer) assigned;
            String vehicle = clean(volunteer.getVehicleDescription());
            if (!vehicle.isEmpty()) {
                return name + " · " + vehicle;
            }
            return name + (volunteer.hasVehicle() ? " · Vehicle available" : " · No vehicle listed");
        }
        return name;
    }

    /**
     * Formats the pickup address for an incoming request card.
     *
     * @param request the help request
     * @return the pickup location text
     */
    private String pickupLocationText(HelpRequest request) {
        Location location = request.getLocation();
        if (location == null) {
            return "Location not provided";
        }
        String address = clean(location.getAddress());
        String city = clean(location.getCity());
        String state = clean(location.getState());
        String zip = clean(location.getZipCode());

        ArrayList<String> parts = new ArrayList<String>();
        if (!address.isEmpty()) {
            parts.add(address);
        }
        if (!city.isEmpty()) {
            parts.add(city);
        }
        if (!state.isEmpty()) {
            parts.add(zip.isEmpty() ? state : state + " " + zip);
        } else if (!zip.isEmpty()) {
            parts.add(zip);
        }
        return parts.isEmpty() ? "Location not provided" : String.join(", ", parts);
    }

    /**
     * Returns the destination shelter name for an incoming request card.
     *
     * @param request the help request
     * @param assignedShelter the manager's assigned shelter fallback
     * @return the destination shelter name
     */
    private String destinationShelterName(HelpRequest request, Shelter assignedShelter) {
        Shelter destination = request.getSelectedShelter() != null
                ? request.getSelectedShelter()
                : assignedShelter;
        if (destination == null || clean(destination.getName()).isEmpty()) {
            return "Assigned shelter";
        }
        return clean(destination.getName());
    }

    /**
     * Returns the readable status pill label for an active incoming request.
     *
     * @param request the help request
     * @return the status label
     */
    private String statusText(HelpRequest request) {
        return request.getStatus() == null ? Status.ASSIGNED.label : request.getStatus().label;
    }

    /**
     * Returns the readable urgency badge label for a request.
     *
     * @param request the help request
     * @return the urgency label
     */
    private String urgencyText(HelpRequest request) {
        if (request.getUrgency() == null) {
            return "Urgency not set";
        }
        return request.getUrgency().label + " urgency";
    }

    /**
     * Determines whether a request has high or critical urgency.
     *
     * @param request the help request
     * @return true for {@link Urgency#HIGH} or {@link Urgency#CRITICAL}
     */
    private boolean isHighUrgency(HelpRequest request) {
        return request.getUrgency() == Urgency.HIGH || request.getUrgency() == Urgency.CRITICAL;
    }

    /**
     * Updates the shelter status subtitle visibility and text.
     *
     * @param text the status line to display, or blank to hide
     */
    private void setShelterStatus(String text) {
        String cleaned = clean(text);
        shelterStatusLabel.setText(cleaned);
        shelterStatusLabel.setVisible(!cleaned.isEmpty());
        shelterStatusLabel.setManaged(!cleaned.isEmpty());
    }

    /**
     * Toggles visibility between the empty-state label and the incoming requests list.
     *
     * @param visible true when there are no active incoming requests
     */
    private void setEmptyStateVisible(boolean visible) {
        emptyStateLabel.setVisible(visible);
        emptyStateLabel.setManaged(visible);
        requestsBox.setVisible(!visible);
        requestsBox.setManaged(!visible);
    }

    /**
     * Displays or hides the inline feedback message banner.
     *
     * @param message the feedback message, or blank to hide
     * @param isError true to style as an error/warning, false for informational feedback
     */
    private void showFeedback(String message, boolean isError) {
        String text = clean(message);
        feedbackLabel.setText(text);
        feedbackLabel.getStyleClass().removeAll("requests-feedback", "admin-status-feedback");
        feedbackLabel.getStyleClass().add(isError ? "requests-feedback" : "admin-status-feedback");
        feedbackLabel.setVisible(!text.isEmpty());
        feedbackLabel.setManaged(!text.isEmpty());
    }

    /**
     * Creates a single-line styled label.
     *
     * @param text the label text
     * @param styleClass the CSS style class to apply
     * @return the created label
     */
    private Label createLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    /**
     * Creates a wrapping styled label bounded to its parent container width.
     *
     * @param text the label text
     * @param styleClass the CSS style class to apply
     * @return the created wrapping label
     */
    private Label createWrappingLabel(String text, String styleClass) {
        Label label = createLabel(text, styleClass);
        label.setWrapText(true);
        label.setMinWidth(0);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    /**
     * Trims a nullable string safely.
     *
     * @param text the string to clean
     * @return the trimmed string, or an empty string when null
     */
    private String clean(String text) {
        return text == null ? "" : text.trim();
    }
}
