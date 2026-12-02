package com.controllers;
import static com.controllers.DetailsTextExporter.field;
import java.io.IOException;
import com.model.*;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
public class RequestStatusController {
    @FXML private Label requestReferenceLabel, statusLabel, statusMessageLabel, descriptionLabel;
    @FXML private Label groupLabel, urgencyLabel, supportLabel, petLabel, locationLabel, feedbackLabel;
    @FXML private Label stepOne, stepTwo, stepThree, stepFour;
    @FXML private Region lineOne, lineTwo, lineThree;
    @FXML private Button editButton, cancelButton;
    @FXML private VBox confirmBox, detailContent;
    private HelpRequest request;
    @FXML private void initialize() {
        showFeedback("");
        request = HurricaneReliefSystem.getInstance().getViewedRequestForCurrentUser();
        if (request == null) {
            requestReferenceLabel.setText("No request selected");
            detailContent.setVisible(false); detailContent.setManaged(false);
            showFeedback("Open a request from Your requests to see its details."); return;
        }
        requestReferenceLabel.setText("Request #" + RequestDisplayController.id(request) + " · " + RequestDisplayController.support(request));
        statusLabel.setText(RequestDisplayController.stage(request));
        String[] messages = {"Your request is open. We’ll update you here.", "A volunteer is coordinating your support.",
                "Your volunteer is helping with your request.", "Your request has been completed.", "This request has been cancelled."};
        statusMessageLabel.setText(messages[request.getStatus().ordinal()]);
        groupLabel.setText(RequestDisplayController.group(request));
        urgencyLabel.setText(request.getUrgency() == null ? "Not set" : request.getUrgency().label);
        supportLabel.setText(RequestDisplayController.support(request)); descriptionLabel.setText(request.getDescription());
        petLabel.setText(request.getNumberOfPets() > 0 && request.getPetInfo() != null && !request.getPetInfo().isBlank()
                ? "Pets: " + request.getPetInfo() : "");
        petLabel.setVisible(!petLabel.getText().isEmpty()); petLabel.setManaged(petLabel.isVisible());
        locationLabel.setText(RequestDisplayController.area(request));
        editButton.setDisable(request.isTerminal()); cancelButton.setDisable(request.isTerminal());
        int progress = request.getStatus() == Status.CANCELLED ? -1 : request.getStatus() == Status.OPEN ? 1
                : request.getStatus() == Status.COMPLETE ? 3 : 2;
        Label[] steps = {stepOne, stepTwo, stepThree, stepFour}; Region[] lines = {lineOne, lineTwo, lineThree};
        for (int i = 0; i < steps.length; i++) {
            steps[i].setText(i < progress || progress == 3 ? "✓" : i == progress ? "●" : "");
            if (i <= progress) steps[i].getStyleClass().add(i < progress || progress == 3 ? "request-step-done" : "request-step-current");
            if (i < lines.length && i < progress) lines[i].getStyleClass().add("request-line-done");
        }
    }
    @FXML
    private void exportRequestDetails() {
        if (request == null) return;
        DetailsTextExporter.save(requestReferenceLabel.getScene().getWindow(), "Relief request details", "relief-request.txt",
                field("Request reference", "#" + RequestDisplayController.id(request)),
                field("Status", statusLabel.getText()),
                field("Status update", statusMessageLabel.getText()),
                field("Group size", groupLabel.getText()),
                field("Urgency", urgencyLabel.getText()),
                field("Support requested", supportLabel.getText()),
                field("Description", descriptionLabel.getText()),
                field("Pet details", request.getNumberOfPets() > 0 ? request.getPetInfo() : null),
                field("Location", locationLabel.getText()));
    }

    @FXML private void editRequest() { if (request != null && !request.isTerminal()) navigate("edit-request"); }
    @FXML private void askCancel() { confirmBox.setVisible(true); confirmBox.setManaged(true); }
    @FXML private void keepRequest() { confirmBox.setVisible(false); confirmBox.setManaged(false); }
    @FXML private void confirmCancel() {
        if (request == null) return;
        try { HurricaneReliefSystem.getInstance().cancelOwnRequest(request.getRequestID()); navigate("request-status"); }
        catch (IllegalArgumentException e) { showFeedback(e.getMessage()); }
        catch (IOException e) { showFeedback("Cancellation could not be saved. Your request is unchanged."); }
    }
    @FXML private void goBack() { navigate("requests"); }
    private void navigate(String page) { try { App.setRoot(page); } catch (IOException e) { showFeedback("The screen could not be opened. Please try again."); } }
    private void showFeedback(String message) {
        feedbackLabel.setText(message); feedbackLabel.setVisible(!message.isEmpty()); feedbackLabel.setManaged(!message.isEmpty());
    }
}
