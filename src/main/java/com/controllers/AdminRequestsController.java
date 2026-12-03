package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Shelter;
import com.model.ShelterManager;
import com.model.Status;
import com.model.Urgency;
import com.model.User;
import com.model.Volunteer;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/**
 * Controller for the administrator and shelter manager requests view
 * ({@code admin-requests.fxml}). Displays system-wide or shelter-filtered
 * relief requests with status filtering, check-in completion for shelter
 * managers, and request moderation for system administrators.
 *
 * @author Nick Juneau
 */
public class AdminRequestsController {

    private enum StatusFilter {
        ALL, OPEN, ACTIVE, CLOSED
    }

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private Label countLabel;
    @FXML private Label feedbackLabel;
    @FXML private Label emptyTitleLabel;
    @FXML private Label emptyDetailLabel;
    @FXML private Button profileButton;
    @FXML private ToggleButton allFilter;
    @FXML private ToggleButton openFilter;
    @FXML private ToggleButton activeFilter;
    @FXML private ToggleButton closedFilter;
    @FXML private ToggleButton myShelterFilter;
    @FXML private VBox emptyState;
    @FXML private VBox requestsBox;

    private StatusFilter currentFilter = StatusFilter.ALL;

    /**
     * Initializes the admin requests screen when loaded by JavaFX.
     */
    @FXML
    private void initialize() {
        currentFilter = StatusFilter.ALL;
        updateFilterButtons();
        refresh();
    }

    /**
     * Reloads the header, filter availability, and request list from
     * {@link HurricaneReliefSystem}.
     */
    @FXML
    public void refresh() {
        refreshInternal(true);
    }

    /**
     * Shows all relief requests regardless of status.
     */
    @FXML
    private void selectAllFilter() {
        currentFilter = StatusFilter.ALL;
        applyFilters();
    }

    /**
     * Filters the list to open requests awaiting a volunteer.
     */
    @FXML
    private void selectOpenFilter() {
        currentFilter = StatusFilter.OPEN;
        applyFilters();
    }

    /**
     * Filters the list to assigned and in-progress requests.
     */
    @FXML
    private void selectActiveFilter() {
        currentFilter = StatusFilter.ACTIVE;
        applyFilters();
    }

    /**
     * Filters the list to completed and cancelled requests.
     */
    @FXML
    private void selectClosedFilter() {
        currentFilter = StatusFilter.CLOSED;
        applyFilters();
    }

    /**
     * Re-applies the active status and shelter filters to the request list.
     */
    @FXML
    private void applyFilters() {
        updateFilterButtons();
        refreshInternal(false);
    }

    /**
     * Navigates back to the user's home dashboard.
     */
    @FXML
    private void showHome() {
        navigate(App.getHomePage());
    }

    /**
     * Opens the shelter map screen from the bottom navigation bar.
     */
    @FXML
    private void showMap() {
        try {
            App.openMap(null, "admin-requests");
        } catch (IOException e) {
            showFeedback("The map could not be opened.", true);
        }
    }

    /**
     * Opens the shared shelters screen from the bottom navigation bar.
     */
    @FXML
    private void showShelters() {
        navigate("shelters");
    }

    /**
     * Opens the profile screen from the bottom navigation bar or avatar button.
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
     * Reloads header context and renders the filtered request cards.
     *
     * @param clearFeedback true to clear any visible feedback banner
     */
    private void refreshInternal(boolean clearFeedback) {
        if (clearFeedback) {
            showFeedback("", false);
        }
        requestsBox.getChildren().clear();

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        updateAvatar(user);

        if (user == null) {
            titleLabel.setText("Relief requests");
            subtitleLabel.setText("Sign in as an administrator or shelter manager to view requests.");
            countLabel.setText("0 requests");
            setShelterToggleVisible(false);
            showEmptyState("Sign in required", "Log in with an administrator or shelter manager account to manage requests.");
            return;
        }

        boolean isAdmin = system.verifyAdmin(user);
        boolean isManager = system.verifyShelterManager(user);
        if (!isAdmin && !isManager) {
            titleLabel.setText("Relief requests");
            subtitleLabel.setText("Administrator or shelter manager access required.");
            countLabel.setText("0 requests");
            setShelterToggleVisible(false);
            showEmptyState("Access restricted", "This view is only available to administrators and shelter managers.");
            return;
        }

        Shelter assignedShelter = isManager ? system.getAssignedShelter((ShelterManager) user) : null;
        if (isAdmin) {
            titleLabel.setText("All relief requests");
            subtitleLabel.setText("System-wide overview across all shelters.");
            setShelterToggleVisible(false);
        } else {
            titleLabel.setText("Relief requests");
            String shelterName = assignedShelter == null ? "" : clean(assignedShelter.getName());
            subtitleLabel.setText(shelterName.isEmpty()
                    ? "Community relief requests · No assigned shelter."
                    : "Overseeing " + shelterName + " and community requests.");
            setShelterToggleVisible(assignedShelter != null);
        }

        ArrayList<HelpRequest> allRequests = system.getRequestsForAdmin(user);
        ArrayList<HelpRequest> filtered = filterRequests(allRequests, assignedShelter);
        updateCountLabel(allRequests, filtered.size());

        if (filtered.isEmpty()) {
            showEmptyState(
                    allRequests.isEmpty() ? "No requests in the system" : "No matching requests",
                    allRequests.isEmpty()
                            ? "New resident relief requests will appear here once submitted."
                            : "Try choosing a different status or shelter filter above.");
            return;
        }

        hideEmptyState();
        for (HelpRequest request : filtered) {
            requestsBox.getChildren().add(createRequestCard(request, isAdmin, isManager, assignedShelter));
        }
    }

