package com.location;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Objects;
import java.util.function.Consumer;
import com.model.Shelter;

/** Performs blocking API calls. Call from a background Task, never the FX thread. */
public class ShelterRoutePlanner {
    private final MapTools maps;

    public ShelterRoutePlanner(MapTools maps) {
        this.maps = Objects.requireNonNull(maps);
    }

    public Result closest(Address origin, ArrayList<Shelter> candidates, Consumer<String> progress)
            throws IOException, InterruptedException {
        if (origin == null || candidates == null || candidates.isEmpty()) {
            throw new IllegalArgumentException("A starting location and suitable shelters are required.");
        }
        checkCancelled();
        maps.getCoordinates(origin); // Fail early for a bad origin/key; reused by subsequent calls.
        Shelter closest = null;
        double shortest = Double.POSITIVE_INFINITY;
        int failed = 0;
        for (int i = 0; i < candidates.size(); i++) {
            checkCancelled();
            Shelter shelter = candidates.get(i);
            progress.accept("Comparing driving routes: " + (i + 1) + " of " + candidates.size());
            try {
                double distance = maps.getDrivingDistance(origin, address(shelter));
                if (!Double.isFinite(distance) || distance < 0) throw new IOException("Invalid driving distance.");
                if (distance < shortest) { shortest = distance; closest = shelter; }
            } catch (IOException e) {
                if (e.getMessage() != null && e.getMessage().contains("HTTP 429")) throw e;
                failed++;
            }
        }
        if (closest == null) throw new IOException("No suitable shelter route could be calculated.");
        return finish(origin, closest, shortest, failed, candidates.size() - failed, progress);
    }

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
