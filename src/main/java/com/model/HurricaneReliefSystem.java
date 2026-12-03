package com.model;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import com.location.Address;
import com.location.MapTools;

/**
 * @author KTPeach
 * Provides the main facade for the Hurricane Relief System.
 * Coordinates users, help requests, shelters, recommendations,
 * and hurricane information.
 */
public class HurricaneReliefSystem {

    private static HurricaneReliefSystem hurricaneReliefSystem;
    private UserList userList;
    private RequestList requestList;
    private ShelterList shelterList;
    private User currentUser;
    private HelpRequest currentRequest;
    private Shelter currentShelter;
    private Location shelterSearchOverride;
    private String cachedShelterDistanceOrigin;
    private final Map<UUID, Double> shelterDistancesMiles = new ConcurrentHashMap<>();
    private HurricaneData hurricaneData;

    private HurricaneReliefSystem() {
        userList = UserList.getInstance();
        requestList = RequestList.getInstance();
        shelterList = ShelterList.getInstance();
        hurricaneData = new HurricaneData(85, 1);
    }

    /**
     * Returns the single shared HurricaneReliefSystem instance.
     * @return the HurricaneReliefSystem instance
     */
    public static HurricaneReliefSystem getInstance() {
        if (hurricaneReliefSystem == null) {
            hurricaneReliefSystem = new HurricaneReliefSystem();
        }
        return hurricaneReliefSystem;
    }

    /**
     * Returns every help request in the system.
     * @return the list of help requests
     */
    public ArrayList<HelpRequest> findRequest() {
        return requestList.getRequests();
    }

    /**
     * Finds help requests at a specified location.
    * @param location the location to search for
    * @return the matching help requests
    */
    public ArrayList<HelpRequest> findRequest(Location location) {
        return requestList.getRequests(location);
    }

    /**
     * Finds help requests matching a location and certification requirement.
     * @param location the location to search for
     * @param requiresCertification whether certification is required
     * @return the matching help requests
     */
    public ArrayList<HelpRequest> findRequest(Location location, boolean requiresCertification) {
        return requestList.getRequests(location, requiresCertification);
    }

    /**
     * Finds help requests matching location, certification, and skill criteria.
     * @param location the location to search for
     * @param requiresCertification whether certification is required
     * @param skill the required volunteer skill
     * @return the matching help requests
     */
    public ArrayList<HelpRequest> findRequest(Location location,
                                               boolean requiresCertification,
                                               Skill skill) {
        return requestList.getRequests(location, requiresCertification, skill);
    }

    /**
     * Finds shelters with a matching name.
     * @param name the shelter name to search for
     * @return the matching shelters
     */
    public ArrayList<Shelter> findShelter(String name) {
        return shelterList.getShelters(name);
    }

    /**
     * Finds shelters matching a name and location.
     * @param name the shelter name to search for
     * @param location the shelter location to search for
     * @return the matching shelters
     */
    public ArrayList<Shelter> findShelter(String name, Location location) {
        return shelterList.getShelters(name, location);
    }

    /**
     * Finds shelters matching name, location, and pet policy.
     * @param name the shelter name to search for
     * @param location the shelter location to search for
     * @param allowsPets whether the shelter must allow pets
     * @return the matching shelters
     */
    public ArrayList<Shelter> findShelter(String name, Location location,
                                          boolean allowsPets) {
        return shelterList.getShelters(name, location, allowsPets);
    }

    /**
     * Finds shelters that meet family, medical-staff, and capacity needs.
     * @param allowsPets whether the shelter must allow pets
     * @param requiresMedical whether medical staff are required
     * @param minCapacity the minimum available capacity needed
     * @return the matching shelters
     */
    public ArrayList<Shelter> findShelter(boolean allowsPets, boolean requiresMedical, int minCapacity) {
        return shelterList.getShelters(allowsPets, requiresMedical, minCapacity);
    }

    /**
     * Finds the closest suitable shelter by driving distance.
     * @param location the starting location
     * @param shelters the shelters to compare
     * @return the closest suitable shelter, or null when none is found
     * @throws IOException if the map service cannot be reached
     * @throws InterruptedException if the map request is interrupted
     */
    public Shelter findShelterByDrivingDistance(Location location, ArrayList<Shelter> shelters) throws IOException, InterruptedException {
            return shelterList.findShelterByDrivingDistance(location, shelters);
    }

    /**
     * Returns the currently logged-in user.
     * @return the current user, or null when no user is logged in
     */
    public User getCurrentUser() {
        return currentUser;
    }

    /**
     * Returns the shelter currently selected by the system.
     * @return the current shelter
     */
    public Shelter getCurrentShelter() {
        return currentShelter;
    }

    /**
     * Returns the help request currently selected by the system.
     * @return the current help request
     */
    public HelpRequest getCurrentRequest() {
        return currentRequest;
    }

    /**
     * Returns this user's last saved request. Requests are appended and saved in
     * creation order; match UUIDs because login can reload the user objects.
     */
    public HelpRequest getLatestRequestForCurrentUser() {
        if (currentUser == null || currentUser.getUserID() == null) return null;
        ArrayList<HelpRequest> requests = requestList.getRequests();
        for (int i = requests.size() - 1; i >= 0; i--) {
            HelpRequest request = requests.get(i);
            if (request != null && request.getAuthor() != null
                    && currentUser.getUserID().equals(request.getAuthor().getUserID())) {
                return request;
            }
        }
        return null;
    }

    /** Requests created by the signed-in user, newest saved creation first. */
    public ArrayList<HelpRequest> getRequestsForCurrentUser() {
        ArrayList<HelpRequest> owned = new ArrayList<>();
        if (currentUser == null) return owned;
        ArrayList<HelpRequest> all = requestList.getRequests();
        for (int i = all.size() - 1; i >= 0; i--) {
            HelpRequest request = all.get(i);
            if (request != null && request.getAuthor() != null
                    && currentUser.getUserID().equals(request.getAuthor().getUserID())) owned.add(request);
        }
        return owned;
    }

    /** Never trust a selected request from an earlier login. */
    public HelpRequest getViewedRequestForCurrentUser() {
        return currentRequest != null && getRequestsForCurrentUser().contains(currentRequest)
                ? currentRequest : null;
    }

    public boolean viewOwnRequest(java.util.UUID id) {
        currentRequest = null;
        for (HelpRequest request : getRequestsForCurrentUser()) {
            if (request.getRequestID().equals(id)) { currentRequest = request; return true; }
        }
        return false;
    }

    /**
     * Selects a saved help request as the current request.
     *
     * @param selected the help request to select
     * @return true if a user is logged in and the request exists in the system
     */
    public boolean viewRequest(HelpRequest selected) {
        currentRequest = null;
        if (currentUser == null || selected == null || selected.getRequestID() == null) {
            return false;
        }
        for (HelpRequest request : requestList.getRequests()) {
            if (selected.getRequestID().equals(request.getRequestID())) {
                currentRequest = request;
                return true;
            }
        }
        return false;
    }

