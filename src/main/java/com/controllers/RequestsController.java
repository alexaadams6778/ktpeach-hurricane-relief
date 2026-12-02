package com.controllers;
import com.model.*;
import com.relief.App;
import java.io.IOException;
import java.util.ArrayList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
public class RequestsController {
    @FXML private VBox requestsBox, emptyState;
    @FXML private Label countLabel, feedbackLabel;
    @FXML private void initialize() {
        showFeedback("");
        ArrayList<HelpRequest> requests = HurricaneReliefSystem.getInstance().getRequestsForCurrentUser();
        long active = requests.stream().filter(r -> !r.isTerminal()).count();
        countLabel.setText(requests.size() + " total · " + active + " active · Newest first");
        emptyState.setVisible(requests.isEmpty()); emptyState.setManaged(requests.isEmpty());
        for (HelpRequest request : requests) requestsBox.getChildren().add(card(request));
    }
    private VBox card(HelpRequest request) {
        Label status = label(request.getStatus().label, "requests-badge");
        Label urgency = label(request.getUrgency() == null ? "Urgency not set" : request.getUrgency().label + " urgency", "requests-urgency");
        if (request.getUrgency() == Urgency.HIGH || request.getUrgency() == Urgency.CRITICAL) urgency.getStyleClass().add("requests-urgent");
        Region badgeGap = new Region(); HBox.setHgrow(badgeGap, Priority.ALWAYS);
        HBox badges = new HBox(8, status, badgeGap, urgency);
        badges.setFillHeight(false);

        Label title = label(RequestDisplayController.support(request), "requests-card-title");
        title.setMinWidth(0); title.setMaxWidth(Double.MAX_VALUE);
        title.setTextOverrun(OverrunStyle.ELLIPSIS);
        title.setMinHeight(0); title.setPrefHeight(22); title.setMaxHeight(22);
        String preview = request.getDescription() == null ? "" : request.getDescription().replaceAll("\\s+", " ").trim();
        Label description = label(preview, "requests-card-preview");
        description.setWrapText(true); description.setTextOverrun(OverrunStyle.ELLIPSIS);
        description.setMinWidth(0); description.setMaxWidth(Double.MAX_VALUE);
        description.setMinHeight(0); description.setPrefHeight(34); description.setMaxHeight(34);

        Label reference = label("#" + RequestDisplayController.id(request), "requests-card-reference");
        Region footerGap = new Region(); HBox.setHgrow(footerGap, Priority.ALWAYS);
        Button view = new Button(); view.setText("View request  →");
        view.getStyleClass().add("requests-view-button");
        view.setAccessibleText("View request " + RequestDisplayController.id(request) + ": " + RequestDisplayController.support(request));
        view.setOnAction(event -> {
            if (HurricaneReliefSystem.getInstance().viewOwnRequest(request.getRequestID())) navigate("request-status");
            else showFeedback("This request is no longer available for your account.");
        });
        HBox footer = new HBox(8, reference, footerGap, view);
        footer.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox card = new VBox(8, badges, title, description,
                label(RequestDisplayController.group(request), "requests-meta"), footer);
        card.getStyleClass().add("requests-list-card");
        card.setMinWidth(0); card.setMaxWidth(Double.MAX_VALUE);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        return card;
    }
    private Label label(String text, String style) { Label label = new Label(text); label.getStyleClass().add(style); return label; }
    private void navigate(String page) { try { App.setRoot(page); } catch (IOException e) { showFeedback("The screen could not be opened. Please try again."); } }
    @FXML private void showHome() { navigate(App.getHomePage()); }
    @FXML private void showShelters() { navigate("shelters"); }
    @FXML private void showCreateRequest() { navigate("createRequest"); }
    @FXML private void showMap() { try { App.openMap(null, "requests"); } catch (IOException e) { showFeedback("The map could not be opened."); } }
    private void showFeedback(String message) {
        feedbackLabel.setText(message); feedbackLabel.setVisible(!message.isEmpty()); feedbackLabel.setManaged(!message.isEmpty());
    }
}
