package com.controllers;

import java.io.IOException;
import java.util.Locale;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.User;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class HomeController {
    @FXML private Label greetingLabel, requestSummaryLabel;
    @FXML private Button profileButton;
    @FXML private VBox latestRequestCard;
    @FXML private Label requestStatusLabel, requestDescriptionLabel, requestCaptionLabel;
    @FXML private Label requestPeopleLabel, requestUrgencyLabel, requestLocationLabel;

    @FXML
    private void initialize() {
        refresh();
    }

    @FXML
    private void refresh() {
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        String name = user == null ? "" : (user.getFirstName() + " " + user.getLastName()).trim();
        greetingLabel.setText(name.isEmpty() ? "Hi!" : "Hi, " + name + ".");

        String initials = "?";
        if (!name.isEmpty()) {
            String[] parts = name.split("\\s+");
            initials = parts[0].substring(0, 1);
            if (parts.length > 1) initials += parts[parts.length - 1].substring(0, 1);
        }
        profileButton.setText(initials.toUpperCase(Locale.ROOT));
        profileButton.setAccessibleText(name.isEmpty() ? "Open profile" : "Open profile for " + name);

        HelpRequest request = system.getLatestRequestForCurrentUser();
        boolean found = request != null;
        latestRequestCard.setVisible(found);
        latestRequestCard.setManaged(found);
        requestSummaryLabel.setVisible(!found);
        requestSummaryLabel.setManaged(!found);
        if (!found) return;

        String categories = request.getCategories().isEmpty()
                ? request.getTopic() : RequestDisplayController.categories(request);
        requestCaptionLabel.setText(categories == null ? "MOST RECENT REQUEST" : "MOST RECENT REQUEST · " + categories);
        String description = request.getDescription() == null ? ""
                : request.getDescription().replaceAll("\\s+", " ").trim();
        requestDescriptionLabel.setText(description == null || description.isBlank() ? "Help request"
                : description.length() > 160 ? description.substring(0, 159) + "…" : description);
        requestStatusLabel.setText(request.getStatus() == null ? "Status unavailable" : request.getStatus().label);
        int people = request.getNumberOfPeople();
        int pets = request.getNumberOfPets();
        requestPeopleLabel.setText(people + (people == 1 ? " person" : " people")
                + " · " + pets + (pets == 1 ? " pet" : " pets"));
        requestUrgencyLabel.setText(request.getUrgency() == null ? "" : request.getUrgency().label + " urgency");

        Location location = request.getLocation();
        String city = location == null || location.getCity() == null ? "" : location.getCity().trim();
        String state = location == null || location.getState() == null ? "" : location.getState().trim();
        String area = city.isEmpty() ? state : state.isEmpty() ? city : city + ", " + state;
        requestLocationLabel.setText(area.isEmpty() ? "Location not provided" : area);
    }

    @FXML
    private void showCreateRequest() throws IOException {
        App.setRoot("createRequest");
    }

    @FXML
    private void showMap() throws IOException {
        App.openMap(null, "home");
    }

    @FXML
    private void showShelters() throws IOException {
        App.setRoot("shelters");
    }

    @FXML
    private void showRequestStatus() throws IOException {
        if (HurricaneReliefSystem.getInstance().getLatestRequestForCurrentUser() != null) {
            HurricaneReliefSystem.getInstance().viewOwnRequest(
                    HurricaneReliefSystem.getInstance().getLatestRequestForCurrentUser().getRequestID());
            App.setRoot("request-status");
        } else {
            refresh();
        }
    }
    @FXML private void showRequests() throws IOException { App.setRoot("requests"); }
}