    /** Validates before mutation; a failed checked JSON write restores every changed value. */
    public void updateOwnRequest(java.util.UUID id, String description, Location location,
            int people, int pets, String petInfo, ArrayList<Skill> skills, Urgency urgency,
            boolean medical, boolean certification) throws IOException {
        HelpRequest request = ownedEditableRequest(id);
        updateOwnRequest(request, description, location, people, pets, petInfo, skills, urgency,
                medical, certification, request.getTopic());
    }

    public void updateOwnRequest(java.util.UUID id, String description, Location location,
            int people, int pets, String petInfo, ArrayList<Skill> skills, Urgency urgency,
            boolean medical, boolean certification, String topic) throws IOException {
        updateOwnRequest(ownedEditableRequest(id), description, location, people, pets, petInfo,
                skills, urgency, medical, certification, topic);
    }

    private void updateOwnRequest(HelpRequest request, String description, Location location,
            int people, int pets, String petInfo, ArrayList<Skill> skills, Urgency urgency,
            boolean medical, boolean certification, String topic) throws IOException {
        if (description == null || description.isBlank()) throw new IllegalArgumentException("Describe the support you need.");
        if (people < 1 || pets < 0) throw new IllegalArgumentException("Include at least one person and zero or more pets.");
        if (urgency == null || skills == null || skills.contains(null)) throw new IllegalArgumentException("Choose valid support and urgency options.");
        if (location == null || location.getAddress() == null || location.getAddress().isBlank()
                || location.getCity() == null || location.getCity().isBlank()
                || location.getState() == null || !location.getState().matches("[A-Za-z]{2}")
                || location.getZipCode() == null || !location.getZipCode().matches("[0-9]{5}(-[0-9]{4})?")) {
            throw new IllegalArgumentException("Enter a street, city, two-letter state and valid ZIP code.");
        }
        String oldDescription = request.getDescription(), oldPets = request.getPetInfo();
        String oldTopic = request.getTopic();
        Location oldLocation = request.getLocation();
        int oldPeople = request.getNumberOfPeople(), oldPetCount = request.getNumberOfPets();
        ArrayList<Skill> oldSkills = new ArrayList<>(request.getNeededSkills());
        Urgency oldUrgency = request.getUrgency();
        boolean oldMedical = request.requiresMedicalStaff(), oldCertification = request.requiresCertification();
        Shelter oldShelter = request.getSelectedShelter();
        request.setDescription(description.trim()); request.setLocation(location);
        request.setTopic(topic);
        request.setNumberOfPeople(people); request.setNumberOfPets(pets);
        request.setPetInfo(pets == 0 || petInfo == null ? "" : petInfo.trim());
        request.setNeededSkills(skills); request.setUrgency(urgency);
        request.setRequiresMedicalStaff(medical); request.setRequiresCertification(certification);
        if (oldShelter != null && (!oldShelter.isOpen() || oldShelter.getAvailableSpaces() < people
                || (pets > 0 && !oldShelter.getAllowsPets())
                || ((medical || request.getNeededSkills().contains(Skill.MEDICAL)
                || request.getNeededSkills().contains(Skill.EMT)) && !oldShelter.hasMedicalStaff()))) {
            request.setSelectedShelter(null);
        }
        try {
            DataWriter.saveRequestsChecked(requestList.getRequests());
        } catch (IOException e) {
            request.setDescription(oldDescription); request.setLocation(oldLocation);
            request.setTopic(oldTopic);
            request.setNumberOfPeople(oldPeople); request.setNumberOfPets(oldPetCount);
            request.setPetInfo(oldPets); request.setNeededSkills(oldSkills); request.setUrgency(oldUrgency);
            request.setRequiresMedicalStaff(oldMedical); request.setRequiresCertification(oldCertification);
            request.setSelectedShelter(oldShelter);
            throw e;
        }
        currentRequest = request;
    }

    /**
     * Cancels and removes an active request owned by the current user,
     * releasing any assigned volunteer and persisting the updated request list.
     *
     * @param id the ID of the request to cancel
     * @throws IOException if persisting the updated request list fails
     * @throws IllegalArgumentException if the request cannot be cancelled by this account
     */
    public void cancelOwnRequest(java.util.UUID id) throws IOException {
        HelpRequest request = ownedEditableRequest(id);
        ArrayList<HelpRequest> all = requestList.getRequests();
        int index = all.indexOf(request);
        if (index < 0) {
            throw new IllegalArgumentException("This request is not available for your account.");
        }
        User volunteer = request.getAssignedVolunteer();
        all.remove(index);
        try {
            DataWriter.saveRequestsChecked(all);
        } catch (IOException e) {
            all.add(index, request);
            throw e;
        }
        finalizeCancelledRequest(request, volunteer);
    }

    private void finalizeCancelledRequest(HelpRequest request, User volunteer) {
        request.setAssignedVolunteer(null);
        if (volunteer instanceof Volunteer) ((Volunteer) volunteer).releaseRequest(request);
        if (request.getAuthor() instanceof Victim) ((Victim) request.getAuthor()).cancelRequest(request);
        if (currentUser instanceof Victim && currentUser != request.getAuthor()) ((Victim) currentUser).cancelRequest(request);
        request.setStatus(Status.CANCELLED);
        if (currentRequest == request) currentRequest = null;
    }

    private HelpRequest ownedEditableRequest(java.util.UUID id) {
        for (HelpRequest request : getRequestsForCurrentUser()) {
            if (request.getRequestID().equals(id)) {
                if (request.isTerminal()) throw new IllegalArgumentException("Completed and cancelled requests are read-only.");
                return request;
            }
        }
        throw new IllegalArgumentException("This request is not available for your account.");
    }

    /** Search location changes stay in this session; they do not edit the profile. */
    public Location getShelterSearchLocation() {
        if (currentUser == null) return null;
        if (shelterSearchOverride != null) return shelterSearchOverride;
        HelpRequest request = getLatestRequestForCurrentUser();
        if (request != null && hasSearchLocation(request.getLocation())) return request.getLocation();
        return hasSearchLocation(currentUser.getLocation()) ? currentUser.getLocation() : null;
    }

    /**
     * Sets a session-only search location for finding shelters.
     *
     * @param location the search location containing a ZIP code or city and state
     */
    public void setShelterSearchLocation(Location location) {
        if (currentUser == null) throw new IllegalArgumentException("Please log in to search for a shelter.");
        if (!hasSearchLocation(location)) {
            throw new IllegalArgumentException("Enter a ZIP code or both a city and state.");
        }
        shelterSearchOverride = location;
        clearCachedShelterDistances();
    }

