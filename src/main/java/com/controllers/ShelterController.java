package com.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;

// Shelters screen preview. 
public class ShelterController {
    @FXML private TextField searchField;

    @FXML private void openShelter() {
        showPreview("Shelter details", "Shelter details are not connected yet.");
    }

    @FXML private void showNavPreview() {
        showPreview("Navigation", "Switching screens from the bottom bar is not connected yet.");
    }

    private void showPreview(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(searchField.getScene().getWindow());
        alert.setTitle("KTPeach");
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.showAndWait();
    }
}