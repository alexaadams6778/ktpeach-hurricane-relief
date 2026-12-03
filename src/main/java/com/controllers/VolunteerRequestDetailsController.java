package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import java.util.stream.Collectors;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Shelter;
import com.model.Skill;
import com.model.Status;
import com.model.Urgency;
import com.model.User;
import com.model.Volunteer;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Controller for the volunteer request details screen ({@code volunteer-request-details.fxml}).
 * Displays full details for the selected {@link HelpRequest}, recommends a matching
 * {@link Shelter} from {@link HurricaneReliefSystem}, and lets a qualified volunteer
 * accept the request.
 *
 * @author Nick Juneau
 */
public class VolunteerRequestDetailsController {

    @FXML private Button profileButton;
    @FXML private Button acceptButton;
    @FXML private Label headerSubtitleLabel;
    @FXML private Label feedbackLabel;
    @FXML private Label statusBadgeLabel;
    @FXML private Label urgencyBadgeLabel;
    @FXML private Label familyTitleLabel;
    @FXML private Label supportTitleLabel;
    @FXML private Label peopleLabel;
    @FXML private Label petLabel;
    @FXML private Label pickupTitleLabel;
    @FXML private Label pickupAddressLabel;
    @FXML private Label notesLabel;
    @FXML private Label shelterNameLabel;
    @FXML private Label shelterMetaLabel;
    @FXML private Label acceptButtonLabel;
    @FXML private VBox detailContent;

    /**
     * Initializes the request details view from the currently selected request
     * in {@link HurricaneReliefSystem}.
     */
    @FXML
    private void initialize() {
        showFeedback("", false);

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        updateAvatar(currentUser);

        HelpRequest request = system.getCurrentRequest();
        if (request == null) {
            headerSubtitleLabel.setText("No request selected");
            detailContent.setVisible(false);
            detailContent.setManaged(false);
            showFeedback("Choose a request from Volunteer Home to view its details.", true);
            return;
        }

        detailContent.setVisible(true);
        detailContent.setManaged(true);
        populateRequestDetails(system, currentUser, request);
    }

    /**
     * Attempts to assign the currently viewed request to the signed-in volunteer.
     */
    @FXML
    private void acceptRequest() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User currentUser = system.getCurrentUser();
        HelpRequest request = system.getCurrentRequest();

        if (!(currentUser instanceof Volunteer)) {
            showFeedback("Only volunteers can accept relief requests.", true);
            return;
        }
        if (request == null) {
            showFeedback("No request is currently selected.", true);
            return;
        }

        Volunteer volunteer = (Volunteer) currentUser;
        if (system.volunteer(volunteer, request)) {
            if (App.hasView("volunteer-assignment")) {
                try {
                    App.setRoot("volunteer-assignment");
                    return;
                } catch (IOException e) {
                    showFeedback("Request accepted, but the assignment screen could not be opened.", false);
                }
            } else {
                showFeedback("Request accepted. You are now assigned to " + familyTitle(request) + ".", false);
            }
            statusBadgeLabel.setText(statusBadgeText(request));
            updateAcceptButton(volunteer, request);
            return;
        }

        showFeedback(explainAcceptFailure(volunteer, request), true);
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
     * Opens the volunteer requests view when available, or displays inline feedback.
     */
    @FXML
    private void showRequests() {
        if (App.hasView("volunteer-requests")) {
            navigate("volunteer-requests");
        } else {
            showFeedback("Volunteer requests view is not available yet.", false);
        }
    }