    private boolean hasSearchLocation(Location location) {
        return location != null && (!shelterText(location.getZipCode()).isEmpty()
                || (!shelterText(location.getCity()).isEmpty() && !shelterText(location.getState()).isEmpty()));
    }

    public int getShelterGroupSize() {
        HelpRequest request = getLatestRequestForCurrentUser();
        return request == null ? 1 : Math.max(1, request.getNumberOfPeople());
    }

    public boolean needsPetFriendlyShelter() {
        HelpRequest request = getLatestRequestForCurrentUser();
        return request != null && request.getNumberOfPets() > 0;
    }

    public boolean needsMedicalShelter() {
        HelpRequest request = getLatestRequestForCurrentUser();
        return request != null && (request.requiresMedicalStaff()
                || request.getNeededSkills().contains(Skill.MEDICAL)
                || request.getNeededSkills().contains(Skill.EMT));
    }

    /**
     * Returns open shelters matching the requested criteria, sorted by cached driving distance
     * when available, or by ZIP/city/state proximity otherwise.
     *
     * @param pets whether pets must be allowed
     * @param medical whether medical staff are required
     * @param capacity minimum available spaces required
     * @return matching open shelters sorted closest-first
     */
    public ArrayList<Shelter> findSheltersForCurrentUser(boolean pets, boolean medical, int capacity) {
        ArrayList<Shelter> matches = new ArrayList<>();
        Location location = getShelterSearchLocation();
        if (location == null) return matches;
        matches.addAll(shelterList.getShelters(pets, medical, Math.max(1, capacity)));
        boolean useDistances = hasCachedShelterDistances();
        matches.sort((first, second) -> {
            if (useDistances) {
                Double d1 = getCachedShelterDistanceMiles(first);
                Double d2 = getCachedShelterDistanceMiles(second);
                if (d1 != null && d2 != null) {
                    int cmp = Double.compare(d1, d2);
                    if (cmp != 0) return cmp;
                } else if (d1 != null) {
                    return -1;
                } else if (d2 != null) {
                    return 1;
                }
            }
            return Integer.compare(shelterAreaRank(location, first.getLocation()),
                    shelterAreaRank(location, second.getLocation()));
        });
        return matches;
    }

    /**
     * Returns whether driving distances have already been cached for the active search location.
     *
     * @return true if cached distances match the current shelter search location
     */
    public boolean hasCachedShelterDistances() {
        Location location = getShelterSearchLocation();
        return location != null && locationKey(location).equals(cachedShelterDistanceOrigin);
    }

    /**
     * Returns the cached driving distance in miles from the active search location to a shelter.
     *
     * @param shelter the destination shelter
     * @return the driving distance in miles, or null if unavailable
     */
    public Double getCachedShelterDistanceMiles(Shelter shelter) {
        if (shelter == null || shelter.getShelterID() == null || !hasCachedShelterDistances()) {
            return null;
        }
        return shelterDistancesMiles.get(shelter.getShelterID());
    }

    /**
     * Computes and caches driving distances in miles from the active search location to all open shelters
     * using {@link MapTools#getDrivingDistances(Address, List)}. Call from a background thread.
     *
     * @return a map of shelter IDs to driving distances in miles
     * @throws IOException if geocoding or distance matrix calculation fails
     * @throws InterruptedException if the lookup is interrupted
     */
    public Map<UUID, Double> loadShelterDistancesForCurrentSearch() throws IOException, InterruptedException {
        Location originLocation = getShelterSearchLocation();
        if (originLocation == null) {
            return Collections.emptyMap();
        }
        String key = locationKey(originLocation);
        if (key.equals(cachedShelterDistanceOrigin)) {
            return new HashMap<>(shelterDistancesMiles);
        }

        Address origin = toAddress(originLocation);
        ArrayList<Shelter> openShelters = new ArrayList<>();
        List<Address> destinations = new ArrayList<>();
        for (Shelter shelter : shelterList.getShelters()) {
            if (shelter == null || !shelter.isOpen() || shelter.getLocation() == null) {
                continue;
            }
            Address destination = toAddress(shelter.getLocation());
            if (destination.toString().isBlank()) {
                continue;
            }
            openShelters.add(shelter);
            destinations.add(destination);
        }

        Map<UUID, Double> computed = new HashMap<>();
        if (!openShelters.isEmpty()) {
            double[] meters = MapTools.getInstance().getDrivingDistances(origin, destinations);
            for (int i = 0; i < openShelters.size() && i < meters.length; i++) {
                double distanceMeters = meters[i];
                if (Double.isFinite(distanceMeters) && distanceMeters >= 0
                        && openShelters.get(i).getShelterID() != null) {
                    computed.put(openShelters.get(i).getShelterID(), distanceMeters / 1609.344);
                }
            }
        } else {
            MapTools.getInstance().getCoordinates(origin);
        }

        synchronized (shelterDistancesMiles) {
            if (key.equals(locationKey(getShelterSearchLocation()))) {
                shelterDistancesMiles.clear();
                shelterDistancesMiles.putAll(computed);
                cachedShelterDistanceOrigin = key;
            }
        }
        return computed;
    }

    private Address toAddress(Location location) {
        return new Address(location.getAddress(), location.getCity(),
                location.getState(), location.getZipCode());
    }

    private String locationKey(Location location) {
        if (location == null) return "";
        return (shelterText(location.getAddress()) + "|" + shelterText(location.getCity())
                + "|" + shelterText(location.getState()) + "|" + shelterText(location.getZipCode()))
                .toLowerCase(Locale.ROOT);
    }

    private void clearCachedShelterDistances() {
        cachedShelterDistanceOrigin = null;
        shelterDistancesMiles.clear();
    }

    /** Map routing compares all eligible saved shelters, including across state lines. */
    public ArrayList<Shelter> getShelterCandidatesForMap() {
        if (currentUser == null) return new ArrayList<>();
        return new ArrayList<>(shelterList.getShelters(needsPetFriendlyShelter(),
                needsMedicalShelter(), getShelterGroupSize()));
    }

    private int shelterAreaRank(Location origin, Location destination) {
        if (destination == null) return 3;
        String zip = shelterText(origin.getZipCode());
        String city = shelterText(origin.getCity());
        String state = shelterText(origin.getState());
        if (!zip.isEmpty() && zip.equalsIgnoreCase(shelterText(destination.getZipCode()))) return 0;
        if (!state.isEmpty() && state.equalsIgnoreCase(shelterText(destination.getState()))) {
            if (!city.isEmpty() && city.equalsIgnoreCase(shelterText(destination.getCity()))) return 1;
            return 2;
        }
        return 3;
    }

    private String shelterText(String value) {
        return value == null ? "" : value.trim();
    }

