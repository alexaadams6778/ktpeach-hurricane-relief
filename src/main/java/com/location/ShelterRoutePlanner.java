package com.location;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import com.model.Shelter;

/**
 * Performs blocking map API calls to compare suitable shelters and build driving routes.
 * Call from a background {@code Task}, never on the JavaFX application thread.
 */
public class ShelterRoutePlanner {
    private final MapTools maps;

    /**
     * Creates a route planner backed by the given {@link MapTools} instance.
     *
     * @param maps the mapping client to use for geocoding and routing
     */
    public ShelterRoutePlanner(MapTools maps) {
        this.maps = Objects.requireNonNull(maps);
    }

    /**
     * Finds the candidate shelter with the shortest driving distance from {@code origin}
     * and loads its route geometry and turn-by-turn directions.
     *
     * @param origin the starting address
     * @param candidates the eligible candidate shelters
     * @param progress status message callback
     * @return the closest shelter route result
     * @throws IOException if no valid route can be calculated or the API fails
     * @throws InterruptedException if the lookup task is cancelled
     */
    public Result closest(Address origin, ArrayList<Shelter> candidates, Consumer<String> progress)
            throws IOException, InterruptedException {
        if (origin == null || candidates == null || candidates.isEmpty()) {
            throw new IllegalArgumentException("A starting location and suitable shelters are required.");
        }
        checkCancelled();
        progress.accept("Comparing driving distances to " + candidates.size() + " shelters…");
        maps.getCoordinates(origin); // Fail early for a bad origin/key; reused by subsequent calls.

        List<Shelter> validShelters = new ArrayList<>();
        List<Address> validAddresses = new ArrayList<>();
        int failed = 0;
        for (Shelter shelter : candidates) {
            try {
                validAddresses.add(address(shelter));
                validShelters.add(shelter);
            } catch (IOException e) {
                failed++;
            }
        }
        if (validShelters.isEmpty()) {
            throw new IOException("No suitable shelter route could be calculated.");
        }

        Shelter closest = null;
        double shortest = Double.POSITIVE_INFINITY;
        double[] matrixDistances = null;
        try {
            matrixDistances = maps.getDrivingDistances(origin, validAddresses);
        } catch (IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("HTTP 429")) {
                throw e;
            }
        }

        if (matrixDistances != null && matrixDistances.length == validShelters.size()) {
            for (int i = 0; i < validShelters.size(); i++) {
                checkCancelled();
                double distance = matrixDistances[i];
                if (Double.isFinite(distance) && distance >= 0) {
                    if (distance < shortest) {
                        shortest = distance;
                        closest = validShelters.get(i);
                    }
                } else {
                    failed++;
                }
            }
        } else {
            for (int i = 0; i < validShelters.size(); i++) {
                checkCancelled();
                Shelter shelter = validShelters.get(i);
                progress.accept("Comparing driving routes: " + (i + 1) + " of " + validShelters.size());
                try {
                    double distance = maps.getDrivingDistance(origin, validAddresses.get(i));
                    if (!Double.isFinite(distance) || distance < 0) throw new IOException("Invalid driving distance.");
                    if (distance < shortest) {
                        shortest = distance;
                        closest = shelter;
                    }
                } catch (IOException e) {
                    if (e.getMessage() != null && e.getMessage().contains("HTTP 429")) throw e;
                    failed++;
                }
            }
        }

        if (closest == null) throw new IOException("No suitable shelter route could be calculated.");
        return finish(origin, closest, shortest, failed, candidates.size() - failed, progress);
    }

    /**
     * Loads the driving distance, polyline route, and directions to a specific shelter.
     *
     * @param origin the starting address
     * @param shelter the destination shelter
     * @param progress status message callback
     * @return the shelter route result
     * @throws IOException if the route cannot be calculated
     * @throws InterruptedException if the lookup task is cancelled
     */
    public Result toShelter(Address origin, Shelter shelter, Consumer<String> progress)
            throws IOException, InterruptedException {
        checkCancelled();
        progress.accept("Finding the route to your selected shelter…");
        double distance = maps.getDrivingDistance(origin, address(shelter));
        if (!Double.isFinite(distance) || distance < 0) throw new IOException("Invalid driving distance.");
        return finish(origin, shelter, distance, 0, 1, progress);
    }

    private Result finish(Address origin, Shelter shelter, double distance, int failed, int compared,
                          Consumer<String> progress) throws IOException, InterruptedException {
        checkCancelled();
        progress.accept("Loading the route and driving instructions…");
        Address destination = address(shelter);
        DrivingRoute route = maps.getDrivingRoute(origin, destination);
        if (route == null || route.getRoutePoints() == null || route.getRoutePoints().size() < 2) {
            throw new IOException("No usable route geometry was returned.");
        }
        checkCancelled();
        String[] directions;
        try {
            directions = maps.getDrivingDirections(origin, destination);
            if (directions == null) directions = new String[0];
        } catch (IOException e) {
            directions = new String[0]; // Keep a usable map route even if text instructions fail.
        }
        return new Result(shelter, route, directions, distance, failed, compared);
    }

    private Address address(Shelter shelter) throws IOException {
        if (shelter == null || shelter.getLocation() == null) throw new IOException("Missing shelter address.");
        com.model.Location location = shelter.getLocation();
        Address address = new Address(location.getAddress(), location.getCity(), location.getState(), location.getZipCode());
        if (address.toString().isBlank()) throw new IOException("Missing shelter address.");
        return address;
    }

    private void checkCancelled() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Route lookup cancelled.");
    }

    /**
     * Immutable routing outcome containing the chosen shelter, route polyline,
     * turn-by-turn directions, distance in meters, and comparison counts.
     */
    public static final class Result {
        public final Shelter shelter;
        public final DrivingRoute route;
        public final String[] directions;
        public final double distanceMeters;
        public final int failedComparisons;
        public final int compared;

        private Result(Shelter shelter, DrivingRoute route, String[] directions,
                       double distanceMeters, int failedComparisons, int compared) {
            this.shelter = shelter;
            this.route = route;
            this.directions = directions;
            this.distanceMeters = distanceMeters;
            this.failedComparisons = failedComparisons;
            this.compared = compared;
        }
    }
}
