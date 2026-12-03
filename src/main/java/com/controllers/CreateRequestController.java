package com.controllers;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;

import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.Skill;
import com.model.Status;
import com.model.Urgency;
import com.model.User;
import com.relief.App;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Controls the three-step form used to create and save a relief request.
 */
public class CreateRequestController {
    @FXML
    private Label titleLabel, subtitleLabel, peopleCount, petCount,
            summaryLabel, continueLabel;

    @FXML
    private Label stepLabel1, stepLabel2, stepLabel3;

    @FXML
    private Label photoTitleLabel, photoHintLabel;

    @FXML
    private Region stepBar1, stepBar2, stepBar3;

    @FXML
    private VBox stepOne, stepTwo, stepThree;

    @FXML
    private Button continueButton, photosButton;

    @FXML
    private TextField petInfoField, addressField, cityField, stateField,
            zipField;

    @FXML
    private TextArea descriptionArea, accessibilityArea;

    @FXML
    private ToggleGroup topicGroup, urgencyGroup;

    private int step = 1;
    private int people = 1;
    private int pets = 0;

    /**
     * Displays the first step when the request form opens.
     */
    @FXML
    private void initialize() {
        showStep(1);
    }

    @FXML
    private void selectSupportTopic(ActionEvent event) {
        ToggleButton support = (ToggleButton) event.getSource();
        if (support.isSelected()) {
            topicGroup.selectToggle((ToggleButton) support.getUserData());
        }
    }

    /**
     * Moves the user to the next step or saves the completed request.
     */
    @FXML
    private void next() {
        if (step == 1 && !isStepOneValid()) {
            return;
        }

        if (step == 1) {
            showStep(2);
        } else if (step == 2) {
            showStep(3);
        } else {
            submitRequest();
        }
    }

    /**
     * Returns the user to the previous form step.
     */
    @FXML
    private void back() {
        if (step > 1) {
            showStep(step - 1);
        } else {
            try {
                App.setRoot("home");
            } catch (IOException exception) {
                showPreview("Unable to return home",
                        "The home screen could not be opened.");
            }
        }
    }

    /**
     * Adds one person to the request.
     */
    @FXML
    private void addPerson() {
        people++;
        peopleCount.setText(String.valueOf(people));
    }

    /**
     * Removes one person while keeping at least one person in the request.
     */
    @FXML
    private void removePerson() {
        if (people > 1) {
            people--;
            peopleCount.setText(String.valueOf(people));
        }
    }

    /**
     * Adds one pet to the request.
     */
    @FXML
    private void addPet() {
        pets++;
        petCount.setText(String.valueOf(pets));
        setShown(petInfoField, true);
    }

    /**
     * Removes one pet from the request.
     */
    @FXML
    private void removePet() {
        if (pets > 0) {
            pets--;
            petCount.setText(String.valueOf(pets));
            setShown(petInfoField, pets > 0);
        }
    }

    /**
     * Opens a file picker for an optional request photo.
     */
    @FXML
    private void addPhotos() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Choose request photos");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "Image files", "*.png", "*.jpg", "*.jpeg"));

        File selectedFile = fileChooser.showOpenDialog(
                continueButton.getScene().getWindow());