    /** Opens the canonical saved shelter rather than trusting a caller's copy. */
    public boolean viewShelter(Shelter selected) {
        currentShelter = null;
        if (currentUser == null || selected == null) return false;
        for (Shelter shelter : shelterList.getShelters()) {
            if (shelter.getShelterID().equals(selected.getShelterID())) {
                currentShelter = shelter;
                return true;
            }
        }
        return false;
    }

    /** Returns an inline explanation when this shelter cannot be selected. */
    public String getShelterSelectionProblem() {
        if (currentUser == null) return "Please log in before selecting a shelter.";
        if (currentShelter == null || !shelterList.getShelters().contains(currentShelter)) {
            return "Choose a shelter from the list first.";
        }
        HelpRequest request = getLatestRequestForCurrentUser();
        if (request == null) return "Create a request before selecting a shelter for your group.";
        if (request.getStatus() == Status.COMPLETE || request.getStatus() == Status.CANCELLED) {
            return "Create a new active request before selecting a shelter.";
        }
        if (!currentShelter.isOpen()) return "This shelter is closed to arrivals.";
        if (currentShelter.getAvailableSpaces() < getShelterGroupSize()) {
            return "This shelter does not have enough space for your group.";
        }
        if (needsPetFriendlyShelter() && !currentShelter.getAllowsPets()) {
            return "Your request needs a shelter that allows pets.";
        }
        if (needsMedicalShelter() && !currentShelter.hasMedicalStaff()) {
            return "Your request needs a shelter with medical staff.";
        }
        return null;
    }

    /** Records a preference, not a bed reservation; occupancy is unchanged. */
    public void selectShelterForLatestRequest() throws IOException {
        String problem = getShelterSelectionProblem();
        if (problem != null) throw new IllegalArgumentException(problem);
        HelpRequest request = getLatestRequestForCurrentUser();
        Shelter previous = request.getSelectedShelter();
        request.setSelectedShelter(currentShelter);
        try {
            DataWriter.saveRequestsChecked(requestList.getRequests());
        } catch (IOException e) {
            request.setSelectedShelter(previous);
            throw e;
        }
        currentRequest = request;
    }

    private void clearShelterSearch() {
        currentShelter = null;
        shelterSearchOverride = null;
        clearCachedShelterDistances();
    }

    /**
     * Creates a location from address information.
     * @param address the street address
     * @param city the city
     * @param state the state abbreviation
     * @param zipCode the ZIP code
     * @return the newly created location
     */
    public Location createLocation(String address, String city, String state,
                                   String zipCode) {
        return new Location(address, city, state, zipCode);
    }

    /**
     * Logs a user into the system.
     * @param username the user's username
     * @param password the user's password
     * @return the logged-in user, or null if the credentials are invalid
     */
    public User login(String username, String password) {
        clearShelterSearch();
        User user = userList.getUser(username, password);
        currentUser = user;
        return user;
    }

    /** Logs in using the email field shown on the JavaFX screen. */
    public User loginByEmail(String email, String password) throws IOException {
        clearShelterSearch();
        currentUser = null;
        currentUser = userList.loginByEmail(email, password);
        syncVolunteerAssignments();
        return currentUser;
    }

    /**
     * Re-links active request assignments to the current {@link Volunteer}
     * instances after user accounts are reloaded.
     */
    private void syncVolunteerAssignments() {
        for (HelpRequest request : requestList.getRequests()) {
            if (request == null || request.getAssignedVolunteer() == null
                    || request.getAssignedVolunteer().getUserID() == null) {
                continue;
            }
            User matched = userList.getUser(request.getAssignedVolunteer().getUserID());
            if (matched instanceof Volunteer) {
                Volunteer volunteer = (Volunteer) matched;
                request.setAssignedVolunteer(volunteer);
                volunteer.restoreAssignment(request);
            }
        }
    }

    /** Creates a resident account, persists it, and starts its session. */
    public User signup(String firstName, String lastName, String email,
                       String password) throws IOException {
        clearShelterSearch();
        User user = userList.signup(firstName, lastName, email, password);
        currentUser = user;
        return user;
    }

    /**
     * Creates a new user account.
     * @param type the account role
     * @param firstName the user's first name
     * @param lastName the user's last name
     * @param username the desired username
     * @param password the account password
     * @param email the user's email address
     * @param phoneNumber the user's phone number
     * @param dob the user's date of birth
     * @param location the user's location
     * @return the new user account, or null if it could not be created
     */
    public User createAccount(String type, String firstName, String lastName,
                              String username, String password, String email,
                              String phoneNumber, Date dob, Location location) {
        return userList.createAccount(type, firstName, lastName, username,
                password, email, phoneNumber, dob, location);
    }

    /**
     * Saves user data and clears the current user session.
     */
    public void logout() {
        try {
            userList.save();
        } finally {
            clearSession();
        }
    }

    /**
     * Ends the current session so another account can sign in.
     */
    public void switchAccount() {
        clearSession();
    }

    private void clearSession() {
        clearShelterSearch();
        currentUser = null;
        currentRequest = null;
    }

    /**
     * Creates and saves a help request.
     * @param author the user creating the request
     * @param description details about the needed assistance
     * @param location the location where help is needed
     * @param requiresCertification whether a certified volunteer is needed
     * @param neededSkills the skills needed for the request
     * @param numberOfPeople the number of people needing assistance
     * @param numberOfPets the number of pets needing assistance
     * @param petInfo information about the pets
     * @param status the initial request status
     * @param urgency the request urgency level
     * @return true if the request was created successfully
     */
    public boolean addRequest(User author, String description, Location location,
                              boolean requiresCertification,
                              ArrayList<Skill> neededSkills, int numberOfPeople,
                              int numberOfPets, String petInfo, Status status, Urgency urgency) {
        return addRequest(author, description, location, requiresCertification, neededSkills,
                numberOfPeople, numberOfPets, petInfo, status, urgency, List.of());
    }

    public boolean addRequest(User author, String description, Location location,
                              boolean requiresCertification,
                              ArrayList<Skill> neededSkills, int numberOfPeople,
                              int numberOfPets, String petInfo, Status status, Urgency urgency,
                              List<RequestCategory> categories) {
        if (author == null || description == null || description.isBlank()
                || location == null || numberOfPeople < 0 || numberOfPets < 0
                || status == null || urgency == null) {
            return false;
        }

        HelpRequest request = new HelpRequest(author, description, location,
                requiresCertification, neededSkills, numberOfPeople,
                numberOfPets, petInfo, status, urgency);
        request.setCategories(categories);

        if (!requestList.addRequest(request)) {
            return false;
        }

        if (author.getType().equalsIgnoreCase("Victim")) {
            ((Victim) author).addActiveRequest(request);
        }

        currentRequest = request;
        requestList.save();
        return true;
    }

