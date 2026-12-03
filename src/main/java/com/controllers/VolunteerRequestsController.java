package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import java.util.stream.Collectors;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Shelter;
import com.model.Status;
import com.model.Urgency;
import com.model.User;
import com.model.Volunteer;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Controller for the volunteer requests screen ({@code volunteer-requests.fxml}).
 * Displays the signed-in volunteer's active assignment banner, assigned request
 * history, and ranked open help requests with status and match filtering.
 *
 * @author Nick Juneau
 */
public class VolunteerRequestsController {

    private enum FilterMode {
        ALL, OPEN, MATCHED, MINE
    }

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private Label countLabel;
    @FXML private Label feedbackLabel;
    @FXML private Label emptyTitleLabel;
    @FXML private Label emptyDetailLabel;
    @FXML private Label activeTitleLabel;
    @FXML private Label activeMetaLabel;
    @FXML private Button profileButton;
    @FXML private Button openAssignmentButton;
    @FXML private ToggleButton allFilter;
    @FXML private ToggleButton openFilter;
    @FXML private ToggleButton matchedFilter;
    @FXML private ToggleButton mineFilter;
    @FXML private VBox activeAssignmentBanner;
    @FXML private VBox emptyState;
    @FXML private VBox requestsBox;

    private FilterMode currentFilter = FilterMode.ALL;
    private HelpRequest activeAssignment;

    /**
     * Initializes the volunteer requests view when loaded by JavaFX.
     */
    @FXML
    private void initialize() {
        currentFilter = FilterMode.ALL;
        updateFilterButtons();
        refresh();
    }

    /**
     * Reloads the volunteer header, active assignment banner, and filtered
     * request cards from {@link HurricaneReliefSystem}.
     */
    @FXML
    public void refresh() {
        refreshInternal(true);
    }

    /**
     * Shows both assigned requests and open requests.
     */
    @FXML
    private void selectAllFilter() {
        currentFilter = FilterMode.ALL;
        applyFilters();
    }

    /**
     * Filters the list to open requests awaiting a volunteer.
     */
    @FXML
    private void selectOpenFilter() {
        currentFilter = FilterMode.OPEN;
        applyFilters();
    }

    /**
     * Filters the list to open requests matching the volunteer's skills or area.
     */
    @FXML
    private void selectMatchedFilter() {
        currentFilter = FilterMode.MATCHED;
        applyFilters();
    }

    /**
     * Filters the list to requests assigned to the current volunteer.
     */
    @FXML
    private void selectMineFilter() {
        currentFilter = FilterMode.MINE;
        applyFilters();
    }

