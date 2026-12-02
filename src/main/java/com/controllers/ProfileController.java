package com.controllers;

import java.io.IOException;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Resident profile screen preview. Saving profile changes is not wired yet. */
public class ProfileController {
    @FXML private VBox profileView, editContactView, editLocationView, contactsView, addContactView, editMedicalView;
    @FXML private VBox editTitleBox;
    @FXML private HBox identityRow, bottomNav;
    @FXML private Button backButton;
    @FXML private Label editTitleLabel, editSubtitleLabel;
    @FXML private FlowPane medicalTags;
    @FXML private TextField newMedicalField;

    @FXML private void showEditContact() {
        showView(editContactView, "Contact info", "How volunteers and shelters can reach you.");
    }

    @FXML private void showEditLocation() {
        showView(editLocationView, "Home location", "Used to suggest nearby shelters and fill in new requests.");
    }

    @FXML private void showContacts() {
        showView(contactsView, "Emergency contacts", "People we can reach if we can't reach you.");
    }

    @FXML private void showAddContact() {
        showView(addContactView, "Add emergency contact", "Someone we can reach if we can't reach you.");
    }

    @FXML private void showEditMedical() {
        showView(editMedicalView, "Medical info", "Shared only with volunteers assigned to your request.");
    }

    @FXML private void backToProfile() {
        showView(profileView, "", "");
    }

    @FXML private void addMedical() {
        String text = newMedicalField.getText().trim();
        if (!text.isEmpty()) {
            Label tag = new Label(text);
            tag.getStyleClass().add("profile-tag");
            medicalTags.getChildren().add(tag);
            newMedicalField.clear();
        }
    }

    @FXML private void removeContact() {
        showPreview("Remove contact", "Removing emergency contacts is not connected yet.");
    }

    @FXML private void logOut() {
        if (confirm("Log out?", "You'll need your email and password to log back in. Your requests stay saved.")) {
            showPreview("Log out", "Logging out is not connected yet.");
        }
    }

    @FXML private void requestDeletion() {
        if (confirm("Request account deletion?",
                "An admin will review your request and delete your account and its information. "
                + "Open help requests will be cancelled. This can't be undone.")) {
            showPreview("Request account deletion", "Account deletion requests are not connected yet.");
        }
    }

    @FXML private void goHome() throws IOException {
        App.setRoot("home");
    }

    @FXML private void goShelters() throws IOException {
        App.setRoot("shelters");
    }

    @FXML private void showRequests() {
        showPreview("Requests", "The requests screen is not connected to the bottom bar yet.");
    }

    private void showView(VBox view, String title, String subtitle) {
        boolean onProfile = view == profileView;
        setShown(profileView, onProfile);
        setShown(editContactView, view == editContactView);
        setShown(editLocationView, view == editLocationView);
        setShown(contactsView, view == contactsView);
        setShown(addContactView, view == addContactView);
        setShown(editMedicalView, view == editMedicalView);
        setShown(identityRow, onProfile);
        setShown(bottomNav, onProfile);
        setShown(backButton, !onProfile);
        setShown(editTitleBox, !onProfile);
        editTitleLabel.setText(title);
        editSubtitleLabel.setText(subtitle);
    }

    private void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    private boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(profileView.getScene().getWindow());
        alert.setTitle("KTPeach");
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private void showPreview(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(profileView.getScene().getWindow());
        alert.setTitle("KTPeach");
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.showAndWait();
    }
}