    /**
    * Cancels and removes a help request when it belongs to the specified user.
    * @param user the user requesting cancellation
    * @param request the request to cancel
    * @return true if the request was cancelled successfully
    */
    public boolean cancelRequest(User user, HelpRequest request) {
        if (user == null || request == null || request.getAuthor() == null
                || !requestList.getRequests().contains(request)
                || !request.getAuthor().getUserID().equals(user.getUserID())
                || request.getStatus() == Status.CANCELLED 
                || request.getStatus() == Status.COMPLETE) {
            return false;
        }

        User volunteer = request.getAssignedVolunteer();
        if (!requestList.removeRequest(request)) {
            return false;
        }

        finalizeCancelledRequest(request, volunteer);
        requestList.save();
        return true;
    }

    /**
     * Adds a shelter when the current user is a system administrator.
     * @param name the shelter name
     * @param location the shelter location
     * @param maxCapacity the maximum shelter capacity
     * @param currentOccupancy the current number of occupants
     * @param allowsPets whether pets are allowed
     * @param isOpen whether the shelter is open
     * @param resources the shelter's available resources
     * @return true if the shelter was added successfully
     */
    public boolean addShelter(String name, Location location, int maxCapacity,
                              int currentOccupancy, boolean allowsPets,
                              boolean isOpen, ArrayList<Resource> resources) {
        if (!verifyAdmin(currentUser)) {
            return false;
        }

        SystemAdmin admin = (SystemAdmin) currentUser;
        return admin.addShelter(name, location, maxCapacity,
                currentOccupancy, allowsPets, isOpen, resources);
    }

    /**
     * Determines whether a user has system administrator permissions.
     * @param user the user to check
     * @return true if the user is a SystemAdmin
     */
    public boolean verifyAdmin(User user) {
        return user instanceof SystemAdmin
                || (user != null && user.getType() != null
                && (user.getType().equalsIgnoreCase("SystemAdmin")
                || user.getType().equalsIgnoreCase("Admin")));
    }

    /**
     * Determines whether a user has shelter manager permissions.
     * @param user the user to check
     * @return true if the user is a ShelterManager
     */
    public boolean verifyShelterManager(User user) {
        return user instanceof ShelterManager
                && user.getType() != null
                && user.getType().equalsIgnoreCase("ShelterManager");
    }

    /**
     * Adds a comment to a help request.
     * @param request the request receiving the comment
     * @param author the user writing the comment
     * @param timestamp the time the comment was created
     * @param text the comment text
     * @return true if the comment was added successfully
     */
    public boolean comment(HelpRequest request, User author, String timestamp,
                           String text) {
        if (request == null || author == null || timestamp == null
                || text == null || text.isBlank()) {
            return false;
        }

        request.addComment(new Comment(author, timestamp, text));
        requestList.save();
        return true;
    }

    /**
     * Returns the current hurricane information.
     * @return the current hurricane data
     */
    public HurricaneData viewHurricaneData() {
        return hurricaneData;
    }

    /**
     * Replaces the current hurricane information.
     * @param hurricaneData the updated hurricane data
     */
    public void updateHurricaneData(HurricaneData hurricaneData) {
        if (hurricaneData != null) {
            this.hurricaneData = hurricaneData;
        }
    }

    /**
     * Returns open requests a volunteer is qualified to accept.
     * @param volunteer the volunteer searching for requests
     * @return the available matching requests
     */
    public ArrayList<HelpRequest> findAvailableRequests(Volunteer volunteer) {
        ArrayList<HelpRequest> matches = new ArrayList<HelpRequest>();

        if (volunteer == null) {
            return matches;
        }

        for (HelpRequest request : requestList.getRequests()) {
            if (volunteer.canAcceptRequest(request)) {
                matches.add(request);
            }
        }

        return matches;
    }
    
    /**
     * Returns all open requests ranked for a volunteer. Requests with matching
    * skills and a nearby location appear first.
    * @param volunteer the volunteer viewing available requests
    * @return the ranked list of open help requests
    */
    public ArrayList<HelpRequest> getRecommendedRequests(Volunteer volunteer) {
        ArrayList<HelpRequest> openRequests = new ArrayList<HelpRequest>();

        if (volunteer == null) {
            return openRequests;
        }

        for (HelpRequest request : requestList.getRequests()) {
            if (request.getStatus() == Status.OPEN) {
                openRequests.add(request);
            }
        }

        openRequests.sort((firstRequest, secondRequest) ->
            Integer.compare(
                    getRecommendationScore(volunteer, secondRequest),
                    getRecommendationScore(volunteer, firstRequest)));

        return openRequests;
    }

    /**
     * Creates an explanation describing why a request is recommended to a
     * volunteer.
     * @param volunteer the volunteer viewing the request
     * @param request the request being evaluated
     * @return a recommendation explanation for the request
     */
    public String getRecommendationExplanation(Volunteer volunteer,
                                            HelpRequest request) {
        if (volunteer == null || request == null) {
            return "No recommendation is available.";
        }

        boolean skillMatch = volunteer.getSkills()
                .containsAll(request.getNeededSkills());
        boolean nearby = isNearby(volunteer.getLocation(), request.getLocation());

        if (skillMatch && nearby) {
            return "Recommended: matches your specialty skills and is located "
                    + "nearby in " + request.getLocation().getCity() + ".";
        }

        if (skillMatch) {
            return "Recommended: matches your specialty skills.";
        }

        if (nearby) {
            return "Recommended: located nearby in "
                    + request.getLocation().getCity() + ".";
        }

        return "Open request: does not currently match your specialty "
                + "or nearby location.";
    }

    /**
     * Formats a request with its recommendation explanation for display.
     * @param volunteer the volunteer viewing the request
     * @param request the request being displayed
     * @return formatted request information and its recommendation explanation
     */
    public String formatRecommendedRequest(Volunteer volunteer, HelpRequest request) {
        String assignedTo = "Unassigned";
        if (request.getAssignedVolunteer() != null) {
            assignedTo = request.getAssignedVolunteer().getUsername();
        }
        return "----------------------------------------\n"
                + "Description: " + request.getDescription() + "\n"
                + "Location: " + request.getLocation() + "\n"
                + "Status: " + request.getStatus().label + "\n"
                + "Assigned to: " + assignedTo + "\n"
                + getRecommendationExplanation(volunteer, request) + "\n";
    }

    /**
     * Calculates a score used to rank an open request for a volunteer.
     * @param volunteer the volunteer being matched
     * @param request the request being ranked
     * @return the request recommendation score
     */
    private int getRecommendationScore(Volunteer volunteer, HelpRequest request) {
        int score = 0;

        if (volunteer.getSkills().containsAll(request.getNeededSkills())) {
            score += 10;
        }

        if (isNearby(volunteer.getLocation(), request.getLocation())) {
            score += 5;
        }

        return score;
    }

