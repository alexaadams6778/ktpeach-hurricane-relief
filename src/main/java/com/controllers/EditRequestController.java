package com.controllers;
import com.model.*;
import com.relief.App;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
public class EditRequestController {
    @FXML private Label statusLabel, feedbackLabel;
    @FXML private ComboBox<String> topicBox, urgencyBox;
    @FXML private FlowPane supportOptions;
    @FXML private TextField peopleField, petsField, petInfoField, addressField, cityField, stateField, zipField;
    @FXML private TextArea descriptionArea;
    @FXML private CheckBox medicalCheck, certificationCheck;
    @FXML private VBox form, topicSection;
    @FXML private Button saveButton;
    private HelpRequest request;
    private final LinkedHashMap<Skill, CheckBox> skills = new LinkedHashMap<>();
    @FXML private void initialize() {
        showFeedback("");
        request = HurricaneReliefSystem.getInstance().getViewedRequestForCurrentUser();
        if (request == null || request.isTerminal()) {
            statusLabel.setText("This request cannot be edited."); form.setDisable(true); saveButton.setDisable(true); return;
        }
        statusLabel.setText(request.getStatus().label + " · " + RequestDisplayController.stage(request));
        boolean hasDerivedCategories = !request.getCategories().isEmpty();
        topicSection.setVisible(!hasDerivedCategories);
        topicSection.setManaged(!hasDerivedCategories);
        topicBox.getItems().addAll("General support", "Supplies", "Shelter");
        for (Skill skill : Skill.values()) {
            topicBox.getItems().add(skill.label);
            if (request.getCategories().stream().anyMatch(category -> category.label.equals(skill.label))) {
                continue;
            }
            CheckBox check = new CheckBox(skill.label); check.setSelected(request.getNeededSkills().contains(skill)
                    && !skill.label.equals(selectedTopic()));
            skills.put(skill, check); supportOptions.getChildren().add(check);
        }
        if (!hasDerivedCategories) topicBox.setValue(selectedTopic());
        for (Urgency urgency : Urgency.values()) urgencyBox.getItems().add(urgency.label);
        urgencyBox.setValue(request.getUrgency() == null ? Urgency.MEDIUM.label : request.getUrgency().label);
        peopleField.setText(Integer.toString(request.getNumberOfPeople())); petsField.setText(Integer.toString(request.getNumberOfPets()));
        petInfoField.setText(request.getPetInfo()); descriptionArea.setText(request.getDescription());
        medicalCheck.setSelected(request.requiresMedicalStaff()); certificationCheck.setSelected(request.requiresCertification());
        Location location = request.getLocation();
        if (location != null) { addressField.setText(location.getAddress()); cityField.setText(location.getCity());
            stateField.setText(location.getState()); zipField.setText(location.getZipCode()); }
    }
    private String selectedTopic() {
        if (request.getTopic() != null) return request.getTopic();
        return request.getNeededSkills().isEmpty() ? "General support" : request.getNeededSkills().get(0).label;
    }
    @FXML private void saveChanges() {
        if (request == null) return;
        try {
            int people = Integer.parseInt(peopleField.getText().trim()), pets = Integer.parseInt(petsField.getText().trim());
            ArrayList<Skill> selected = new ArrayList<>();
            for (Skill skill : Skill.values()) if (skill.label.equals(topicBox.getValue())) selected.add(skill);
            for (Skill skill : skills.keySet()) if (skills.get(skill).isSelected() && !selected.contains(skill)) selected.add(skill);
            Urgency urgency = null;
            for (Urgency value : Urgency.values()) if (value.label.equals(urgencyBox.getValue())) urgency = value;
            HurricaneReliefSystem.getInstance().updateOwnRequest(request.getRequestID(), descriptionArea.getText(),
                    new Location(addressField.getText().trim(), cityField.getText().trim(),
                            stateField.getText().trim().toUpperCase(Locale.ROOT), zipField.getText().trim()),
                    people, pets, petInfoField.getText(), selected, urgency, medicalCheck.isSelected(), certificationCheck.isSelected(),
                    "General support".equals(topicBox.getValue()) ? null : topicBox.getValue());
        } catch (NumberFormatException e) { showFeedback("People and pets must be whole numbers."); return; }
        catch (IllegalArgumentException e) { showFeedback(e.getMessage()); return; }
        catch (IOException e) { showFeedback("Your changes could not be saved. Please try again."); return; }
        saveButton.setDisable(true); form.setDisable(true); showFeedback("Changes saved.");
        try { App.setRoot("request-status"); }
        catch (IOException e) { showFeedback("Changes saved. Use Back to return to your request."); }
    }
    @FXML private void discardChanges() { try { App.setRoot("request-status"); }
        catch (IOException e) { showFeedback("The request screen could not be opened."); } }
    private void showFeedback(String message) {
        feedbackLabel.setText(message); feedbackLabel.setVisible(!message.isEmpty()); feedbackLabel.setManaged(!message.isEmpty());
    }
}
