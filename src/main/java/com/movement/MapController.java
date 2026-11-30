package com.movement;

import java.net.URL;
import java.util.ArrayList;
import java.util.function.Consumer;
import com.location.*;
import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.web.WebView;
import javafx.util.Duration;

/** Professor's WebView/Task map controller, with visible errors and reuse support. */
public class MapController {
    @FXML private WebView webView;
    @FXML private Label mapErrorLabel;
    private MapLocation[] locationsToShow;
    private ArrayList<Coordinates> routePointsToShow;
    private Task<?> work;
    private boolean pageReady, pageLoading, disposed;
    private Consumer<String> onError = message -> { };
    private Runnable onRouteReady = () -> { };
    private final PauseTransition readyPause = new PauseTransition(Duration.millis(250));
    private final PauseTransition loadTimeout = new PauseTransition(Duration.seconds(20));

    @FXML
    private void initialize() {
        webView.getEngine().setUserAgent(webView.getEngine().getUserAgent() + " KTPeach/1.0");
        readyPause.setOnFinished(event -> {
            if (disposed) return;
            try {
                pageReady = Boolean.TRUE.equals(webView.getEngine().executeScript("window.mapReady === true"));
                if (!pageReady) {
                    reportError("Map libraries did not load. Check your internet connection and retry.");
                    return;
                }
                loadTimeout.stop();
                paintMap();
            } catch (RuntimeException e) {
                reportError("The map could not be drawn. Check your internet connection and retry.");
            }
        });
        loadTimeout.setOnFinished(event -> {
            if (!disposed && !pageReady) {
                webView.getEngine().getLoadWorker().cancel();
                reportError("The map page took too long to load. Check your connection and retry.");
            }
        });
        webView.getEngine().getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
            if (disposed) return;
            if (newState == Worker.State.SUCCEEDED) {
                pageLoading = false;
                readyPause.playFromStart();
            } else if (newState == Worker.State.FAILED) {
                reportError("The map page could not load. Check your internet connection and retry.");
            }
        });
    }

    public void setOnError(Consumer<String> handler) { onError = handler; }
    public void setOnRouteReady(Runnable handler) { onRouteReady = handler; }

    public void showMessage(String message) {
        mapErrorLabel.setText(message);
        mapErrorLabel.setVisible(true);
        mapErrorLabel.setManaged(true);
    }

    public void showAddressOnMap(Address address) { showAddressesOnMap(new Address[]{address}); }

    public void showAddressesOnMap(Address[] addresses) {
        if (addresses == null || addresses.length == 0) throw new IllegalArgumentException("Provide at least one address.");
        cancelWork();
        locationsToShow = null;
        routePointsToShow = null;
        Task<MapLocation[]> task = new Task<>() {
            @Override protected MapLocation[] call() throws Exception {
                MapLocation[] locations = new MapLocation[addresses.length];
                for (int i = 0; i < addresses.length; i++) {
                    locations[i] = new MapLocation(addresses[i], MapTools.getInstance().getCoordinates(addresses[i]));
                }
                return locations;
            }
        };
        work = task;
        task.setOnSucceeded(event -> {
            if (disposed || work != task) return;
            locationsToShow = task.getValue();
            renderOrLoad();
        });
        task.setOnFailed(event -> { if (!disposed && work == task) reportError("The addresses could not be mapped. Check your API key and connection."); });
        start(task);
    }

    public void showRouteOnMap(Address start, Address end) {
        cancelWork();
        locationsToShow = null;
        routePointsToShow = null;
        Task<DrivingRoute> task = new Task<>() {
            @Override protected DrivingRoute call() throws Exception {
                return MapTools.getInstance().getDrivingRoute(start, end);
            }
        };
        work = task;
        task.setOnSucceeded(event -> { if (!disposed && work == task) showDrivingRoute(task.getValue()); });
        task.setOnFailed(event -> { if (!disposed && work == task) reportError("The route could not be loaded. Check your API key and connection."); });
        start(task);
    }

    /** Accepts the route already calculated by the app, avoiding a second API lookup. */
    public void showDrivingRoute(DrivingRoute route) {
        if (route == null || route.getStartingLocation() == null || route.getEndingLocation() == null
                || route.getRoutePoints() == null || route.getRoutePoints().size() < 2) {
            reportError("No usable route was returned.");
            return;
        }
        locationsToShow = new MapLocation[]{route.getStartingLocation(), route.getEndingLocation()};
        routePointsToShow = route.getRoutePoints();
        renderOrLoad();
    }

    private void renderOrLoad() {
        if (disposed) return;
        if (pageReady) {
            paintMap();
        } else if (!pageLoading) {
            URL page = MapController.class.getResource("/com/relief/map.html");
            if (page == null) { reportError("The map.html resource is missing."); return; }
            pageLoading = true;
            loadTimeout.playFromStart();
            webView.getEngine().load(page.toExternalForm());
        }
    }

    private void paintMap() {
        if (disposed || !pageReady || locationsToShow == null) return;
        try {
            showLocationsOnMap();
            drawRouteOnMap();
            mapErrorLabel.setVisible(false);
            mapErrorLabel.setManaged(false);
            if (routePointsToShow != null) onRouteReady.run();
        } catch (RuntimeException e) {
            reportError("The route data could not be drawn on the map.");
        }
    }

    private void showLocationsOnMap() {
        StringBuilder javascript = new StringBuilder("window.showLocations([");
        for (int i = 0; i < locationsToShow.length; i++) {
            MapLocation location = locationsToShow[i];
            Coordinates point = location.getCoordinates();
            checkPoint(point);
            if (i > 0) javascript.append(',');
            javascript.append("{latitude:").append(point.getLatitude())
                    .append(",longitude:").append(point.getLongitude())
                    .append(",address:").append(makeJavaScriptString(location.getAddress().toString())).append('}');
        }
        webView.getEngine().executeScript(javascript.append("]);").toString());
    }

    private void drawRouteOnMap() {
        if (routePointsToShow == null) return;
        StringBuilder javascript = new StringBuilder("window.showRoute([");
        for (int i = 0; i < routePointsToShow.size(); i++) {
            Coordinates point = routePointsToShow.get(i);
            checkPoint(point);
            if (i > 0) javascript.append(',');
            javascript.append('[').append(point.getLatitude()).append(',').append(point.getLongitude()).append(']');
        }
        webView.getEngine().executeScript(javascript.append("]);").toString());
    }

    private void checkPoint(Coordinates point) {
        if (point == null || !Double.isFinite(point.getLatitude()) || !Double.isFinite(point.getLongitude())
                || Math.abs(point.getLatitude()) > 90 || Math.abs(point.getLongitude()) > 180) {
            throw new IllegalArgumentException("Invalid coordinates.");
        }
    }

    private static String makeJavaScriptString(String text) {
        if (text == null) return "\"\"";
        StringBuilder escaped = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '\\': escaped.append("\\\\"); break;
                case '"': escaped.append("\\\""); break;
                case '\n': escaped.append("\\n"); break;
                case '\r': escaped.append("\\r"); break;
                case '\t': escaped.append("\\t"); break;
                default:
                    if (c < 32 || c == '\u2028' || c == '\u2029') escaped.append(String.format("\\u%04x", (int) c));
                    else escaped.append(c);
            }
        }
        return escaped.append('"').toString();
    }

    private void reportError(String message) {
        pageLoading = false;
        pageReady = false;
        readyPause.stop();
        loadTimeout.stop();
        showMessage(message);
        onError.accept(message);
    }

    private void start(Task<?> task) {
        Thread thread = new Thread(task, "ktpeach-map-render");
        thread.setDaemon(true);
        thread.start();
    }

    private void cancelWork() { if (work != null) work.cancel(); }

    public void cancelLoading() {
        cancelWork();
        readyPause.stop();
        loadTimeout.stop();
        pageReady = false;
        pageLoading = false;
        locationsToShow = null;
        routePointsToShow = null;
        webView.getEngine().getLoadWorker().cancel();
    }

    public void dispose() {
        disposed = true;
        cancelWork();
        readyPause.stop();
        loadTimeout.stop();
        webView.getEngine().getLoadWorker().cancel();
    }
}