    /**
     * Determines whether two locations are in the same city and state.
     * @param firstLocation the first location to compare
     * @param secondLocation the second location to compare
     * @return true when both locations are in the same city and state
     */
    private boolean isNearby(Location firstLocation, Location secondLocation) {
        if (firstLocation == null || secondLocation == null) {
            return false;
        }

        return firstLocation.getCity().equalsIgnoreCase(
                secondLocation.getCity())
                && firstLocation.getState().equalsIgnoreCase(
                secondLocation.getState());
    }

    /**
     * Assigns an eligible open request to a qualified volunteer and persists the update.
     * @param user the volunteer accepting the request
     * @param request the help request to accept
     * @return true if the request was assigned successfully
     */
    public boolean volunteer(User user, HelpRequest request) {
        if (user == null || user.getType() == null
                || !(user.getType().equalsIgnoreCase("Volunteer"))) {
            return false;
        }

        Volunteer volunteer = (Volunteer) user;

        if (!volunteer.canAcceptRequest(request)) {
            return false;
        }

        volunteer.acceptRequest(request);
        if (request.getSelectedShelter() == null
                && (request.getNeededSkills().contains(Skill.TRANSPORTATION)
                || request.getCategories().contains(RequestCategory.SHELTER))) {
            Shelter recommended = getRecommendedShelter(request);
            if (recommended != null) {
                request.setSelectedShelter(recommended);
            }
        }
        currentRequest = request;
        requestList.save();
        return true;
    }

    /**
     * Adds an emergency contact to the currently logged-in user.
     * @param emergencyContact the emergency contact to add
     * @return true if the contact was added successfully
     */
    public boolean addEmergencyContact(EmergencyContact emergencyContact) {
        return getCurrentUser().getEmergencyContacts().add(emergencyContact);
    }

    /**
     * Advances the status of a request assigned to a volunteer from
     * {@link Status#ASSIGNED} to {@link Status#IN_PROGRESS} and persists the update.
     * @param user the volunteer updating the request
     * @param request the assigned request
     * @return true if the status was updated and saved successfully
     */
    public boolean updateRequestStatus(User user, HelpRequest request) {
        if (user == null || user.getType() == null
                || !(user instanceof Volunteer)
                || !(user.getType().equalsIgnoreCase("Volunteer"))
                || request == null) {
            return false;
        }

        Volunteer volunteer = (Volunteer) user;

        if (!volunteer.getAssignedRequests().contains(request)
                || (request.getStatus() != Status.ASSIGNED)) {
            return false;
        }

        Status previousStatus = request.getStatus();
        HelpRequest previousCurrentRequest = currentRequest;
        volunteer.updateRequestStatus(request);
        if (request.getStatus() == previousStatus) {
            return false;
        }
        currentRequest = request;
        try {
            DataWriter.saveRequestsChecked(requestList.getRequests());
        } catch (IOException e) {
            request.setStatus(previousStatus);
            currentRequest = previousCurrentRequest;
            return false;
        }
        return true;
    }

    /**
     * Returns the active assignment for the signed-in volunteer, preferring the
     * currently selected request when it belongs to the volunteer.
     *
     * @return the volunteer's active {@link HelpRequest}, or null if none exists
     */
    public HelpRequest getActiveAssignmentForCurrentVolunteer() {
        if (!(currentUser instanceof Volunteer)) {
            return null;
        }
        Volunteer volunteer = (Volunteer) currentUser;
        if (currentRequest != null
                && currentRequest.isActiveAssignment()
                && volunteer.getAssignedRequests().contains(currentRequest)) {
            return currentRequest;
        }
        for (HelpRequest assigned : volunteer.getAssignedRequests()) {
            if (assigned != null && assigned.isActiveAssignment()) {
                return assigned;
            }
        }
        if (volunteer.getUserID() != null) {
            for (HelpRequest request : requestList.getRequests()) {
                if (request != null && request.isActiveAssignment()
                        && request.getAssignedVolunteer() != null
                        && volunteer.getUserID().equals(request.getAssignedVolunteer().getUserID())) {
                    request.setAssignedVolunteer(volunteer);
                    volunteer.restoreAssignment(request);
                    return request;
                }
            }
        }
        return null;
    }

    /**
     * Returns help requests assigned to the given volunteer, placing active
     * assignments first followed by past assignments in newest-first order.
     *
     * @param volunteer the volunteer whose assignments are requested
     * @return the list of requests assigned to the volunteer
     */
    public ArrayList<HelpRequest> getRequestsForVolunteer(Volunteer volunteer) {
        ArrayList<HelpRequest> active = new ArrayList<HelpRequest>();
        ArrayList<HelpRequest> past = new ArrayList<HelpRequest>();
        if (volunteer == null) {
            return active;
        }
        ArrayList<HelpRequest> all = requestList.getRequests();
        for (int i = all.size() - 1; i >= 0; i--) {
            HelpRequest request = all.get(i);
            if (request == null) {
                continue;
            }
            boolean assignedById = volunteer.getUserID() != null
                    && request.getAssignedVolunteer() != null
                    && volunteer.getUserID().equals(request.getAssignedVolunteer().getUserID());
            boolean assignedByList = volunteer.getAssignedRequests().contains(request);
            if (!assignedById && !assignedByList) {
                continue;
            }
            if (request.isActiveAssignment()) {
                active.add(request);
            } else {
                past.add(request);
            }
        }
        active.addAll(past);
        return active;
    }

    /**
     * Exports trip details for a volunteer's assigned request to the given file path.
     *
     * @param user the volunteer exporting trip details
     * @param request the assigned help request
     * @param fileName the destination file path
     * @throws IOException if writing the trip export file fails
     */
    public void exportTripInfo(User user, HelpRequest request, String fileName) throws IOException {
        if (!(user instanceof Volunteer)) {
            throw new IllegalArgumentException("Only volunteers can export assignment trip details.");
        }
        if (request == null) {
            throw new IllegalArgumentException("No request is currently selected.");
        }
        Volunteer volunteer = (Volunteer) user;
        HelpRequest targetRequest = resolveRequest(request);
        if (targetRequest == null) {
            targetRequest = request;
        }
        Shelter shelter = getRecommendedShelter(targetRequest);
        TripExporter.exportTripInfoChecked(targetRequest, volunteer, shelter, fileName);
    }

    /**
     * Returns the shelter assigned to a shelter manager, resolved against the canonical shelter list.
     * @param manager the shelter manager
     * @return the manager's assigned shelter, or null if none is assigned
     */
    public Shelter getAssignedShelter(ShelterManager manager) {
        if (manager == null || manager.getAssignedShelter() == null) {
            return null;
        }
        Shelter assigned = manager.getAssignedShelter();
        if (assigned.getShelterID() != null) {
            for (Shelter shelter : shelterList.getShelters()) {
                if (assigned.getShelterID().equals(shelter.getShelterID())) {
                    return shelter;
                }
            }
        }
        return assigned;
    }