    /**
     * Opens the volunteer's active assignment screen.
     */
    @FXML
    private void openActiveAssignment() {
        if (activeAssignment == null) {
            showFeedback("You do not have an active assignment right now.", true);
            return;
        }
        openAssignment(activeAssignment);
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
            App.openMap(null, "volunteer-requests");
        } catch (IOException e) {
            showFeedback("The map could not be opened.", true);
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
     * Re-applies the active filter pill without clearing existing feedback.
     */
    private void applyFilters() {
        updateFilterButtons();
        refreshInternal(false);
    }

    /**
     * Reloads volunteer data and renders the active banner and filtered cards.
     *
     * @param clearFeedback true to clear any visible feedback message
     */
    private void refreshInternal(boolean clearFeedback) {
        if (clearFeedback) {
            showFeedback("", false);
        }
        requestsBox.getChildren().clear();
        activeAssignment = null;
        setActiveBannerVisible(false);

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        updateAvatar(user);

        if (user == null) {
            titleLabel.setText("Relief requests");
            subtitleLabel.setText("Sign in as a volunteer to browse and accept requests.");
            countLabel.setText("0 open");
            showEmptyState("Sign in required", "Log in with a volunteer account to view assignments and open requests.");
            return;
        }

        if (!(user instanceof Volunteer)) {
            titleLabel.setText("Relief requests");
            subtitleLabel.setText("Volunteer access required.");
            countLabel.setText("0 open");
            showEmptyState("Volunteer view", "Sign in with a volunteer account to browse open requests and track assignments.");
            return;
        }

        Volunteer volunteer = (Volunteer) user;
        titleLabel.setText("Relief requests");
        subtitleLabel.setText(buildSubtitle(volunteer));

        activeAssignment = system.getActiveAssignmentForCurrentVolunteer();
        updateActiveBanner(system, activeAssignment);

        ArrayList<HelpRequest> assignedRequests = system.getRequestsForVolunteer(volunteer);
        ArrayList<HelpRequest> openRequests = system.getRecommendedRequests(volunteer);
        ArrayList<HelpRequest> matchedRequests = filterMatchedRequests(system, volunteer, openRequests);

        ArrayList<Button> cards = buildFilteredCards(system, volunteer, assignedRequests, openRequests, matchedRequests);
        updateCountLabel(assignedRequests, openRequests, cards.size());

        if (cards.isEmpty()) {
            showEmptyStateForFilter(assignedRequests.isEmpty(), openRequests.isEmpty());
            return;
        }

        hideEmptyState();
        requestsBox.getChildren().addAll(cards);
    }

    /**
     * Collects open requests that match the volunteer's skills or nearby city.
     *
     * @param system the system facade
     * @param volunteer the signed-in volunteer
     * @param openRequests all ranked open requests
     * @return the recommended open requests
     */
    private ArrayList<HelpRequest> filterMatchedRequests(HurricaneReliefSystem system, Volunteer volunteer,
            ArrayList<HelpRequest> openRequests) {
        ArrayList<HelpRequest> matched = new ArrayList<HelpRequest>();
        for (HelpRequest request : openRequests) {
            String explanation = system.getRecommendationExplanation(volunteer, request);
            if (isRecommended(explanation)) {
                matched.add(request);
            }
        }
        return matched;
    }

    /**
     * Builds the card list matching the currently selected filter pill.
     *
     * @param system the system facade
     * @param volunteer the signed-in volunteer
     * @param assignedRequests requests assigned to the volunteer
     * @param openRequests all open requests ranked by recommendation
     * @param matchedRequests open requests matching the volunteer's skills or area
     * @return the ordered list of clickable request cards
     */
    private ArrayList<Button> buildFilteredCards(HurricaneReliefSystem system, Volunteer volunteer,
            ArrayList<HelpRequest> assignedRequests, ArrayList<HelpRequest> openRequests,
            ArrayList<HelpRequest> matchedRequests) {
        ArrayList<Button> cards = new ArrayList<Button>();
        if (currentFilter == FilterMode.ALL || currentFilter == FilterMode.MINE) {
            for (HelpRequest request : assignedRequests) {
                cards.add(createAssignedCard(system, request));
            }
        }
        if (currentFilter == FilterMode.ALL || currentFilter == FilterMode.OPEN) {
            for (HelpRequest request : openRequests) {
                String explanation = system.getRecommendationExplanation(volunteer, request);
                cards.add(createOpenCard(request, explanation, isRecommended(explanation)));
            }
        } else if (currentFilter == FilterMode.MATCHED) {
            for (HelpRequest request : matchedRequests) {
                String explanation = system.getRecommendationExplanation(volunteer, request);
                cards.add(createOpenCard(request, explanation, true));
            }
        }
        return cards;
    }

    /**
     * Updates the top active assignment banner when the volunteer has an active task.
     *
     * @param system the system facade
     * @param request the volunteer's active assignment, or null
     */
    private void updateActiveBanner(HurricaneReliefSystem system, HelpRequest request) {
        if (request == null) {
            setActiveBannerVisible(false);
            return;
        }
        activeTitleLabel.setText(familyDisplayName(request) + " · " + statusText(request));
        ArrayList<String> details = new ArrayList<String>();
        String group = groupAndCitySummary(request);
        if (!group.isEmpty()) {
            details.add(group);
        }
        Shelter shelter = request.getSelectedShelter() != null
                ? request.getSelectedShelter()
                : system.getRecommendedShelter(request);
        if (shelter != null && !clean(shelter.getName()).isEmpty()) {
            details.add(clean(shelter.getName()));
        }
        activeMetaLabel.setText(details.isEmpty() ? "Tap below to view your route and status." : String.join(" · ", details));
        openAssignmentButton.setAccessibleText("Open active assignment for " + familyDisplayName(request));
        setActiveBannerVisible(true);
    }

    /**
     * Builds a card representing a request assigned to the current volunteer.
     *
     * @param system the system facade
     * @param request the assigned help request
     * @return a clickable card button
     */
    private Button createAssignedCard(HurricaneReliefSystem system, HelpRequest request) {
        boolean active = request.isActiveAssignment();
        String badgeText = active ? statusText(request) + " · Yours" : statusText(request);
        Label statusPill = createLabel(badgeText, active ? "volunteer-assigned-badge" : "volunteer-recommended-badge");
        statusPill.setMaxWidth(Region.USE_PREF_SIZE);

        Label urgencyPill = createUrgencyPill(request);
        HBox badgeRow = createBadgeRow(statusPill, urgencyPill);

        HBox titleRow = createTitleRow(request);
        Label support = createWrappingLabel(supportNeededTitle(request), "volunteer-card-support");
        Label meta = createWrappingLabel(groupAndCitySummary(request), "volunteer-card-meta");

        Shelter destination = request.getSelectedShelter() != null
                ? request.getSelectedShelter()
                : system.getRecommendedShelter(request);
        String destinationText = destination == null || clean(destination.getName()).isEmpty()
                ? "Destination: Coordinate directly with resident"
                : "Destination: " + clean(destination.getName());
        Label destinationLabel = createWrappingLabel(destinationText, "volunteer-card-meta");

        String actionText = active ? "Open assignment  →" : "View details  →";
        Label actionLink = createLabel(actionText, "volunteer-view-link");

        VBox content = new VBox(8, badgeRow, titleRow, support, meta, destinationLabel, actionLink);
        Button card = createCardButton(content,
                familyDisplayName(request) + ". " + badgeText + ". " + supportNeededTitle(request) + ".");
        card.setOnAction(event -> {
            if (active) {
                openAssignment(request);
            } else {
                openRequestDetails(request);
            }
        });
        return card;
    }

    /**
     * Builds a card representing an open request in the system.
     *
     * @param request the open help request
     * @param explanation the recommendation explanation from the system facade
     * @param recommended true if the request matches the volunteer's skills or area
     * @return a clickable card button
     */
    private Button createOpenCard(HelpRequest request, String explanation, boolean recommended) {
        Label badge = createLabel(
                recommended ? "Recommended" : "Open",
                recommended ? "volunteer-recommended-badge" : "volunteer-open-badge");
        badge.setMaxWidth(Region.USE_PREF_SIZE);

        Label urgencyPill = createUrgencyPill(request);
        HBox badgeRow = createBadgeRow(badge, urgencyPill);

        HBox titleRow = createTitleRow(request);
        Label support = createWrappingLabel(supportNeededTitle(request), "volunteer-card-support");
        Label meta = createWrappingLabel(groupAndCitySummary(request), "volunteer-card-meta");
        Label actionLink = createLabel("View request  →", "volunteer-view-link");

        VBox content;
        if (recommended) {
            Label explanationLabel = createWrappingLabel(explanation, "volunteer-explanation-text");
            VBox explanationBox = new VBox(explanationLabel);
            explanationBox.getStyleClass().add("volunteer-explanation-box");
            content = new VBox(8, badgeRow, titleRow, support, meta, explanationBox, actionLink);
        } else {
            content = new VBox(8, badgeRow, titleRow, support, meta, actionLink);
        }

        Button card = createCardButton(content,
                familyDisplayName(request) + ". " + (recommended ? "Recommended. " : "Open. ")
                        + supportNeededTitle(request) + ". " + urgencyText(request) + ".");
        card.setOnAction(event -> openRequestDetails(request));
        return card;
    }

    /**
     * Selects a request in {@link HurricaneReliefSystem} and opens the request details screen.
     *
     * @param request the help request to inspect
     */
    private void openRequestDetails(HelpRequest request) {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        if (!system.viewRequest(request)) {
            showFeedback("This request is no longer available.", true);
            refreshInternal(false);
            return;
        }
        if (App.hasView("volunteer-request-details")) {
            navigate("volunteer-request-details");
        } else {
            showFeedback("Request details screen is not available yet.", false);
        }
    }

    /**
     * Selects an assigned request and opens the volunteer assignment screen.
     *
     * @param request the volunteer's active assignment
     */
    private void openAssignment(HelpRequest request) {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        if (!system.viewRequest(request)) {
            showFeedback("This assignment is no longer available.", true);
            refreshInternal(false);
            return;
        }
        if (App.hasView("volunteer-assignment")) {
            navigate("volunteer-assignment");
        } else {
            showFeedback("Assignment screen is not available yet.", false);
        }
    }

    /**
     * Updates the header count summary with visible, active, and open counts.
     *
     * @param assignedRequests all requests assigned to the volunteer
     * @param openRequests all open requests in the system
     * @param shownCount number of cards rendered under the active filter
     */
    private void updateCountLabel(ArrayList<HelpRequest> assignedRequests,
            ArrayList<HelpRequest> openRequests, int shownCount) {
        int activeCount = 0;
        for (HelpRequest request : assignedRequests) {
            if (request != null && request.isActiveAssignment()) {
                activeCount++;
            }
        }
        countLabel.setText(shownCount + " shown · " + activeCount + " active · " + openRequests.size() + " open");
    }

    /**
     * Shows a tailored empty state message for the currently selected filter.
     *
     * @param noAssigned true if the volunteer has no assigned requests
     * @param noOpen true if there are no open requests in the system
     */
    private void showEmptyStateForFilter(boolean noAssigned, boolean noOpen) {
        switch (currentFilter) {
            case MINE:
                showEmptyState("No assigned requests",
                        "Accept an open request to view your active route and past assignments here.");
                break;
            case MATCHED:
                showEmptyState("No matched requests",
                        noOpen ? "There are no open relief requests right now."
                                : "No open requests currently match your specialty skills or city.");
                break;
            case OPEN:
                showEmptyState("No open requests",
                        "New community relief requests will appear here once submitted.");
                break;
            case ALL:
            default:
                showEmptyState(noAssigned && noOpen ? "No relief requests yet" : "No matching requests",
                        "New relief requests and your accepted assignments will appear here.");
                break;
        }
    }

    /**
     * Builds the header subtitle showing the volunteer's skills and city.
     *
     * @param volunteer the signed-in volunteer
     * @return the formatted subtitle text
     */
    private String buildSubtitle(Volunteer volunteer) {
        String skills = "";
        if (volunteer.getSkills() != null && !volunteer.getSkills().isEmpty()) {
            skills = volunteer.getSkills().stream()
                    .filter(skill -> skill != null)
                    .map(skill -> skill.label)
                    .collect(Collectors.joining(", "));
        }
        String city = volunteer.getLocation() == null ? "" : clean(volunteer.getLocation().getCity());
        if (!skills.isEmpty() && !city.isEmpty()) {
            return skills + " · " + city + " · Browse open requests or track your tasks.";
        }
        if (!skills.isEmpty()) {
            return skills + " · Browse open requests or track your tasks.";
        }
        if (!city.isEmpty()) {
            return city + " · Browse open requests or track your tasks.";
        }
        return "Browse open requests or track your assignments.";
    }

    private HBox createBadgeRow(Label leftBadge, Label rightBadge) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(8, leftBadge, spacer, rightBadge);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setFillHeight(false);
        return row;
    }

