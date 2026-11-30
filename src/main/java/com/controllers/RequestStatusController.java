package com.controllers;

import java.io.IOException;

import com.model.HelpRequest;
import com.model.HurricaneReliefSystem;
import com.relief.App;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

/**
 * Displays the status and key details of the resident's most recent request.
 */
public class RequestStatusController {
    @FXML
    private Label statusLabel;

    @FXML
    private Label descriptionLabel;

    @FXML
    private Label peopleLabel;

    @FXML
    private Label petLabel;

    @FXML
    private Label locationLabel;

    /**
     * Loads the saved request details when the screen opens.
     */
    @FXML
    private void initialize() {
        HelpRequest request = HurricaneReliefSystem.getInstance()
                .getCurrentRequest();

        if (request == null) {
            statusLabel.setText("No request selected");
            return;
        }

        statusLabel.setText(request.getStatus().label
                + " · Finding a volunteer");

        descriptionLabel.setText(request.getDescription());

        peopleLabel.setText(request.getNumberOfPeople()
                + (request.getNumberOfPeople() == 1
                ? " person" : " people"));

        String pets = request.getNumberOfPets() == 0
                ? "No pets"
                : request.getNumberOfPets()
                + (request.getNumberOfPets() == 1 ? " pet" : " pets");

        if (!request.getPetInfo().isBlank()) {
            pets += " · " + request.getPetInfo();
        }

        petLabel.setText(pets);
        locationLabel.setText(request.getLocation().toString());
    }

    /**
     * Returns the resident to the home dashboard.
     *
     * @throws IOException when the home screen cannot be loaded
     */
    @FXML
    private void goHome() throws IOException {
        App.setRoot("home");
    }
}