    /**
     * Returns active incoming help requests (Assigned or In Progress) targeting
     * the shelter manager's assigned shelter.
     * @param manager the shelter manager viewing incoming requests
     * @return the list of matching active incoming requests
     */
    public ArrayList<HelpRequest> getIncomingRequestsForManager(ShelterManager manager) {
        ArrayList<HelpRequest> incoming = new ArrayList<HelpRequest>();
        Shelter assigned = getAssignedShelter(manager);
        if (assigned == null || assigned.getShelterID() == null) {
            return incoming;
        }
        for (HelpRequest request : requestList.getRequests()) {
            if (request != null && request.isActiveAssignment()
                    && request.getSelectedShelter() != null
                    && assigned.getShelterID().equals(request.getSelectedShelter().getShelterID())) {
                incoming.add(request);
            }
        }
        return incoming;
    }

    /**
     * Returns all help requests visible on the admin requests screen (newest first)
     * when the user is a system administrator or shelter manager.
     *
     * @param user the signed-in administrator or shelter manager
     * @return the list of help requests, or an empty list if unauthorized
     */
    public ArrayList<HelpRequest> getRequestsForAdmin(User user) {
        ArrayList<HelpRequest> visible = new ArrayList<HelpRequest>();
        if (!verifyAdmin(user) && !verifyShelterManager(user)) {
            return visible;
        }
        ArrayList<HelpRequest> all = requestList.getRequests();
        for (int i = all.size() - 1; i >= 0; i--) {
            HelpRequest request = all.get(i);
            if (request != null) {
                visible.add(request);
            }
        }
        return visible;
    }

    /**
     * Removes a help request when the user is a system administrator, releases any
     * assigned volunteer, and persists the updated request list via {@link DataWriter}.
     * Rolls back the in-memory removal if saving fails.
     *
     * @param user the signed-in user attempting to remove the request
     * @param request the help request to remove
     * @throws IOException if persisting the updated request list fails
     * @throws IllegalArgumentException if the user lacks admin permissions or the request is missing
     */
    public void removeRequest(User user, HelpRequest request) throws IOException {
        if (!verifyAdmin(user)) {
            throw new IllegalArgumentException("Only system administrators can remove relief requests.");
        }
        HelpRequest canonical = resolveRequest(request);
        if (canonical == null) {
            throw new IllegalArgumentException("This request is no longer in the system.");
        }
        ArrayList<HelpRequest> all = requestList.getRequests();
        int index = all.indexOf(canonical);
        if (index < 0) {
            throw new IllegalArgumentException("This request is no longer in the system.");
        }

        all.remove(index);
        try {
            DataWriter.saveRequestsChecked(all);
        } catch (IOException e) {
            all.add(index, canonical);
            throw e;
        }

        if (canonical.getAuthor() instanceof Victim) {
            ((Victim) canonical.getAuthor()).getActiveRequests().remove(canonical);
        }
        if (canonical.getAssignedVolunteer() instanceof Volunteer) {
            ((Volunteer) canonical.getAssignedVolunteer()).releaseRequest(canonical);
        }
        if (currentRequest == canonical) {
            currentRequest = null;
        }
    }

    /**
     * Returns the selected shelter for a help request, or the closest matching
     * open shelter meeting the request's group size, pet policy, and medical needs.
     *
     * @param request the help request to match
     * @return the recommended shelter, or null if no eligible shelter is available
     */
    public Shelter getRecommendedShelter(HelpRequest request) {
        if (request == null) {
            return null;
        }
        if (request.getSelectedShelter() != null) {
            Shelter selected = request.getSelectedShelter();
            if (selected.getShelterID() != null) {
                for (Shelter shelter : shelterList.getShelters()) {
                    if (selected.getShelterID().equals(shelter.getShelterID())) {
                        return shelter;
                    }
                }
            }
            return selected;
        }
        boolean needsPets = request.getNumberOfPets() > 0;
        boolean needsMedical = request.requiresMedicalStaff()
                || (request.getNeededSkills() != null
                && (request.getNeededSkills().contains(Skill.MEDICAL)
                || request.getNeededSkills().contains(Skill.EMT)));
        int groupSize = Math.max(1, request.getNumberOfPeople());
        ArrayList<Shelter> candidates = shelterList.getShelters(needsPets, needsMedical, groupSize);
        if (candidates.isEmpty()) {
            return null;
        }
        Location origin = request.getLocation();
        if (origin != null) {
            candidates.sort(java.util.Comparator.comparingInt(
                    shelter -> shelterAreaRank(origin, shelter.getLocation())));
        }
        return candidates.get(0);
    }

    /**
     * Checks a family and optional pet into a shelter.
     * @param shelter the shelter receiving the family
     * @param memberNames the names of family members checking in
     * @param pet the pet information, if applicable
     * @return true if the family was checked in successfully
     */
    public boolean checkInFamily(Shelter shelter, ArrayList<String> memberNames, String pet) {
        if (shelter == null || memberNames == null) return false;

        return shelter.checkInFamily(memberNames, pet);
    }

