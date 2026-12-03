package com.model;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;

/**
 * @author KTPeach
 * DataWriter, converts users, shelters, and requests to JSON and saves them to files.
 */

public class DataWriter extends DataConstants {
    
    /**
     * Saves the current shelters to their JSON file.
     */
    public static void saveShelters() {
        try {
            saveSheltersChecked(ShelterList.getInstance().getShelters());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Writes the full shelter list atomically to JSON so callers only report
     * success after shelter updates are persisted.
     *
     * @param shelters the shelters to serialize
     * @throws IOException if the shelters file cannot be located or written
     */
    public static void saveSheltersChecked(ArrayList<Shelter> shelters) throws IOException {
        JSONArray jsonShelters = new JSONArray();
        try {
            if (shelters != null) {
                for (Shelter shelter : shelters) {
                    jsonShelters.add(getShelterJSON(shelter));
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("A shelter could not be converted to JSON.", e);
        }
        String fileName = getFileWritingPath(SHELTER_FILE_NAME, SHELTER_FILE_NAME_JSON);
        if (fileName.isEmpty()) {
            throw new IOException("Could not locate shelters.json.");
        }
        Path destination = Paths.get(fileName).toAbsolutePath();
        Path temporary = Files.createTempFile(destination.getParent(), "shelters-", ".tmp");
        try {
            Files.writeString(temporary, jsonShelters.toJSONString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Converts the shelter to a JSONObject
     * @param shelter the shelter as a Shelter object
     * @return a JSONObject containing the shelter data
     */

    private static JSONObject getShelterJSON(Shelter shelter) {
        JSONObject shelterDetails = new JSONObject();
        shelterDetails.put(SHELTER_ID, shelter.getShelterID().toString());
        shelterDetails.put(SHELTER_NAME, shelter.getName());
        shelterDetails.put(SHELTER_LOCATION, getLocationJSON(shelter.getLocation()));
        shelterDetails.put(SHELTER_MAXCAPACITY, shelter.getMaxCapacity());
        shelterDetails.put(SHELTER_CURRENTOCCUPANCY, shelter.getCurrentOccupancy());
        shelterDetails.put(SHELTER_ALLOWSPETS, shelter.getAllowsPets());
        shelterDetails.put(SHELTER_ISOPEN, shelter.isOpen());
        JSONArray availableResourcesJSON = new JSONArray();
        for (Resource resource : shelter.getAvailableResources()) {
            availableResourcesJSON.add(getResourcesJSON(resource));
        }
        shelterDetails.put(SHELTER_RESOURCES, availableResourcesJSON);

        JSONArray occupantsJSON = new JSONArray();
        if (shelter.getOccupants() != null) {
            occupantsJSON.addAll(shelter.getOccupants());
        }
        shelterDetails.put(SHELTER_OCCUPANTS, occupantsJSON);

        JSONArray petsJSON = new JSONArray();
        if (shelter.getPets() != null) {
            petsJSON.addAll(shelter.getPets());
        }
        shelterDetails.put(SHELTER_PETS, petsJSON);

        shelterDetails.put(SHELTER_HASMEDICALSTAFF, shelter.hasMedicalStaff());

        return shelterDetails;
    }

    /**
     * Converts the resource to a JSONObject
     * @param resource the resource as a Resource object
     * @return a JSONObject containing the resource data
     */

    private static JSONObject getResourcesJSON(Resource resource) {
        JSONObject resourceJSON = new JSONObject();
        resourceJSON.put(RESOURCE_NAME, resource.getName());
        resourceJSON.put(RESOURCE_QUANTITY, resource.getQuantity());
        resourceJSON.put(RESOURCE_UNIT, resource.getUnit());
        return resourceJSON;
    }

    /**
     * Saves the current users to their JSON file
     */

    public static void saveUsers() {
        try {
            saveUsersChecked(UserList.getInstance().getUsers());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** Writes a complete snapshot; callers only report success after the file is saved. */
    public static void saveUsersChecked(ArrayList<User> users) throws IOException {
        JSONArray jsonUsers = new JSONArray();
        for (User user : users) {
            jsonUsers.add(getUserJSON(user));
        }
        String fileName = getFileWritingPath(USER_FILE_NAME, USER_FILE_NAME_JSON);
        if (fileName.isEmpty()) throw new IOException("Could not locate users.json.");
        Path destination = Paths.get(fileName).toAbsolutePath();
        Path temporary = Files.createTempFile(destination.getParent(), "users-", ".tmp");
        try {
            Files.writeString(temporary, jsonUsers.toJSONString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }


    /**
     * Converts the user to a JSONObject
     * @param user the user as a User object
     * @return a JSONObject containing the user data
     */

    public static JSONObject getUserJSON(User user) {
        JSONObject userDetails = new JSONObject();
        userDetails.put(USER_ID, user.getUserID().toString());
        userDetails.put(USER_TYPE, user.getType());
        userDetails.put(USER_FIRSTNAME, user.getFirstName());
        userDetails.put(USER_LASTNAME, user.getLastName());
        userDetails.put(USER_USERNAME, user.getUsername());
        userDetails.put(USER_PASSWORD, user.getPassword());
        userDetails.put(USER_EMAIL, user.getEmail());
        userDetails.put(USER_PHONENUMBER, user.getPhoneNumber());
        userDetails.put(USER_DOB, user.getDob() == null ? null
                : new java.text.SimpleDateFormat("yyyy-MM-dd").format(user.getDob()));
        userDetails.put(USER_LOCATION, getLocationJSON(user.getLocation()));
        JSONArray emergencyContactsJSON = new JSONArray();
        for (EmergencyContact emergencyContact : user.getEmergencyContacts()) {
            emergencyContactsJSON.add(getEmergencyContactsJSON(emergencyContact));
        }
        userDetails.put(USER_EMERGENCYCONTACTS, emergencyContactsJSON);
        userDetails.put(USER_MEDICALINFO, user.getMedicalInfo());

        if(user instanceof ShelterManager) {
            ShelterManager manager = (ShelterManager) user;
            Shelter assigned = manager.getAssignedShelter();
            userDetails.put(USER_ASSIGNEDSHELTER, assigned != null ? assigned.getShelterID().toString() : null);
        } else if(user instanceof Volunteer) {
            Volunteer volunteer = (Volunteer) user;
            userDetails.put(USER_HASVEHICLE, volunteer.hasVehicle());
            userDetails.put(USER_VEHICLEDESCRIPTION, volunteer.getVehicleDescription());
            JSONArray skillsJSON = new JSONArray();
            for (Skill skill : volunteer.getSkills()) {
                skillsJSON.add(skill.name());
            }
            userDetails.put(USER_SKILLS, skillsJSON);
            JSONArray certificationsJSON = new JSONArray();
            certificationsJSON.addAll(volunteer.getCertifications());
            userDetails.put(USER_CERTIFICATIONS, certificationsJSON);
            userDetails.put(USER_APPROVED, volunteer.isApproved());
        }

        return userDetails;
    }

    /**
     * Converts the location to a JSONObject
     * @param location the location as a Location object
     * @return a JSONObject containing the location data
     */

    private static JSONObject getLocationJSON(Location location) {
        JSONObject locationJSON = new JSONObject();
        if (location == null) return locationJSON;
        locationJSON.put(LOCATION_ADDRESS, location.getAddress());
        locationJSON.put(LOCATION_CITY, location.getCity());
        locationJSON.put(LOCATION_STATE, location.getState());
        locationJSON.put(LOCATION_ZIPCODE, location.getZipCode());
        return locationJSON;
    }

    /**
     * Converts the emergency contact to a JSONObject
     * @param emergencyContact the emergency contact as an EmergencyContact object
     * @return a JSONObject containing the emergency contact data
     */

    private static JSONObject getEmergencyContactsJSON(EmergencyContact emergencyContact) {
        JSONObject emergencyContactJSON = new JSONObject();
        emergencyContactJSON.put(CONTACT_FIRSTNAME, emergencyContact.getFirstName());
        emergencyContactJSON.put(CONTACT_LASTNAME, emergencyContact.getLastName());
        emergencyContactJSON.put(CONTACT_AGE, emergencyContact.getAge());
        emergencyContactJSON.put(CONTACT_EMAIL, emergencyContact.getEmail());
        emergencyContactJSON.put(CONTACT_PHONENUMBER, emergencyContact.getPhoneNumber());
        emergencyContactJSON.put(CONTACT_RELATIONSHIP, emergencyContact.getRelationship());
        return emergencyContactJSON;
    }

    /**
     * Saves the current requests to their JSON file
     */

    public static void saveRequests() {
        try {
            saveRequestsChecked(RequestList.getInstance().getRequests());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** Propagates failures so shelter selection cannot falsely report success. */
    public static void saveRequestsChecked(ArrayList<HelpRequest> requests) throws IOException {
        JSONArray jsonRequests = new JSONArray();
        try {
            for (HelpRequest request : requests) jsonRequests.add(getRequestJSON(request));
        } catch (RuntimeException e) {
            throw new IOException("A request could not be converted to JSON.", e);
        }
        String fileName = getFileWritingPath(REQUEST_FILE_NAME, REQUEST_FILE_NAME_JSON);
        if (fileName.isEmpty()) throw new IOException("Could not locate requests.json.");
        Path destination = Paths.get(fileName).toAbsolutePath();
        Path temporary = Files.createTempFile(destination.getParent(), "requests-", ".tmp");
        try {
            Files.writeString(temporary, jsonRequests.toJSONString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Converts the help request to a JSONObject
     * @param request the help request as a HelpRequest object
     * @return a JSONObject containing the help request data
     */

    public static JSONObject getRequestJSON(HelpRequest request) {
        JSONObject requestDetails = new JSONObject();
        requestDetails.put(REQUEST_ID, request.getRequestID().toString());
        requestDetails.put(REQUEST_AUTHOR, request.getAuthor().getUserID().toString());
        requestDetails.put(REQUEST_DESCRIPTION, request.getDescription());
        if (request.getTopic() != null) {
            requestDetails.put(REQUEST_TOPIC, request.getTopic());
        }
        if (!request.getCategories().isEmpty()) {
            JSONArray categories = new JSONArray();
            request.getCategories().forEach(category -> categories.add(category.name()));
            requestDetails.put(REQUEST_CATEGORIES, categories);
        }
        requestDetails.put(REQUEST_LOCATION, getLocationJSON(request.getLocation()));
        requestDetails.put(REQUEST_REQUIRESCERTIFICATION, request.requiresCertification());
        JSONArray skills = new JSONArray();
        for (Skill skill : request.getNeededSkills()) {
            skills.add(skill.name());
        }
        requestDetails.put(REQUEST_NEEDEDSKILLS, skills);
        requestDetails.put(REQUEST_NUMBEROFPEOPLE, request.getNumberOfPeople());
        requestDetails.put(REQUEST_NUMBEROFPETS, request.getNumberOfPets());
        requestDetails.put(REQUEST_PETINFO, request.getPetInfo());
        requestDetails.put(REQUEST_STATUS, request.getStatus().name());
        requestDetails.put(REQUEST_URGENCY, request.getUrgency().name());
        requestDetails.put(REQUEST_HURRICANEDATA, getHurricaneDataJSON(request.getHurricaneData()));
        requestDetails.put(REQUEST_COMMENTTHREAD, getCommentsJSON(request.getCommentThread()));

        User assignedVolunteer = request.getAssignedVolunteer();
        requestDetails.put(REQUEST_ASSIGNEDVOLUNTEER, assignedVolunteer != null ? assignedVolunteer.getUserID().toString() : null);
        Shelter selectedShelter = request.getSelectedShelter();
        requestDetails.put(REQUEST_SELECTEDSHELTER,
                selectedShelter == null ? null : selectedShelter.getShelterID().toString());
        requestDetails.put(REQUEST_REQUIRESMEDICALSTAFF, request.requiresMedicalStaff());

        return requestDetails;

    }

    /**
     * Converts the hurricane data to a JSONObject
     * @param hurricaneData the hurricane information as a HurricaneData object
     * @return a JSONObject containing the hurricane data
     */

    private static JSONObject getHurricaneDataJSON(HurricaneData hurricaneData) {
        JSONObject hurricaneDataJSON = new JSONObject();
        hurricaneDataJSON.put(HURRICANE_WINDSPEEDS, hurricaneData.getWindSpeeds());
        hurricaneDataJSON.put(HURRICANE_CATEGORY, hurricaneData.getCategory());
        return hurricaneDataJSON;
    }

    /**
     * Converts the comment thread to a JSONObject
     * @param comments the comments as an ArrayList of Comment objects
     * @return a JSONArray of comments
     */

    private static JSONArray getCommentsJSON(ArrayList<Comment> comments) {
        JSONArray commentsJSON = new JSONArray();
        for (Comment comment : comments) {
            JSONObject commentJSON = new JSONObject();
            commentJSON.put(REQUEST_AUTHOR, comment.getAuthor().getUserID().toString());
            commentJSON.put(COMMENT_TIMESTAMP, comment.getTimestamp());
            commentJSON.put(COMMENT_TEXT, comment.getText());
            commentsJSON.add(commentJSON);
        }
        return commentsJSON;
    }

    private static String getFileWritingPath(String PATH_NAME, String JUNIT_PATH_NAME) {
		try {
			if(isJUnitTest()){
				URI url = DataWriter.class.getResource(JUNIT_PATH_NAME).toURI();
				return Paths.get(url).toString();
			} else {
				return PATH_NAME;
			}
		} catch(Exception e){
			System.out.println("Difficulty getting resource path");
			return "";
		}
	}
}
