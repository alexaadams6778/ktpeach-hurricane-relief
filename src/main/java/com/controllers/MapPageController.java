package com.controllers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import com.location.Address;
import com.location.MapTools;
import com.location.ShelterRoutePlanner;
import com.model.HurricaneReliefSystem;
import com.model.HelpRequest;
import com.model.Location;
import com.model.Shelter;
import com.model.User;
import com.movement.MapController;
import com.relief.App;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;

/**
 * Controller for the shelter route and map screen ({@code map.fxml}).
 * Computes the closest suitable or selected shelter route on a background task,
 * displays turn-by-turn directions, and drives the embedded {@link MapController}.
 */
public class MapPageController {
    @FXML private MapController mapViewController;
    @FXML private Label destinationLabel, originLabel, routeStatusLabel, distanceLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Button retryButton, detailsButton, cancelButton, mapBackButton;
    @FXML private TextArea directionsArea;
    private Task<ShelterRoutePlanner.Result> routingTask;
    private ShelterRoutePlanner.Result result;
    private boolean closing;
    private boolean chosenDestination;

    @FXML
    private void initialize() {
        // Map is a main tab; show Back only when opened as shelter directions.
        boolean fromShelterDetails = App.getMapDestination() != null
                && "shelter-details".equals(App.getMapReturnPage());
        mapBackButton.setVisible(fromShelterDetails);
        mapBackButton.setManaged(fromShelterDetails);
        mapViewController.setOnError(message -> {
            if (!closing) {
                setBusy(false);
                detailsButton.setDisable(true);
                routeStatusLabel.setText(message);
            }
        });
        mapViewController.setOnRouteReady(() -> {
            if (closing || result == null) return;
            setBusy(false);
            detailsButton.setDisable(false);
            routeStatusLabel.setText(chosenDestination ? "Directions to your selected shelter."
                    : result.failedComparisons == 0 ? "Closest suitable shelter by driving distance."
                    : "Closest of " + result.compared + " verified routes; " + result.failedComparisons + " could not be compared.");
        });
        routeStatusLabel.sceneProperty().addListener((observable, previous, current) -> {
            if (previous != null && current == null) {
                closing = true;
                if (routingTask != null) routingTask.cancel();
                routeStatusLabel.textProperty().unbind();
                mapViewController.dispose();
            }
        });
        findRoute();
    }

