package com.movement;

import java.net.URL;
import java.util.ArrayList;
import java.util.function.Consumer;
import com.location.Address;
import com.location.Coordinates;
import com.location.DrivingRoute;
import com.location.MapLocation;
import com.location.MapTools;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.web.WebView;
import javafx.util.Duration;

/**
 * Controller for the embedded Leaflet {@link WebView} map component ({@code map-view.fxml}).
 * Handles asynchronous geocoding/route tasks, safe JS bridge calls, and resize synchronization.
 */
public class MapController {
    private static final int MAX_READY_CHECKS = 12;

    @FXML private WebView webView;
    @FXML private Label mapErrorLabel;
    private MapLocation[] locationsToShow;
    private ArrayList<Coordinates> routePointsToShow;
    private Task<?> work;
    private boolean pageReady;
    private boolean pageLoading;
    private boolean awaitingRender;
    private boolean disposed;
    private int readyChecks;
    private Consumer<String> onError = message -> { };
    private Runnable onRouteReady = () -> { };
    private final PauseTransition readyPause = new PauseTransition(Duration.millis(60));
    private final PauseTransition loadTimeout = new PauseTransition(Duration.seconds(20));

    /**
     * Initializes the WebView engine, resize hooks, and begins preloading {@code map.html}.
     */
    @FXML
    private void initialize() {
        webView.getEngine().setUserAgent(webView.getEngine().getUserAgent() + " KTPeach/1.0");
        readyPause.setOnFinished(event -> {
            if (disposed) return;
            checkPageReadyAndPaint();
        });
        loadTimeout.setOnFinished(event -> {
            if (!disposed && !pageReady && pageLoading) {
                pageLoading = false;
                webView.getEngine().getLoadWorker().cancel();
                handlePageLoadFailure("The map page took too long to load. Check your connection and retry.");
            }
        });
        webView.getEngine().getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
            if (disposed) return;
            if (newState == Worker.State.SUCCEEDED) {
                pageLoading = false;
                readyChecks = 0;
                checkPageReadyAndPaint();
            } else if (newState == Worker.State.FAILED) {
                pageLoading = false;
                handlePageLoadFailure("The map page could not load. Check your internet connection and retry.");
            } else if (newState == Worker.State.CANCELLED) {
                pageLoading = false;
            }
        });
        webView.widthProperty().addListener((obs, oldW, newW) -> refreshWebViewSize());
        webView.heightProperty().addListener((obs, oldH, newH) -> refreshWebViewSize());
        preloadPage();
    }

    /**
     * Registers a callback invoked when map loading or rendering fails.
     *
     * @param handler the error message consumer
     */
    public void setOnError(Consumer<String> handler) {
        onError = handler == null ? message -> { } : handler;
    }

    /**
     * Registers a callback invoked once a driving route has been drawn on the map.
     *
     * @param handler the completion callback
     */
    public void setOnRouteReady(Runnable handler) {
        onRouteReady = handler == null ? () -> { } : handler;
    }

    /**
     * Displays an overlay message above the map canvas.
     *
     * @param message the status or error text to show
     */
    public void showMessage(String message) {
        mapErrorLabel.setText(message);
        mapErrorLabel.setVisible(true);
        mapErrorLabel.setManaged(true);
    }

    /**
     * Geocodes and displays a single address pin on the map.
     *
     * @param address the address to show
     */
    public void showAddressOnMap(Address address) {
        showAddressesOnMap(new Address[]{address});
    }

    /**
     * Geocodes and displays multiple address pins on the map.
     *
     * @param addresses the addresses to show
     */
    public void showAddressesOnMap(Address[] addresses) {
        if (addresses == null || addresses.length == 0) {
            throw new IllegalArgumentException("Provide at least one address.");
        }
        cancelWork();
        locationsToShow = null;
        routePointsToShow = null;
        awaitingRender = true;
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
        task.setOnFailed(event -> {
            if (!disposed && work == task) {
                reportError("The addresses could not be mapped. Check your API key and connection.");
            }
        });
        start(task);
    }

    /**
     * Looks up and draws a driving route between two addresses.
     *
     * @param start the starting address
     * @param end the destination address
     */
    public void showRouteOnMap(Address start, Address end) {
        cancelWork();
        locationsToShow = null;
        routePointsToShow = null;
        awaitingRender = true;
        Task<DrivingRoute> task = new Task<>() {
            @Override protected DrivingRoute call() throws Exception {
                return MapTools.getInstance().getDrivingRoute(start, end);
            }
        };
        work = task;
        task.setOnSucceeded(event -> {
            if (!disposed && work == task) showDrivingRoute(task.getValue());
        });
        task.setOnFailed(event -> {
            if (!disposed && work == task) {
                reportError("The route could not be loaded. Check your API key and connection.");
            }
        });
        start(task);
    }

    /**
     * Draws a precomputed driving route on the map without making another API request.
     *
     * @param route the calculated driving route
     */
    public void showDrivingRoute(DrivingRoute route) {
        if (route == null || route.getStartingLocation() == null || route.getEndingLocation() == null
                || route.getRoutePoints() == null || route.getRoutePoints().size() < 2) {
            reportError("No usable route was returned.");
            return;
        }
        cancelWork();
        locationsToShow = new MapLocation[]{route.getStartingLocation(), route.getEndingLocation()};
        routePointsToShow = route.getRoutePoints();
        awaitingRender = true;
        renderOrLoad();
    }

    /**
     * Clears any pending or rendered route and shows an overlay message while keeping
     * an already-loaded Leaflet page ready for fast re-use.
     *
     * @param message the message to display over the canvas
     */
    public void clearDisplay(String message) {
        awaitingRender = false;
        cancelWork();
        locationsToShow = null;
        routePointsToShow = null;
        if (pageReady && !disposed) {
            try {
                webView.getEngine().executeScript("if (window.clearMap) window.clearMap();");
            } catch (RuntimeException ignored) { }
        }
        showMessage(message);
    }

    private void preloadPage() {
        if (disposed || pageReady || pageLoading) return;
        URL page = MapController.class.getResource("/com/relief/map.html");
        if (page == null) return;
        pageLoading = true;
        loadTimeout.playFromStart();
        webView.getEngine().load(page.toExternalForm());
    }

    private void renderOrLoad() {
        if (disposed) return;
        if (pageReady) {
            paintMap();
        } else if (!pageLoading) {
            URL page = MapController.class.getResource("/com/relief/map.html");
            if (page == null) {
                reportError("The map.html resource is missing.");
                return;
            }
            pageLoading = true;
            loadTimeout.playFromStart();
            webView.getEngine().load(page.toExternalForm());
        }
    }

    private void checkPageReadyAndPaint() {
        try {
            boolean ready = Boolean.TRUE.equals(webView.getEngine().executeScript("window.mapReady === true"));
            if (ready) {
                pageReady = true;
                loadTimeout.stop();
                if (awaitingRender && locationsToShow != null) {
                    paintMap();
                }
                return;
            }
            if (readyChecks < MAX_READY_CHECKS) {
                readyChecks++;
                readyPause.playFromStart();
                return;
            }
            handlePageLoadFailure("Map libraries did not load. Check your internet connection and retry.");
        } catch (RuntimeException e) {
            handlePageLoadFailure("The map could not be drawn. Check your internet connection and retry.");
        }
    }

    private void handlePageLoadFailure(String message) {
        loadTimeout.stop();
        readyPause.stop();
        pageReady = false;
        pageLoading = false;
        if (awaitingRender) {
            reportError(message);
        }
    }

    private void paintMap() {
        if (disposed || !pageReady || locationsToShow == null) return;
        try {
            mapErrorLabel.setVisible(false);
            mapErrorLabel.setManaged(false);
            if (routePointsToShow != null && routePointsToShow.size() >= 2) {
                showLocationsAndRouteOnMap();
            } else {
                showLocationsOnMap();
            }
            awaitingRender = false;
            Platform.runLater(this::refreshWebViewSize);
            if (routePointsToShow != null) {
                onRouteReady.run();
            }
        } catch (RuntimeException e) {
            reportError("The route data could not be drawn on the map.");
        }
    }

    private void refreshWebViewSize() {
        if (disposed || !pageReady) return;
        try {
            webView.getEngine().executeScript("if (window.refreshMapSize) window.refreshMapSize();");
        } catch (RuntimeException ignored) { }
    }

    private void showLocationsOnMap() {
        StringBuilder javascript = new StringBuilder("window.showLocations(");
        appendLocationsJson(javascript);
        webView.getEngine().executeScript(javascript.append(");").toString());
    }

    private void showLocationsAndRouteOnMap() {
        StringBuilder javascript = new StringBuilder();
        javascript.append("if (typeof window.showLocationsAndRoute === 'function') { window.showLocationsAndRoute(");
        appendLocationsJson(javascript);
        javascript.append(',');
        appendRouteJson(javascript);
        javascript.append("); } else { window.showLocations(");
        appendLocationsJson(javascript);
        javascript.append("); window.showRoute(");
        appendRouteJson(javascript);
        javascript.append("); }");
        webView.getEngine().executeScript(javascript.toString());
    }

    private void appendLocationsJson(StringBuilder javascript) {
        javascript.append('[');
        for (int i = 0; i < locationsToShow.length; i++) {
            MapLocation location = locationsToShow[i];
            Coordinates point = location.getCoordinates();
            checkPoint(point);
            if (i > 0) javascript.append(',');
            javascript.append("{latitude:").append(point.getLatitude())
                    .append(",longitude:").append(point.getLongitude())
                    .append(",address:").append(makeJavaScriptString(location.getAddress().toString())).append('}');
        }
        javascript.append(']');
    }

    private void appendRouteJson(StringBuilder javascript) {
        javascript.append('[');
        for (int i = 0; i < routePointsToShow.size(); i++) {
            Coordinates point = routePointsToShow.get(i);
            checkPoint(point);
            if (i > 0) javascript.append(',');
            javascript.append('[').append(point.getLatitude()).append(',').append(point.getLongitude()).append(']');
        }
        javascript.append(']');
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
        awaitingRender = false;
        pageLoading = false;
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

    private void cancelWork() {
        if (work != null) work.cancel();
    }

    /**
     * Cancels any active map lookup or in-flight HTML load without discarding an already-ready page.
     */
    public void cancelLoading() {
        awaitingRender = false;
        cancelWork();
        locationsToShow = null;
        routePointsToShow = null;
        if (pageLoading) {
            readyPause.stop();
            loadTimeout.stop();
            pageLoading = false;
            pageReady = false;
            webView.getEngine().getLoadWorker().cancel();
        }
    }

    /**
     * Stops all map tasks, timers, and WebView loaders when leaving the map screen.
     */
    public void dispose() {
        disposed = true;
        awaitingRender = false;
        cancelWork();
        readyPause.stop();
        loadTimeout.stop();
        webView.getEngine().getLoadWorker().cancel();
    }
}
