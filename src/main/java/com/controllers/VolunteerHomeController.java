package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import java.util.stream.Collectors;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Skill;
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

/**
 * Controller for the volunteer home dashboard (`volunteer-home.fxml`).
 * Displays the signed-in volunteer's profile summary, recommended and open
 * help requests from {@link HurricaneReliefSystem}, and bottom-bar navigation.
 *
 * @author Nick Juneau
 */
public class VolunteerHomeController {
    @FXML private Label greetingLabel;
    @FXML private Label volunteerNameLabel;
    @FXML private Label specialtyLabel;
    @FXML private Label openCountLabel;
    @FXML private Label feedbackLabel;
    @FXML private Label emptyStateLabel;
    @FXML private Button profileButton;
    @FXML private VBox requestsBox;

    /**
     * Initializes the volunteer home view when loaded by JavaFX.
     */
    @FXML
    private void initialize() {
        refresh();
    }

    /**
     * Reloads the current volunteer's header details and open request cards.
     */
    @FXML
    public void refresh() {
        showFeedback("");
        requestsBox.getChildren().clear();
        openCountLabel.setText("0 open");
        setEmptyStateVisible(true);

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        if (!(user instanceof Volunteer)) {
            return;
        }

        Volunteer volunteer = (Volunteer) user;
        updateVolunteerHeader(volunteer);

        ArrayList<HelpRequest> requests = system.getRecommendedRequests(volunteer);
        openCountLabel.setText(requests.size() + " open");
        setEmptyStateVisible(requests.isEmpty());

        for (HelpRequest request : requests) {
            String explanation = system.getRecommendationExplanation(volunteer, request);
            if (isRecommended(explanation)) {
                requestsBox.getChildren().add(createRecommendedCard(request, explanation));
            } else {
                requestsBox.getChildren().add(createStandardCard(request));
            }
        }
    }

    /**
     * Opens the shelter map screen from the bottom navigation bar.
     */
    @FXML
    private void showMap() {
        try {
            App.openMap(null, "volunteer-home");
        } catch (IOException e) {
            showFeedback("The map could not be opened.");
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
            showFeedback("The shelters screen could not be opened.");
        }
    }

    /**
     * Opens the volunteer requests view when available, or shows safe feedback.
     */
    @FXML
    private void showRequests() {
        if (App.hasView("volunteer-requests")) {
            try {
                App.setRoot("volunteer-requests");
            } catch (IOException e) {
                showFeedback("The requests screen could not be opened.");
            }
        } else {
            showFeedback("Volunteer requests view is not available yet.");
        }
    }

    /**
     * Opens the profile view when available, or shows safe feedback.
     */
    @FXML
    private void showProfile() {
        if (App.hasView("profile")) {
            try {
                App.setRoot("profile");
            } catch (IOException e) {
                showFeedback("The profile screen could not be opened.");
            }
        } else {
            showFeedback("Profile view is not available yet.");
        }
    }

    /**
     * Updates the greeting, initials avatar, and specialty summary for a volunteer.
     *
     * @param volunteer the signed-in volunteer
     */
    private void updateVolunteerHeader(Volunteer volunteer) {
        String firstName = clean(volunteer.getFirstName());
        String lastName = clean(volunteer.getLastName());
        String fullName = (firstName + " " + lastName).trim();

        greetingLabel.setText(firstName.isEmpty() ? "Hi!" : "Hi, " + firstName + ".");
        volunteerNameLabel.setText(fullName.isEmpty() ? "Volunteer" : fullName + " · Volunteer");

        String initials = firstName.isEmpty() ? "" : firstName.substring(0, 1);
        if (!lastName.isEmpty()) {
            initials += lastName.substring(0, 1);
        }
        profileButton.setText(initials.isEmpty() ? "?" : initials.toUpperCase(Locale.ROOT));
        profileButton.setAccessibleText(fullName.isEmpty() ? "Open profile" : "Open profile for " + fullName);

        String specialty = "";
        if (volunteer.getSkills() != null) {
            specialty = volunteer.getSkills().stream()
                    .map(skill -> skill.label)
                    .collect(Collectors.joining(", "));
        }
        if (specialty.isEmpty()) {
            specialty = "Specialty not set";
        }
        String city = volunteer.getLocation() == null ? "" : clean(volunteer.getLocation().getCity());
        if (!city.isEmpty()) {
            specialty += " · " + city;
        }
        specialtyLabel.setText(specialty);
    }

    /**
     * Builds a highlighted card for a matching or nearby recommended request.
     *
     * @param request the open help request
     * @param explanation the recommendation explanation from the system facade
     * @return a clickable request card button
     */
    private Button createRecommendedCard(HelpRequest request, String explanation) {
        Label recommendedPill = createLabel("Recommended", "volunteer-recommended-badge");
        recommendedPill.setMaxWidth(Region.USE_PREF_SIZE);

        Label urgencyPill = createLabel(urgencyText(request), "volunteer-urgency-pill");
        urgencyPill.setMaxWidth(Region.USE_PREF_SIZE);
        if (isHighUrgency(request)) {
            urgencyPill.getStyleClass().add("volunteer-urgency-high");
        }

        Region pillSpacer = new Region();
        HBox.setHgrow(pillSpacer, Priority.ALWAYS);
        HBox badgeRow = new HBox(8, recommendedPill, pillSpacer, urgencyPill);
        badgeRow.setAlignment(Pos.CENTER_LEFT);
        badgeRow.setFillHeight(false);

        Label title = createWrappingLabel(authorName(request), "volunteer-card-title");
        Label support = createWrappingLabel(supportNeededTitle(request), "volunteer-card-support");
        Label meta = createWrappingLabel(groupAndCitySummary(request), "volunteer-card-meta");

        Label explanationLabel = createWrappingLabel(explanation, "volunteer-explanation-text");
        VBox explanationBox = new VBox(explanationLabel);
        explanationBox.getStyleClass().add("volunteer-explanation-box");

        Label viewLink = createLabel("View request", "volunteer-view-link");

        VBox content = new VBox(8, badgeRow, title, support, meta, explanationBox, viewLink);
        return createCardButton(request, content,
                authorName(request) + ". Recommended. " + supportNeededTitle(request)
                        + ". " + urgencyText(request) + ". View request.");
    }