    private HBox createTitleRow(HelpRequest request) {
        Label familyLabel = createWrappingLabel(familyDisplayName(request), "volunteer-card-title");
        Label refLabel = createLabel("#" + RequestDisplayController.id(request), "requests-card-reference");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(8, familyLabel, spacer, refLabel);
        row.setAlignment(Pos.BASELINE_LEFT);
        return row;
    }

    private Label createUrgencyPill(HelpRequest request) {
        Label urgencyPill = createLabel(urgencyText(request), "volunteer-urgency-pill");
        urgencyPill.setMaxWidth(Region.USE_PREF_SIZE);
        if (isHighUrgency(request)) {
            urgencyPill.getStyleClass().add("volunteer-urgency-high");
        }
        return urgencyPill;
    }

    private Button createCardButton(VBox content, String accessibleText) {
        Button card = new Button();
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMinWidth(0);
        card.setMinHeight(Region.USE_PREF_SIZE);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("volunteer-request-card");

        content.prefWidthProperty().bind(card.widthProperty().subtract(30));
        card.setGraphic(content);
        card.setAccessibleText(accessibleText);
        return card;
    }

    private boolean isRecommended(String explanation) {
        return explanation != null && explanation.startsWith("Recommended:");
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

    private String supportNeededTitle(HelpRequest request) {
        String skills = formatSkills(request);
        if (!skills.isEmpty()) {
            return skills + " needed";
        }
        return request.requiresMedicalStaff() ? "Medical support needed" : "General support needed";
    }

    private String formatSkills(HelpRequest request) {
        if (request != null && !request.getCategories().isEmpty()) {
            return RequestDisplayController.support(request);
        }
        if (request == null || request.getNeededSkills() == null || request.getNeededSkills().isEmpty()) {
            return "";
        }
        return request.getNeededSkills().stream()
                .filter(skill -> skill != null)
                .map(skill -> skill.label)
                .collect(Collectors.joining(" · "));
    }

    private String groupAndCitySummary(HelpRequest request) {
        if (request == null) {
            return "";
        }
        ArrayList<String> parts = new ArrayList<String>();
        int people = request.getNumberOfPeople();
        parts.add(people + (people == 1 ? " person" : " people"));

        int pets = request.getNumberOfPets();
        if (pets > 0) {
            String petInfo = clean(request.getPetInfo());
            parts.add(petInfo.isEmpty() ? pets + (pets == 1 ? " pet" : " pets") : petInfo);
        }

        Location location = request.getLocation();
        String city = location == null ? "" : clean(location.getCity());
        if (!city.isEmpty()) {
            parts.add(city);
        }
        return String.join(" · ", parts);
    }

    private String statusText(HelpRequest request) {
        return request == null || request.getStatus() == null ? Status.OPEN.label : request.getStatus().label;
    }

    private String urgencyText(HelpRequest request) {
        if (request == null || request.getUrgency() == null) {
            return "Urgency not set";
        }
        return request.getUrgency().label + " urgency";
    }

    private boolean isHighUrgency(HelpRequest request) {
        return request != null
                && (request.getUrgency() == Urgency.HIGH || request.getUrgency() == Urgency.CRITICAL);
    }

    private void updateFilterButtons() {
        allFilter.setSelected(currentFilter == FilterMode.ALL);
        openFilter.setSelected(currentFilter == FilterMode.OPEN);
        matchedFilter.setSelected(currentFilter == FilterMode.MATCHED);
        mineFilter.setSelected(currentFilter == FilterMode.MINE);
    }

    private void setActiveBannerVisible(boolean visible) {
        activeAssignmentBanner.setVisible(visible);
        activeAssignmentBanner.setManaged(visible);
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