    /**
     * Filters the request list according to the selected status and shelter toggles.
     *
     * @param requests all requests visible to the admin user
     * @param assignedShelter the manager's assigned shelter, or null
     * @return the filtered request list
     */
    private ArrayList<HelpRequest> filterRequests(ArrayList<HelpRequest> requests, Shelter assignedShelter) {
        ArrayList<HelpRequest> filtered = new ArrayList<HelpRequest>();
        boolean onlyMyShelter = myShelterFilter.isVisible() && myShelterFilter.isSelected() && assignedShelter != null;

        for (HelpRequest request : requests) {
            if (!matchesStatusFilter(request)) {
                continue;
            }
            if (onlyMyShelter && !targetsShelter(request, assignedShelter)) {
                continue;
            }
            filtered.add(request);
        }
        return filtered;
    }

    /**
     * Checks whether a request matches the currently selected status pill.
     *
     * @param request the help request to test
     * @return true when the request should remain visible
     */
    private boolean matchesStatusFilter(HelpRequest request) {
        Status status = request.getStatus() == null ? Status.OPEN : request.getStatus();
        switch (currentFilter) {
            case OPEN:
                return status == Status.OPEN;
            case ACTIVE:
                return status == Status.ASSIGNED || status == Status.IN_PROGRESS;
            case CLOSED:
                return status == Status.COMPLETE || status == Status.CANCELLED;
            case ALL:
            default:
                return true;
        }
    }

    /**
     * Updates the header count summary with total, open, and active counts.
     *
     * @param allRequests all requests in the system
     * @param shownCount number of requests matching the active filters
     */
    private void updateCountLabel(ArrayList<HelpRequest> allRequests, int shownCount) {
        int openCount = 0;
        int activeCount = 0;
        for (HelpRequest request : allRequests) {
            Status status = request.getStatus();
            if (status == null || status == Status.OPEN) {
                openCount++;
            } else if (status == Status.ASSIGNED || status == Status.IN_PROGRESS) {
                activeCount++;
            }
        }
        countLabel.setText(shownCount + " shown · " + allRequests.size() + " total · "
                + openCount + " open · " + activeCount + " active");
    }

    /**
     * Builds a request card displaying status, urgency, support details,
     * coordination info, and role-appropriate actions.
     *
     * @param request the help request to display
     * @param isAdmin true when signed in as a system administrator
     * @param isManager true when signed in as a shelter manager
     * @param assignedShelter the manager's assigned shelter, or null
     * @return the configured card container
     */
    private VBox createRequestCard(HelpRequest request, boolean isAdmin, boolean isManager, Shelter assignedShelter) {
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
        Label refLabel = createLabel("#" + RequestDisplayController.id(request), "requests-card-reference");
        Region titleSpacer = new Region();
        HBox.setHgrow(titleSpacer, Priority.ALWAYS);
        HBox titleRow = new HBox(8, familyLabel, titleSpacer, refLabel);
        titleRow.setAlignment(Pos.BASELINE_LEFT);

        Label supportLabel = createWrappingLabel(RequestDisplayController.support(request), "volunteer-card-support");
        Label groupLabel = createWrappingLabel(groupSummary(request), "volunteer-card-meta");
        Label descriptionLabel = createWrappingLabel(cleanDescription(request), "volunteer-card-meta");

        Label coordEyebrow = createLabel("COORDINATION", "admin-card-eyebrow");
        Label pickupLine = createWrappingLabel("Pickup: " + RequestDisplayController.area(request), "volunteer-card-meta");
        Label shelterLine = createWrappingLabel("Destination: " + destinationShelterName(request), "volunteer-card-meta");
        Label volunteerLine = createWrappingLabel("Volunteer: " + volunteerSummary(request), "volunteer-card-meta");

        VBox coordSection = new VBox(5, coordEyebrow, pickupLine, shelterLine, volunteerLine);
        coordSection.getStyleClass().add("admin-card-divider");

        VBox card = new VBox(8, badgeRow, titleRow, supportLabel, groupLabel, descriptionLabel, coordSection);
        card.getStyleClass().add("admin-request-card");
        card.setMinWidth(0);
        card.setMaxWidth(Double.MAX_VALUE);

        if (isManager && request.isActiveAssignment()
                && (assignedShelter == null || targetsShelter(request, assignedShelter))) {
            card.getChildren().add(createMarkCompleteButton(request, assignedShelter));
        } else if (isAdmin) {
            card.getChildren().add(createRemoveButton(request));
        }

        return card;
    }

