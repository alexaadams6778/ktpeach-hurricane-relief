package com.controllers;

import java.io.IOException;
import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

/** Displays the signed-in resident's most recent saved request. */
public class RequestStatusController {
    @FXML private Label statusLabel, statusMessageLabel, descriptionLabel;
    @FXML private Label peopleLabel, petLabel, locationLabel;

    @FXML
    private void initialize() {
        HelpRequest request = HurricaneReliefSystem.getInstance().getLatestRequestForCurrentUser();
        if (request == null) {
            statusLabel.setText("No request selected");
            statusMessageLabel.setText("Create a request to see its details here.");
            descriptionLabel.setText("");
            peopleLabel.setText("");
            petLabel.setText("");
            locationLabel.setText("");
            return;
        }
        statusLabel.setText(request.getStatus() == null ? "Status unavailable" : request.getStatus().label);
        statusMessageLabel.setText(statusMessage(request));
        descriptionLabel.setText(request.getDescription());
        int people = request.getNumberOfPeople();
        int pets = request.getNumberOfPets();
        peopleLabel.setText(people + (people == 1 ? " person" : " people"));
        String petInfo = pets == 0 ? "No pets" : pets + (pets == 1 ? " pet" : " pets");
        if (pets > 0 && request.getPetInfo() != null && !request.getPetInfo().isBlank()) {
            petInfo += " · " + request.getPetInfo();
        }
        petLabel.setText(petInfo);
        locationLabel.setText(request.getLocation() == null ? "Location not provided" : request.getLocation().toString());
    }

    private String statusMessage(HelpRequest request) {
        if (request.getStatus() == null) return "No status update is available.";
        switch (request.getStatus()) {
            case OPEN: return "Your request is open and awaiting a volunteer.";
            case ASSIGNED: return "A volunteer has been assigned to your request.";
            case IN_PROGRESS: return "Support for your request is in progress.";
            case COMPLETE: return "Your request has been completed.";
            case CANCELLED: return "This request has been cancelled.";
            default: return "No status update is available.";
        }
    }

    @FXML
    private void goHome() throws IOException {
        App.setRoot("home");
    }
}