    /**
     * Verifies shelter manager permissions, checks the family and optional pets into the
     * target shelter, transitions the request to {@link Status#COMPLETE}, releases any
     * assigned volunteer, and persists both shelter and request updates via {@link DataWriter}.
     * Rolls back all in-memory changes if validation or persistence fails.
     *
     * @param user the user attempting to complete the request
     * @param request the active incoming help request to complete
     * @param targetShelter the shelter receiving the family, or null to fall back to the
     *                      manager's assigned shelter or the request's selected shelter
     * @param memberNames the names of the family members checking in
     * @param petInfo the pet description, or null/blank when no pets are included
     * @return the shelter the family was checked into
     * @throws IOException if persisting the updated shelter or request data fails
     * @throws IllegalArgumentException if role permissions, request state, or shelter rules fail
     */
    public Shelter completeRequestAndCheckIn(User user, HelpRequest request, Shelter targetShelter,
            ArrayList<String> memberNames, String petInfo) throws IOException {
        if (!verifyShelterManager(user)) {
            throw new IllegalArgumentException("Only shelter managers can complete relief requests.");
        }

        HelpRequest canonicalRequest = resolveRequest(request);
        if (canonicalRequest == null || !canonicalRequest.isActiveAssignment()) {
            throw new IllegalArgumentException("This request is no longer active.");
        }

        ShelterManager manager = (ShelterManager) user;
        Shelter shelter = resolveShelter(targetShelter);
        if (shelter == null) {
            shelter = getAssignedShelter(manager);
        }
        if (shelter == null) {
            shelter = resolveShelter(canonicalRequest.getSelectedShelter());
        }
        if (shelter == null) {
            throw new IllegalArgumentException("No shelter is assigned to check this family into.");
        }
        if (!shelter.isOpen()) {
            throw new IllegalArgumentException("This shelter is closed to arrivals.");
        }

        ArrayList<String> occupantsToCheckIn = memberNames == null
                ? new ArrayList<String>() : memberNames;
        int available = shelter.getAvailableSpaces();
        if (occupantsToCheckIn.size() > available) {
            String shelterName = shelterText(shelter.getName());
            throw new IllegalArgumentException("Not enough space in "
                    + (shelterName.isEmpty() ? "this shelter" : shelterName)
                    + " (" + available + " available, " + occupantsToCheckIn.size() + " needed).");
        }

        boolean hasPet = petInfo != null && !petInfo.trim().isEmpty();
        if (hasPet && !shelter.getAllowsPets()) {
            throw new IllegalArgumentException("This shelter does not allow pets.");
        }

        int previousOccupancy = shelter.getCurrentOccupancy();
        ArrayList<String> previousOccupants = new ArrayList<String>(shelter.getOccupants());
        ArrayList<String> previousPets = new ArrayList<String>(shelter.getPets());
        Status previousStatus = canonicalRequest.getStatus();
        User assignedVolunteer = canonicalRequest.getAssignedVolunteer();
        HelpRequest previousCurrentRequest = currentRequest;

        if (!shelter.checkInFamily(occupantsToCheckIn, petInfo)) {
            throw new IllegalArgumentException(
                    "Unable to check family in: verify shelter capacity and pet policy.");
        }

        canonicalRequest.setStatus(Status.COMPLETE);
        if (assignedVolunteer instanceof Volunteer) {
            ((Volunteer) assignedVolunteer).releaseRequest(canonicalRequest);
        }
        currentRequest = canonicalRequest;

        try {
            DataWriter.saveSheltersChecked(shelterList.getShelters());
            DataWriter.saveRequestsChecked(requestList.getRequests());
        } catch (IOException e) {
            shelter.setCurrentOccupancy(previousOccupancy);
            shelter.setOccupants(previousOccupants);
            shelter.setPets(previousPets);
            canonicalRequest.setStatus(previousStatus);
            if (assignedVolunteer instanceof Volunteer) {
                ((Volunteer) assignedVolunteer).restoreAssignment(canonicalRequest);
            }
            currentRequest = previousCurrentRequest;
            try {
                DataWriter.saveSheltersChecked(shelterList.getShelters());
            } catch (IOException ignored) {
                // Keep original save failure as the primary exception.
            }
            throw e;
        }

        return shelter;
    }

    /**
     * Resolves a help request against the canonical request list by reference or ID.
     *
     * @param request the request to resolve
     * @return the canonical saved request, or null if not found
     */
    private HelpRequest resolveRequest(HelpRequest request) {
        if (request == null) {
            return null;
        }
        if (requestList.getRequests().contains(request)) {
            return request;
        }
        if (request.getRequestID() != null) {
            for (HelpRequest saved : requestList.getRequests()) {
                if (saved != null && request.getRequestID().equals(saved.getRequestID())) {
                    return saved;
                }
            }
        }
        return null;
    }

    /**
     * Resolves a shelter against the canonical shelter list by ID when available.
     *
     * @param shelter the shelter to resolve
     * @return the canonical shelter from {@link ShelterList}, or the input if not listed
     */
    private Shelter resolveShelter(Shelter shelter) {
        if (shelter == null) {
            return null;
        }
        if (shelter.getShelterID() != null) {
            for (Shelter saved : shelterList.getShelters()) {
                if (saved != null && shelter.getShelterID().equals(saved.getShelterID())) {
                    return saved;
                }
            }
        }
        return shelter;
    }

    /**
     * Marks a request complete when the user has manager or administrator permission.
     * @param user the user attempting to complete the request
     * @param request the request to complete
     * @return true if the request was completed successfully
     */
    public boolean completeRequest(User user, HelpRequest request) {
        if (user == null || user.getType() == null
                || (!(user.getType().equalsIgnoreCase("ShelterManager"))
                && !verifyAdmin(user))) {
            System.out.println(
                    "Only a shelter manager can mark a relief request as complete.");
            return false;
        }

        if (request == null
                || !requestList.getRequests().contains(request)
                || (request.getStatus() != Status.ASSIGNED
                && request.getStatus() != Status.IN_PROGRESS)) {
            return false;
        }

        request.setStatus(Status.COMPLETE);

        User assignedVolunteer = request.getAssignedVolunteer();

        if (assignedVolunteer != null
                && assignedVolunteer.getType() != null
                && assignedVolunteer.getType().equalsIgnoreCase("Volunteer")) {
            ((Volunteer) assignedVolunteer).releaseRequest(request);
        }

        currentRequest = request;
        requestList.save();
        return true;
    }

    /**
     * Saves all user data to JSON.
     */
    public void saveUsers() {
        userList.save();
    }

    /**
     * Saves all shelter data to JSON.
     */
    public void saveShelters() {
        shelterList.save();
    }

    /**
     * Saves all help-request data to JSON.
     */
    public void saveRequests() {
        requestList.save();
    }
        /**
     * Updates the current user's name, email, phone number and date of birth, then saves.
     * @param firstName the new first name
     * @param lastName the new last name
     * @param email the new email address
     * @param phoneNumber the new phone number
     * @param dob the new date of birth
     * @return true if a user is logged in and the changes were saved
     */
    public boolean updateContactInfo(String firstName, String lastName, String email,
                                     String phoneNumber, Date dob) {
        if (currentUser == null) {
            return false;
        }
        currentUser.setFirstName(firstName);
        currentUser.setLastName(lastName);
        currentUser.setEmail(email);
        currentUser.setPhoneNumber(phoneNumber);
        currentUser.setDob(dob);
        userList.save();
        return true;
    }

    /**
     * Updates the current user's home location, then saves.
     * @param location the new home location
     * @return true if a user is logged in and the change was saved
     */
    public boolean updateHomeLocation(Location location) {
        if (currentUser == null || location == null) {
            return false;
        }
        currentUser.setLocation(location);
        userList.save();
        return true;
    }

    /**
     * Removes an emergency contact from the current user, then saves.
     * @param emergencyContact the contact to remove
     * @return true if the contact was removed and saved
     */
    public boolean removeEmergencyContact(EmergencyContact emergencyContact) {
        if (currentUser == null || currentUser.getEmergencyContacts() == null) {
            return false;
        }
        if (!currentUser.getEmergencyContacts().remove(emergencyContact)) {
            return false;
        }
        userList.save();
        return true;
    }

    /**
     * Replaces the current user's medical information, then saves.
     * @param medicalInfo the new list of medical information
     * @return true if a user is logged in and the change was saved
     */
    public boolean updateMedicalInfo(ArrayList<String> medicalInfo) {
        if (currentUser == null || medicalInfo == null) {
            return false;
        }
        currentUser.setMedicalInfo(new ArrayList<String>(medicalInfo));
        userList.save();
        return true;
    }
}