    /**
     * Creates a "Mark complete" button for a shelter manager's active incoming request.
     *
     * @param request the active help request
     * @param assignedShelter the manager's assigned shelter
     * @return the configured action button
     */
    private Button createMarkCompleteButton(HelpRequest request, Shelter assignedShelter) {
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
        button.setOnAction(event -> handleMarkComplete(request, assignedShelter));
        return button;
    }

    /**
     * Creates a moderation button allowing a system administrator to remove a request.
     *
     * @param request the help request to remove
     * @return the configured remove button
     */
    private Button createRemoveButton(HelpRequest request) {
        Button button = new Button("Remove request");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinWidth(0);
        button.getStyleClass().add("admin-remove-button");
        button.setAccessibleText("Remove request " + RequestDisplayController.id(request));
        button.setOnAction(event -> handleRemoveRequest(request));
        return button;
    }

    /**
     * Checks the family into the target shelter and marks the request complete
     * through {@link HurricaneReliefSystem}.
     *
     * @param request the active request to complete
     * @param assignedShelter the manager's assigned shelter
     */
    private void handleMarkComplete(HelpRequest request, Shelter assignedShelter) {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        Shelter targetShelter = assignedShelter != null ? assignedShelter : request.getSelectedShelter();

        ArrayList<String> memberNames = buildMemberNames(request);
        String petInfo = buildPetCheckInText(request);

        try {
            Shelter shelter = system.completeRequestAndCheckIn(
                    currentUser, request, targetShelter, memberNames, petInfo);
            refreshInternal(false);
            String shelterName = clean(shelter.getName());
            showFeedback("Checked " + familyDisplayName(request) + " into "
                    + (shelterName.isEmpty() ? "shelter" : shelterName)
                    + " and marked the request complete.", false);
        } catch (IllegalArgumentException e) {
            refreshInternal(false);
            showFeedback(e.getMessage(), true);
        } catch (IOException e) {
            refreshInternal(false);
            showFeedback("Could not save the shelter check-in or request update. Please try again.", true);
        }
    }