    /**
     * Builds a compact card for an open request that is not currently highlighted.
     *
     * @param request the open help request
     * @return a clickable request card button
     */
    private Button createStandardCard(HelpRequest request) {
        Label title = createWrappingLabel(authorName(request), "volunteer-card-title");
        String support = shortSupportLabel(request);
        String details = groupAndCitySummary(request);
        String summary = details.isEmpty() ? support : support + " · " + details;
        Label meta = createWrappingLabel(summary, "volunteer-card-meta");

        String status = request.getStatus() == null ? Status.OPEN.label : request.getStatus().label;
        Label statusLine = createWrappingLabel(status + " · " + urgencyText(request),
                "volunteer-standard-status");

        VBox content = new VBox(5, title, meta, statusLine);
        return createCardButton(request, content,
                authorName(request) + ". " + summary + ". " + statusLine.getText() + ".");
    }

    /**
     * Wraps card content inside a full-width clickable button that selects the request.
     *
     * @param request the help request represented by the card
     * @param content the card body layout
     * @param accessibleText screen-reader description for the card button
     * @return the configured card button
     */
    private Button createCardButton(HelpRequest request, VBox content, String accessibleText) {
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
        card.setOnAction(event -> openRequest(request));
        return card;
    }

    /**
     * Selects a request in {@link HurricaneReliefSystem} and opens the volunteer
     * request details screen when available.
     *
     * @param request the help request to select and open
     */
    private void openRequest(HelpRequest request) {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        if (!system.viewRequest(request)) {
            showFeedback("This request is no longer available.");
            refresh();
            return;
        }
        if (App.hasView("volunteer-request-details")) {
            try {
                App.setRoot("volunteer-request-details");
            } catch (IOException e) {
                showFeedback("The request details screen could not be opened.");
            }
        } else {
            showFeedback("Selected request for " + authorName(request)
                    + ". Request details screen is not available yet.");
        }
    }

    /**
     * Determines whether a recommendation explanation indicates a recommended match.
     *
     * @param explanation the text returned by {@link HurricaneReliefSystem#getRecommendationExplanation}
     * @return true when the request matches volunteer skills or nearby location
     */
    private boolean isRecommended(String explanation) {
        return explanation != null && explanation.startsWith("Recommended:");
    }

    /**
     * Formats the family or author display title for a request card.
     *
     * @param request the help request
     * @return a readable family or author name
     */
    private String authorName(HelpRequest request) {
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
     * Formats the primary support-needed heading for recommended cards.
     *
     * @param request the help request
     * @return a concise support-needed heading
     */
    private String supportNeededTitle(HelpRequest request) {
        String skills = formatSkills(request);
        if (!skills.isEmpty()) {
            return skills + " needed";
        }
        return request.requiresMedicalStaff() ? "Medical support needed" : "General support needed";
    }

    /**
     * Formats the concise support label for standard cards.
     *
     * @param request the help request
     * @return the support label
     */
    private String shortSupportLabel(HelpRequest request) {
        String skills = formatSkills(request);
        if (!skills.isEmpty()) {
            return skills;
        }
        return request.requiresMedicalStaff() ? "Medical support" : "General support";
    }

    /**
     * Joins the needed skill labels for a help request.
     *
     * @param request the help request
     * @return the formatted skill list, or an empty string if none are listed
     */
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

    /**
     * Formats the people count, optional pet summary, and city for a request card.
     *
     * @param request the help request
     * @return the formatted summary text
     */
    private String groupAndCitySummary(HelpRequest request) {
        if (request == null) {
            return "";
        }
        ArrayList<String> parts = new ArrayList<>();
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

    /**
     * Formats the urgency pill label for a request.
     *
     * @param request the help request
     * @return the urgency text
     */
    private String urgencyText(HelpRequest request) {
        if (request == null || request.getUrgency() == null) {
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
        return request != null
                && (request.getUrgency() == Urgency.HIGH || request.getUrgency() == Urgency.CRITICAL);
    }

    /**
     * Shows or hides the empty-state message and request list container.
     *
     * @param visible true when there are zero open requests
     */
    private void setEmptyStateVisible(boolean visible) {
        emptyStateLabel.setVisible(visible);
        emptyStateLabel.setManaged(visible);
        requestsBox.setVisible(!visible);
        requestsBox.setManaged(!visible);
    }

    /**
     * Updates the inline feedback banner on the volunteer home screen.
     *
     * @param message the message to display, or blank to hide
     */
    private void showFeedback(String message) {
        String text = clean(message);
        feedbackLabel.setText(text);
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
     * Creates a wrapping styled label that constrains its width to its parent card.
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
     * @return the trimmed string, or an empty string if null
     */
    private String clean(String text) {
        return text == null ? "" : text.trim();
    }
}