    /**
     * Opens the shelter map screen from the bottom navigation bar.
     */
    @FXML
    private void showMap() {
        try {
            App.openMap(null, "volunteer-request-details");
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
     * Populates all request details, badges, pickup address, notes, recommended
     * shelter card, and action button state.
     *
     * @param system the system facade
     * @param currentUser the signed-in user
     * @param request the selected help request
     */
    private void populateRequestDetails(HurricaneReliefSystem system, User currentUser, HelpRequest request) {
        String family = familyTitle(request);
        String cityState = cityStateText(request.getLocation());
        headerSubtitleLabel.setText(cityState.isEmpty() ? family : family + " · " + cityState);

        statusBadgeLabel.setText(statusBadgeText(request));
        urgencyBadgeLabel.setText(urgencyText(request));
        urgencyBadgeLabel.getStyleClass().remove("volunteer-urgency-high");
        if (isHighUrgency(request)) {
            urgencyBadgeLabel.getStyleClass().add("volunteer-urgency-high");
        }

        familyTitleLabel.setText(family);
        supportTitleLabel.setText(supportNeededTitle(request));

        int people = request.getNumberOfPeople();
        peopleLabel.setText(people + (people == 1 ? " person" : " people"));
        petLabel.setText(petSummary(request));

        String city = request.getLocation() == null ? "" : clean(request.getLocation().getCity());
        pickupTitleLabel.setText(city.isEmpty() ? "Pickup" : "Pickup · " + city);
        pickupAddressLabel.setText(pickupAddressText(request));

        String description = clean(request.getDescription());
        notesLabel.setText(description.isEmpty() ? "No additional notes provided." : description);

        populateRecommendedShelter(system.getRecommendedShelter(request));
        updateAcceptButton(currentUser, request);
    }

    /**
     * Populates the recommended shelter summary card.
     *
     * @param shelter the recommended shelter, or null if none match
     */
    private void populateRecommendedShelter(Shelter shelter) {
        if (shelter == null) {
            shelterNameLabel.setText("No matching shelter found");
            shelterMetaLabel.setText("No open shelters currently match this group's requirements.");
            return;
        }

        String name = clean(shelter.getName());
        shelterNameLabel.setText(name.isEmpty() ? "Recommended shelter" : name);

        ArrayList<String> details = new ArrayList<>();
        int spaces = Math.max(0, shelter.getAvailableSpaces());
        details.add(spaces + (spaces == 1 ? " space" : " spaces"));
        details.add(shelter.getAllowsPets() ? "Pets allowed" : "No pets");
        if (shelter.hasMedicalStaff()) {
            details.add("Medical staff");
        }
        shelterMetaLabel.setText(String.join(" · ", details));
    }

    /**
     * Updates the enabled state and label of the "Accept request" button.
     *
     * @param currentUser the signed-in user
     * @param request the viewed help request
     */
    private void updateAcceptButton(User currentUser, HelpRequest request) {
        if (request.getStatus() == Status.OPEN) {
            acceptButton.setDisable(false);
            acceptButtonLabel.setText("Accept request");
            acceptButton.setAccessibleText("Accept request for " + familyTitle(request));
            return;
        }

        acceptButton.setDisable(true);
        User assigned = request.getAssignedVolunteer();
        if (assigned != null && currentUser != null && assigned.getUserID() != null
                && assigned.getUserID().equals(currentUser.getUserID())) {
            acceptButtonLabel.setText("Request accepted");
        } else {
            acceptButtonLabel.setText("Request unavailable");
        }
    }

    /**
     * Builds a clear explanation when a volunteer cannot accept the selected request.
     *
     * @param volunteer the signed-in volunteer
     * @param request the selected help request
     * @return an inline explanation message
     */
    private String explainAcceptFailure(Volunteer volunteer, HelpRequest request) {
        if (request.getStatus() != Status.OPEN) {
            return "This request is no longer open.";
        }
        if (!volunteer.isAvailable()) {
            return "You already have an active assignment. Complete it before accepting another request.";
        }
        if (request.requiresCertification() && volunteer.getCertifications().isEmpty()) {
            return "This request requires a certified volunteer.";
        }
        if (request.getNeededSkills() != null && !volunteer.getSkills().containsAll(request.getNeededSkills())) {
            String missing = request.getNeededSkills().stream()
                    .filter(skill -> skill != null && !volunteer.getSkills().contains(skill))
                    .map(skill -> skill.label)
                    .collect(Collectors.joining(", "));
            if (!missing.isEmpty()) {
                return "This request requires skills not listed on your profile: " + missing + ".";
            }
        }
        return "This request could not be accepted.";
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
        String fullName = (first + " " + last).trim();
        profileButton.setAccessibleText(fullName.isEmpty() ? "Open profile" : "Open profile for " + fullName);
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
     * @param message the feedback message, or blank to hide
     * @param isError true for warning/error styling, false for confirmation styling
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
     * Formats the status badge text for a request.
     *
     * @param request the help request
     * @return the status badge text
     */
    private String statusBadgeText(HelpRequest request) {
        Status status = request.getStatus();
        if (status == null || status == Status.OPEN) {
            return "Open request";
        }
        return status.label;
    }

    /**
     * Formats the urgency badge text for a request.
     *
     * @param request the help request
     * @return the urgency badge text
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
     * Formats the family or requester display title.
     *
     * @param request the help request
     * @return a readable family or author title
     */
    private String familyTitle(HelpRequest request) {
        if (request.getAuthor() == null) {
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
     * Formats the primary support-needed subtitle beneath the family title.
     *
     * @param request the help request
     * @return a concise support-needed label
     */
    private String supportNeededTitle(HelpRequest request) {
        if (!request.getCategories().isEmpty()) {
            return RequestDisplayController.support(request) + " needed";
        }
        String skills = "";
        if (request.getNeededSkills() != null && !request.getNeededSkills().isEmpty()) {
            skills = request.getNeededSkills().stream()
                    .filter(skill -> skill != null)
                    .map(skill -> skill.label)
                    .collect(Collectors.joining(" · "));
        }
        if (!skills.isEmpty()) {
            return skills + " needed";
        }
        return request.requiresMedicalStaff() ? "Medical support needed" : "General support needed";
    }

    /**
     * Formats the pet summary value for the details card.
     *
     * @param request the help request
     * @return the pet name/type, count, or {@code "None"}
     */
    private String petSummary(HelpRequest request) {
        int pets = request.getNumberOfPets();
        if (pets <= 0) {
            return "None";
        }
        String petInfo = clean(request.getPetInfo());
        if (!petInfo.isEmpty()) {
            return petInfo;
        }
        return pets + (pets == 1 ? " pet" : " pets");
    }

    /**
     * Formats the multi-line pickup address for the pickup card.
     *
     * @param request the help request
     * @return the formatted pickup address text
     */
    private String pickupAddressText(HelpRequest request) {
        Location location = request.getLocation();
        if (location == null) {
            return "Location not provided";
        }
        String street = clean(location.getAddress());
        String lastName = request.getAuthor() == null ? "" : clean(request.getAuthor().getLastName());
        String line1 = "";
        if (!street.isEmpty()) {
            line1 = lastName.isEmpty() ? street : lastName + " home · " + street;
        }
        String line2 = cityStateZipText(location);

        if (!line1.isEmpty() && !line2.isEmpty()) {
            return line1 + "\n" + line2;
        }
        if (!line1.isEmpty()) {
            return line1;
        }
        return line2.isEmpty() ? "Location not provided" : line2;
    }

    /**
     * Formats city and state for the header subtitle.
     *
     * @param location the request location
     * @return {@code "City, ST"}, or whichever part is available
     */
    private String cityStateText(Location location) {
        if (location == null) {
            return "";
        }
        String city = clean(location.getCity());
        String state = clean(location.getState());
        if (!city.isEmpty() && !state.isEmpty()) {
            return city + ", " + state;
        }
        return !city.isEmpty() ? city : state;
    }

    /**
     * Formats city, state, and ZIP code for the address card.
     *
     * @param location the request location
     * @return formatted city, state, and ZIP line
     */
    private String cityStateZipText(Location location) {
        String cityState = cityStateText(location);
        String zip = clean(location.getZipCode());
        if (!cityState.isEmpty() && !zip.isEmpty()) {
            return cityState + " " + zip;
        }
        return !cityState.isEmpty() ? cityState : zip;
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