    /**
     * Confirms and removes a request as a system administrator via
     * {@link HurricaneReliefSystem}.
     *
     * @param request the request to remove
     */
    private void handleRemoveRequest(HelpRequest request) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        if (requestsBox.getScene() != null) {
            confirm.initOwner(requestsBox.getScene().getWindow());
        }
        confirm.setTitle("KTPeach");
        confirm.setHeaderText("Remove request #" + RequestDisplayController.id(request) + "?");
        confirm.setContentText("This removes the request from the system for "
                + familyDisplayName(request) + ". This cannot be undone.");
        confirm.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);

        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        try {
            system.removeRequest(system.getCurrentUser(), request);
            refreshInternal(false);
            showFeedback("Removed request #" + RequestDisplayController.id(request) + ".", false);
        } catch (IllegalArgumentException e) {
            refreshInternal(false);
            showFeedback(e.getMessage(), true);
        } catch (IOException e) {
            refreshInternal(false);
            showFeedback("Could not save the updated request list. Please try again.", true);
        }
    }

    private boolean targetsShelter(HelpRequest request, Shelter shelter) {
        return request != null && shelter != null && shelter.getShelterID() != null
                && request.getSelectedShelter() != null
                && shelter.getShelterID().equals(request.getSelectedShelter().getShelterID());
    }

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

    private String buildPetCheckInText(HelpRequest request) {
        int pets = request.getNumberOfPets();
        if (pets <= 0) {
            return null;
        }
        String petInfo = clean(request.getPetInfo());
        return petInfo.isEmpty() ? pets + (pets == 1 ? " pet" : " pets") : petInfo;
    }

    private String requesterFullName(HelpRequest request) {
        if (request == null || request.getAuthor() == null) {
            return "Guest";
        }
        User author = request.getAuthor();
        String fullName = (clean(author.getFirstName()) + " " + clean(author.getLastName())).trim();
        if (!fullName.isEmpty()) {
            return fullName;
        }
        String username = clean(author.getUsername());
        return username.isEmpty() ? "Resident" : username;
    }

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

    private String groupSummary(HelpRequest request) {
        int people = request.getNumberOfPeople();
        String peopleText = people + (people == 1 ? " person" : " people");
        int pets = request.getNumberOfPets();
        if (pets > 0) {
            String petInfo = clean(request.getPetInfo());
            return peopleText + " · " + (petInfo.isEmpty() ? pets + (pets == 1 ? " pet" : " pets") : petInfo);
        }
        return peopleText + " · 0 pets";
    }

    private String cleanDescription(HelpRequest request) {
        String description = clean(request.getDescription());
        return description.isEmpty() ? "No description provided." : description;
    }

    private String destinationShelterName(HelpRequest request) {
        Shelter shelter = request.getSelectedShelter();
        if (shelter == null || clean(shelter.getName()).isEmpty()) {
            return "Not selected yet";
        }
        return clean(shelter.getName());
    }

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

    private String statusText(HelpRequest request) {
        return request.getStatus() == null ? Status.OPEN.label : request.getStatus().label;
    }

    private String urgencyText(HelpRequest request) {
        return request.getUrgency() == null ? "Urgency not set" : request.getUrgency().label + " urgency";
    }

    private boolean isHighUrgency(HelpRequest request) {
        return request.getUrgency() == Urgency.HIGH || request.getUrgency() == Urgency.CRITICAL;
    }

    private void updateFilterButtons() {
        allFilter.setSelected(currentFilter == StatusFilter.ALL);
        openFilter.setSelected(currentFilter == StatusFilter.OPEN);
        activeFilter.setSelected(currentFilter == StatusFilter.ACTIVE);
        closedFilter.setSelected(currentFilter == StatusFilter.CLOSED);
    }

    private void setShelterToggleVisible(boolean visible) {
        myShelterFilter.setVisible(visible);
        myShelterFilter.setManaged(visible);
        if (!visible) {
            myShelterFilter.setSelected(false);
        }
    }

    private void showEmptyState(String title, String detail) {
        emptyTitleLabel.setText(title);
        emptyDetailLabel.setText(detail);
        emptyState.setVisible(true);
        emptyState.setManaged(true);
        requestsBox.setVisible(false);
        requestsBox.setManaged(false);
    }

    private void hideEmptyState() {
        emptyState.setVisible(false);
        emptyState.setManaged(false);
        requestsBox.setVisible(true);
        requestsBox.setManaged(true);
    }

    private void updateAvatar(User user) {
        if (user == null) {
            profileButton.setText("?");
            profileButton.setAccessibleText("Open profile");
            return;
        }
        String first = clean(user.getFirstName());
        String last = clean(user.getLastName());
        String fullName = (first + " " + last).trim();
        String initials = (first.isEmpty() ? "" : first.substring(0, 1))
                + (last.isEmpty() ? "" : last.substring(0, 1));
        profileButton.setText(initials.isEmpty() ? "?" : initials.toUpperCase(Locale.ROOT));
        profileButton.setAccessibleText(fullName.isEmpty() ? "Open profile" : "Open profile for " + fullName);
    }

    private void navigate(String page) {
        try {
            App.setRoot(page);
        } catch (IOException e) {
            showFeedback("The screen could not be opened. Please try again.", true);
        }
    }

    private void showFeedback(String message, boolean isError) {
        String text = clean(message);
        feedbackLabel.setText(text);
        feedbackLabel.getStyleClass().removeAll("requests-feedback", "admin-status-feedback");
        feedbackLabel.getStyleClass().add(isError ? "requests-feedback" : "admin-status-feedback");
        feedbackLabel.setVisible(!text.isEmpty());
        feedbackLabel.setManaged(!text.isEmpty());
    }

    private Label createLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    private Label createWrappingLabel(String text, String styleClass) {
        Label label = createLabel(text, styleClass);
        label.setWrapText(true);
        label.setMinWidth(0);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    private String clean(String text) {
        return text == null ? "" : text.trim();
    }
}
