package com.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Provides geocoding, driving-distance, route, and direction tools
 * through the configured mapping API.
 * Uses the singleton pattern so one MapTools instance is shared.
 */
public class MapTools {
    private static final String GEOCODING_URL =
        "https://api.heigit.org/pelias/v1/search";

    private static final String ROUTE_GEOJSON_URL =
        "https://api.heigit.org/openrouteservice/v2/directions/driving-car/geojson";

    private static final String MATRIX_URL =
        "https://api.heigit.org/openrouteservice/v2/matrix/driving-car";

    private static MapTools mapTools;
    private final String apiKey;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Coordinates> coordinateCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, RouteDetails> routeCache = new ConcurrentHashMap<>();
    private final ExecutorService geocodeExecutor = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "ktpeach-geocode");
        thread.setDaemon(true);
        return thread;
    });

    private MapTools() {
        apiKey = cleanApiKey(System.getenv("MAP_API_KEY"));
        httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        objectMapper = new ObjectMapper();
    }

    /**
     * Returns the single shared MapTools instance.
     *
     * @return the MapTools instance
     */
    public static MapTools getInstance() {
        if (mapTools == null) {
            mapTools = new MapTools();
        }
        return mapTools;
    }

    private static String cleanApiKey(String rawKey) {
        if (rawKey == null) return null;
        String trimmed = rawKey.trim();
        if (trimmed.length() >= 2
                && ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                || (trimmed.startsWith("'") && trimmed.endsWith("'")))) {
            return trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    /**
     * Converts a street address into latitude and longitude.
     * @param address Street address
     * @return Coordinates in latitude and longitude
     * @throws IOException if the geocoding request fails
     * @throws InterruptedException if the request is interrupted
     */
    public Coordinates getCoordinates(Address address)
            throws IOException, InterruptedException {

        checkForApiKey();
        if (address == null || address.toString().isBlank()) {
            throw new IllegalArgumentException("A location is required.");
        }
        String cacheKey = address.toString().toLowerCase(Locale.ROOT);
        Coordinates cached = coordinateCache.get(cacheKey);
        if (cached != null) return cached;

        String encodedAddress = URLEncoder.encode(
                address.toString(),
                StandardCharsets.UTF_8
        );

        URI uri = URI.create(
                GEOCODING_URL
                        + "?api_key=" + apiKey
                        + "&text=" + encodedAddress
                        + "&boundary.country=USA"
                        + "&size=10"
        );

        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                    "Could not convert: " + address
                            + " (HTTP " + response.statusCode() + ")"
            );
        }

        JsonNode features = objectMapper
                .readTree(response.body())
                .path("features");

        JsonNode bestResult = findBestResult(features);

        Coordinates coordinates = readCoordinates(bestResult);
        coordinateCache.put(cacheKey, coordinates);
        return coordinates;
    }

    /**
     * Finds the shelter with the shortest driving distance.
     * @param startingAddress The address we are driving from
     * @param shelters The list of shelters we are choosing from
     * @return The address of the closest shelter
     * @throws IOException if routing fails
     * @throws InterruptedException if the request is interrupted
     */
    public Address findClosestAddress(Address startingAddress, Address[] shelters)
            throws IOException, InterruptedException {
        if (shelters == null || shelters.length == 0) return null;
        double[] distances = getDrivingDistances(startingAddress, List.of(shelters));
        Address closestShelter = null;
        double shortestDistance = Double.MAX_VALUE;
        for (int i = 0; i < shelters.length; i++) {
            double distance = distances[i];
            if (Double.isFinite(distance) && distance >= 0 && distance < shortestDistance) {
                shortestDistance = distance;
                closestShelter = shelters[i];
            }
        }
        return closestShelter;
    }

    /**
     * Computes driving distances in meters from one origin address to multiple destinations
     * using parallel geocoding and a single routing matrix request.
     *
     * @param origin the starting address
     * @param destinations the candidate destination addresses
     * @return array of distances in meters aligned with {@code destinations}, with {@code Double.NaN}
     *         for destinations that could not be geocoded or routed
     * @throws IOException if the origin or matrix request fails
     * @throws InterruptedException if the lookup is interrupted
     */
    public double[] getDrivingDistances(Address origin, List<Address> destinations)
            throws IOException, InterruptedException {
        checkForApiKey();
        if (destinations == null || destinations.isEmpty()) {
            return new double[0];
        }
        Coordinates start = getCoordinates(origin);
        double[] distances = new double[destinations.size()];
        for (int i = 0; i < distances.length; i++) {
            distances[i] = Double.NaN;
        }

        List<Future<Coordinates>> futures = new ArrayList<>(destinations.size());
        for (Address destination : destinations) {
            Callable<Coordinates> task = () -> {
                if (destination == null || destination.toString().isBlank()) return null;
                return getCoordinates(destination);
            };
            futures.add(geocodeExecutor.submit(task));
        }

        Coordinates[] destCoords = new Coordinates[destinations.size()];
        List<Integer> validIndices = new ArrayList<>();
        for (int i = 0; i < futures.size(); i++) {
            try {
                Coordinates coords = futures.get(i).get();
                if (coords != null) {
                    destCoords[i] = coords;
                    validIndices.add(i);
                }
            } catch (ExecutionException e) {
                Throwable cause = e.getCause();
                if (cause instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                    throw (InterruptedException) cause;
                }
                if (cause instanceof IOException && cause.getMessage() != null
                        && cause.getMessage().contains("HTTP 429")) {
                    throw (IOException) cause;
                }
                if (cause instanceof IllegalStateException) {
                    throw (IllegalStateException) cause;
                }
            }
        }

        if (validIndices.isEmpty()) {
            return distances;
        }

        StringBuilder locationsJson = new StringBuilder("[");
        locationsJson.append('[').append(start.getLongitude()).append(',').append(start.getLatitude()).append(']');
        StringBuilder destIndicesJson = new StringBuilder("[");
        for (int i = 0; i < validIndices.size(); i++) {
            Coordinates c = destCoords[validIndices.get(i)];
            locationsJson.append(",[").append(c.getLongitude()).append(',').append(c.getLatitude()).append(']');
            if (i > 0) destIndicesJson.append(',');
            destIndicesJson.append(i + 1);
        }
        locationsJson.append(']');
        destIndicesJson.append(']');

        String requestBody = "{ \"locations\": " + locationsJson
                + ", \"sources\": [0], \"destinations\": " + destIndicesJson
                + ", \"metrics\": [\"distance\"] }";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(MATRIX_URL))
                .header("Authorization", apiKey)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException("Could not compare shelter distances (HTTP " + response.statusCode() + ").");
        }

        JsonNode row = objectMapper.readTree(response.body()).path("distances").path(0);
        if (!row.isArray()) {
            throw new IOException("The routing service did not return a distance matrix.");
        }
        for (int i = 0; i < validIndices.size() && i < row.size(); i++) {
            JsonNode value = row.get(i);
            if (value != null && value.isNumber() && Double.isFinite(value.asDouble()) && value.asDouble() >= 0) {
                distances[validIndices.get(i)] = value.asDouble();
            }
        }
        return distances;
    }

    /**
     * Collects the driving directions to the shelter.
     * @param startingAddress The address the route starts at
     * @param endingAddress The address the route ends at
     * @return A string array where each item represents a direction on the route
     * @throws IOException if directions cannot be retrieved
     * @throws InterruptedException if the request is interrupted
     */
    public String[] getDrivingDirections(
            Address startingAddress,
            Address endingAddress
    ) throws IOException, InterruptedException {
        Coordinates start = getCoordinates(startingAddress);
        Coordinates end = getCoordinates(endingAddress);
        return getRouteDetails(start, end).directions.clone();
    }

    private JsonNode findBestResult(JsonNode features) throws IOException {
        if (!features.isArray() || features.isEmpty()) {
            throw new IOException("No location was found.");
        }

        for (JsonNode result : features) {
            String layer = result.path("properties").path("layer").asText();

            if (layer.equals("address")) {
                return result;
            }
        }

        return features.get(0);
    }

    private Coordinates readCoordinates(JsonNode result) throws IOException {
        JsonNode coordinates = result.path("geometry").path("coordinates");

        if (!coordinates.isArray() || coordinates.size() < 2) {
            throw new IOException("Coordinates were missing.");
        }

        double longitude = coordinates.get(0).asDouble();
        double latitude = coordinates.get(1).asDouble();

        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
            throw new IOException("Invalid map coordinates were returned.");
        }
        return new Coordinates(latitude, longitude);
    }

    /**
     * Calculates the driving time in seconds between two addresses.
     * @param startingAddress Starting location
     * @param endingAddress Ending location
     * @return The number of seconds
     * @throws IOException if routing fails
     * @throws InterruptedException if the request is interrupted
     */
    public double getDrivingTime(Address startingAddress, Address endingAddress)
            throws IOException, InterruptedException {
        Coordinates start = getCoordinates(startingAddress);
        Coordinates end = getCoordinates(endingAddress);
        return getRouteDetails(start, end).durationSeconds;
    }

    /**
     * Determines the route from one address to another and returns it to show on a map.
     * @param startingAddress The address the route begins at
     * @param endingAddress The address the route ends on
     * @return The DrivingRoute to be plotted on a map
     * @throws IOException if routing fails
     * @throws InterruptedException if the request is interrupted
     */
    public DrivingRoute getDrivingRoute(Address startingAddress, Address endingAddress)
            throws IOException, InterruptedException {

        Coordinates startCoordinates = getCoordinates(startingAddress);
        Coordinates endCoordinates = getCoordinates(endingAddress);
        RouteDetails details = getRouteDetails(startCoordinates, endCoordinates);

        MapLocation startingLocation = new MapLocation(
                startingAddress,
                startCoordinates
        );

        MapLocation endingLocation = new MapLocation(
                endingAddress,
                endCoordinates
        );

        return new DrivingRoute(
                startingLocation,
                endingLocation,
                new ArrayList<>(details.routePoints)
        );
    }

    /**
     * Calculates the driving distance between two addresses in meters.
     *
     * @param start the route starting address
     * @param end the route ending address
     * @return the driving distance in meters
     * @throws IOException if the routing service cannot return a valid distance
     * @throws InterruptedException if the route request is interrupted
     */
    public double getDrivingDistance(Address start, Address end)
            throws IOException, InterruptedException {
        Coordinates startCoords = getCoordinates(start);
        Coordinates endCoords = getCoordinates(end);
        return getRouteDetails(startCoords, endCoords).distanceMeters;
    }

    private RouteDetails getRouteDetails(Coordinates start, Coordinates end)
            throws IOException, InterruptedException {
        checkForApiKey();
        String cacheKey = start.getLongitude() + "," + start.getLatitude()
                + "->" + end.getLongitude() + "," + end.getLatitude();
        RouteDetails cached = routeCache.get(cacheKey);
        if (cached != null) return cached;

        String requestBody =
                "{ \"coordinates\": [[" +
                        start.getLongitude() + "," + start.getLatitude() +
                        "],[" +
                        end.getLongitude() + "," + end.getLatitude() +
                        "]], \"instructions\": true, \"language\": \"en\" }";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ROUTE_GEOJSON_URL))
                .header("Authorization", apiKey)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException("Could not get the driving route (HTTP " + response.statusCode() + ").");
        }

        JsonNode feature = objectMapper
                .readTree(response.body())
                .path("features")
                .path(0);

        JsonNode summary = feature.path("properties").path("summary");
        JsonNode distanceNode = summary.path("distance");
        if (!distanceNode.isNumber() || !Double.isFinite(distanceNode.asDouble())
                || distanceNode.asDouble() < 0) {
            throw new IOException("The routing service did not return a valid driving distance.");
        }
        double distanceMeters = distanceNode.asDouble();
        double durationSeconds = summary.path("duration").asDouble();

        JsonNode steps = feature.path("properties").path("segments").path(0).path("steps");
        String[] directions = new String[steps.size()];
        for (int i = 0; i < steps.size(); i++) {
            directions[i] = steps.get(i).path("instruction").asText();
        }

        JsonNode points = feature.path("geometry").path("coordinates");
        if (!points.isArray() || points.size() < 2) {
            throw new IOException("The routing service did not return a usable route line.");
        }
        ArrayList<Coordinates> routePoints = new ArrayList<>(points.size());
        for (JsonNode point : points) {
            double longitude = point.get(0).asDouble();
            double latitude = point.get(1).asDouble();
            routePoints.add(new Coordinates(latitude, longitude));
        }

        RouteDetails details = new RouteDetails(distanceMeters, durationSeconds, directions, routePoints);
        routeCache.put(cacheKey, details);
        return details;
    }

    private void checkForApiKey() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "MAP_API_KEY environment variable has not been set."
            );
        }
    }

    private static final class RouteDetails {
        final double distanceMeters;
        final double durationSeconds;
        final String[] directions;
        final ArrayList<Coordinates> routePoints;

        RouteDetails(double distanceMeters, double durationSeconds,
                     String[] directions, ArrayList<Coordinates> routePoints) {
            this.distanceMeters = distanceMeters;
            this.durationSeconds = durationSeconds;
            this.directions = directions;
            this.routePoints = routePoints;
        }
    }
}