        if (selectedFile != null) {
            photoTitleLabel.setText("Photo selected");
            photoHintLabel.setText(selectedFile.getName());
            photosButton.setAccessibleText("Photo selected: " + selectedFile.getName());
        }
    }

    /**
     * Updates the visible form step and progress indicator.
     *
     * @param newStep the step to display
     */
    private void showStep(int newStep) {
        step = newStep;

        setShown(stepOne, step == 1);
        setShown(stepTwo, step == 2);
        setShown(stepThree, step == 3);

        if (step == 1) {
            titleLabel.setText("Create request");
            subtitleLabel.setText("Step 1 of 3 · What do you need?");
        } else if (step == 2) {
            titleLabel.setText("Who needs support?");
            subtitleLabel.setText(
                    "Step 2 of 3 · Include everyone coming with you.");
        } else {
            titleLabel.setText("Where can we find you?");
            subtitleLabel.setText(
                    "Step 3 of 3 · Location and optional photos.");
            updateSummary();
        }

        setStyle(stepBar1, "step-bar-active", step >= 1);
        setStyle(stepBar2, "step-bar-active", step >= 2);
        setStyle(stepBar3, "step-bar-active", step >= 3);

        setStyle(stepLabel1, "step-label-active", step == 1);
        setStyle(stepLabel2, "step-label-active", step == 2);
        setStyle(stepLabel3, "step-label-active", step == 3);

        continueLabel.setText(step == 3 ? "Submit request" : "Continue");
        continueButton.setAccessibleText(continueLabel.getText());
    }

    /**
     * Builds the request summary displayed before submission.
     */
    private void updateSummary() {
        String topic = "No topic";
        if (topicGroup.getSelectedToggle() != null) {
            topic = ((ToggleButton) topicGroup.getSelectedToggle()).getText();
        }

        String urgency = "No";
        if (urgencyGroup.getSelectedToggle() != null) {
            urgency = ((ToggleButton) urgencyGroup.getSelectedToggle())
                    .getText();
        }

        String summary = topic + " · " + urgency + " urgency · " + people
                + (people == 1 ? " person" : " people");

        if (pets > 0) {
            summary += " · " + pets + (pets == 1 ? " pet" : " pets");
        }

        if (!accessibilityArea.getText().trim().isEmpty()) {
            summary += " · accessibility notes added";
        }

        summaryLabel.setText(summary);
    }

    /**
     * Validates required fields from the first request step.
     *
     * @return true when the user can continue
     */
    private boolean isStepOneValid() {
        if (topicGroup.getSelectedToggle() == null) {
            showPreview("Choose a topic",
                    "Select the kind of help you need to continue.");
            return false;
        }

        if (descriptionArea.getText().trim().isEmpty()) {
            showPreview("Describe your request",
                    "Tell volunteers a little about the support you need.");
            return false;
        }

        return true;
    }

    /**
     * Validates the final form step, creates the request, and opens its status.
     */
    private void submitRequest() {
        if (addressField.getText().trim().isEmpty()
                || cityField.getText().trim().isEmpty()
                || stateField.getText().trim().isEmpty()
                || zipField.getText().trim().isEmpty()) {
            showPreview("Add your location",
                    "Enter a street address, city, state, and ZIP code "
                            + "to submit your request.");
            return;
        }

        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User author = system.getCurrentUser();

        if (author == null) {
            showPreview("Log in required",
                    "Please log in before creating a request.");
            return;
        }

        String topic = ((ToggleButton) topicGroup.getSelectedToggle())
                .getText();
        String urgencyLabel = ((ToggleButton) urgencyGroup.getSelectedToggle())
                .getText();

        ArrayList<Skill> skills = new ArrayList<Skill>();

        if ("Transportation".equals(topic)) {
            skills.add(Skill.TRANSPORTATION);
        } else if ("Medical".equals(topic)) {
            skills.add(Skill.MEDICAL);
        }

        Location location = system.createLocation(
                addressField.getText().trim(),
                cityField.getText().trim(),
                stateField.getText().trim().toUpperCase(),
                zipField.getText().trim());

        boolean saved = system.addRequest(
                author,
                descriptionArea.getText().trim(),
                location,
                false,
                skills,
                people,
                pets,
                petInfoField.getText().trim(),
                Status.OPEN,
                Urgency.valueOf(urgencyLabel.toUpperCase()),
                topic);

        if (!saved) {
            showPreview("Request not saved",
                    "We could not create your request. Please review the "
                            + "information and try again.");
            return;
        }

        try {
            App.setRoot("request-status");
        } catch (IOException exception) {
            showPreview("Request saved",
                    "Your request was created successfully, but its status "
                            + "page could not be opened.");
        }
    }

    /**
     * Adds or removes a CSS style class from a node.
     *
     * @param node the node to style
     * @param styleClass the CSS class to add or remove
     * @param on whether the style should be applied
     */
    private void setStyle(Node node, String styleClass, boolean on) {
        if (on && !node.getStyleClass().contains(styleClass)) {
            node.getStyleClass().add(styleClass);
        } else if (!on) {
            node.getStyleClass().remove(styleClass);
        }
    }

    /**
     * Shows or hides a node while also controlling its layout space.
     *
     * @param node the node to show or hide
     * @param shown whether the node should be visible
     */
    private void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    /**
     * Shows an informational dialog to the user.
     *
     * @param title the dialog title
     * @param message the dialog message
     */
    private void showPreview(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(continueButton.getScene().getWindow());
        alert.setTitle("KTPeach");
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.showAndWait();
    }
}