    @FXML
    private void findRoute() {
        Task<ShelterRoutePlanner.Result> previous = routingTask;
        routingTask = null;
        if (previous != null) previous.cancel();
        routeStatusLabel.textProperty().unbind();
        result = null;
        chosenDestination = false;
        destinationLabel.setText("Your shelter route");
        originLabel.setText("From your request or profile location");
        detailsButton.setDisable(true);
        setDistanceText("");
        directionsArea.setText("");
        mapViewController.clearDisplay("Your map will appear here when the route is ready.");
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        User user = system.getCurrentUser();
        if (user == null) { showError("Please log in to view your shelter route."); return; }
        Location location = system.getShelterSearchLocation();
        if (location == null) { showError("Add a location using Choose location, or create a request first."); return; }
        Address origin = new Address(location.getAddress(), location.getCity(), location.getState(), location.getZipCode());
        originLabel.setText("From: " + origin);
        Shelter explicitDestination = App.getMapDestination();
        HelpRequest latest = system.getLatestRequestForCurrentUser();
        // Explicit shelter details wins; otherwise honor the current request's choice.
        Shelter destination = explicitDestination != null ? explicitDestination
                : latest != null && !latest.isTerminal() ? latest.getSelectedShelter() : null;
        chosenDestination = destination != null;
        ArrayList<Shelter> candidates = system.getShelterCandidatesForMap();
        if (!chosenDestination && candidates.isEmpty()) {
            showError("No open shelter has the space, pet policy and medical support required by your request.");
            return;
        }
        UUID owner = user.getUserID();
        destinationLabel.setText(chosenDestination ? destination.getName() : "Finding your closest suitable shelter…");
        setBusy(true);
        Task<ShelterRoutePlanner.Result> task = new Task<>() {
            @Override protected ShelterRoutePlanner.Result call() throws Exception {
                ShelterRoutePlanner planner = new ShelterRoutePlanner(MapTools.getInstance());
                return destination == null ? planner.closest(origin, candidates, this::updateMessage)
                        : planner.toShelter(origin, destination, this::updateMessage);
            }
        };
        routingTask = task;
        routeStatusLabel.textProperty().bind(task.messageProperty());
        task.setOnSucceeded(event -> {
            if (closing || routingTask != task) return;
            routeStatusLabel.textProperty().unbind();
            User current = system.getCurrentUser();
            if (current == null || !owner.equals(current.getUserID())) { showError("Your session changed. Open the map again after logging in."); return; }
            result = task.getValue();
            if (!chosenDestination && !system.getShelterCandidatesForMap().contains(result.shelter)) {
                showError("Shelter availability changed. Refresh the route to compare again."); return;
            }
            destinationLabel.setText(result.shelter.getName());
            setDistanceText(String.format(Locale.US, "%.1f mi driving", result.distanceMeters / 1609.344));
            StringBuilder directions = new StringBuilder();
            for (int i = 0; i < result.directions.length; i++) {
                directions.append(i + 1).append(". ").append(result.directions[i]).append("\n\n");
            }
            directionsArea.setText(directions.length() == 0
                    ? "Turn-by-turn instructions could not be loaded. Try refreshing the route."
                    : directions.toString().trim());
            routeStatusLabel.setText("Drawing the route on the map…");
            mapViewController.showDrivingRoute(result.route);
        });
        task.setOnFailed(event -> {
            if (closing || routingTask != task) return;
            routeStatusLabel.textProperty().unbind();
            Throwable error = task.getException();
            String message = error == null || error.getMessage() == null ? "" : error.getMessage();
            if (message.contains("MAP_API_KEY")) showError("Set MAP_API_KEY in your launch environment, then restart the app.");
            else if (message.contains("HTTP 429")) showError("The map API limit was reached. Wait a little and retry.");
            else showError("The route could not be loaded. Check your internet connection and map API configuration, then retry.");
        });
        Thread thread = new Thread(task, "ktpeach-shelter-route");
        thread.setDaemon(true);
        thread.start();
    }

    @FXML
    private void cancelRoute() {
        if (routingTask != null) routingTask.cancel();
        routingTask = null;
        result = null;
        mapViewController.cancelLoading();
        routeStatusLabel.textProperty().unbind();
        showError("Route lookup cancelled. You can refresh the route when ready.");
    }

    private void setBusy(boolean busy) {
        loadingIndicator.setVisible(busy);
        loadingIndicator.setManaged(busy);
        retryButton.setDisable(busy);
        cancelButton.setVisible(busy);
        cancelButton.setManaged(busy);
    }

    private void setDistanceText(String text) {
        String value = text == null ? "" : text.trim();
        distanceLabel.setText(value);
        distanceLabel.setVisible(!value.isEmpty());
        distanceLabel.setManaged(!value.isEmpty());
    }

    private void showError(String message) {
        routeStatusLabel.textProperty().unbind();
        setBusy(false);
        detailsButton.setDisable(true);
        setDistanceText("");
        if (result == null && !chosenDestination) destinationLabel.setText("Route unavailable");
        routeStatusLabel.setText(message);
        mapViewController.clearDisplay(message);
    }

    @FXML private void goBack() { navigate(App.getMapReturnPage()); }
    @FXML private void showHome() { navigate(App.getHomePage()); }
    @FXML private void showShelters() { navigate("shelters"); }

    @FXML
    private void showShelterDetails() {
        if (result != null && HurricaneReliefSystem.getInstance().viewShelter(result.shelter)) navigate("shelter-details");
    }

    private void navigate(String page) {
        try {
            App.setRoot(page);
        } catch (IOException e) {
            showError("The requested screen could not be opened.");
        }
    }
    @FXML private void showRequests() { navigate("requests"); }
}
