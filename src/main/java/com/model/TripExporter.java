package com.model;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.ArrayList;

import com.location.Address;
import com.location.MapTools;

/**
 * @author KTPeach
 * Exports trip details for a volunteer assigned to a help request.
 * The exported text file includes family information, needs,
 * shelter information, and driving directions.
 */
public class TripExporter {

    /**
     * Exports trip information for a volunteer, request, and selected shelter.
     *
     * @param request the help request being handled
     * @param volunteer the volunteer assigned to the request
     * @param shelter the shelter selected for the request
     * @param fileName the name of the text file to create
     */
    public static void exportTripInfo(HelpRequest request, Volunteer volunteer,
                                      Shelter shelter, String fileName) {
        try {
            exportTripInfoChecked(request, volunteer, shelter, fileName);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Exports trip information for a volunteer, request, and shelter, throwing
     * an {@link IOException} if the destination file cannot be written.
     *
     * @param request the help request being handled
     * @param volunteer the volunteer assigned to the request
     * @param shelter the shelter selected for the request, or null if none is set
     * @param fileName the destination file path
     * @throws IOException if the file cannot be created or written
     */
    public static void exportTripInfoChecked(HelpRequest request, Volunteer volunteer,
                                             Shelter shelter, String fileName) throws IOException {
        if (request == null || volunteer == null || fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("Request, volunteer, and file path are required.");
        }

        MapTools mapTools = MapTools.getInstance();
        try (FileWriter fileWriter = new FileWriter(fileName, StandardCharsets.UTF_8)) {
            User author = request.getAuthor();
            fileWriter.write("------------------------- Trip Information ------------------------\n");
            fileWriter.write("Family Member Info:\n");
            if (author != null) {
                String fullName = ((author.getFirstName() == null ? "" : author.getFirstName().trim()) + " "
                        + (author.getLastName() == null ? "" : author.getLastName().trim())).trim();
                fileWriter.write("Name: " + (fullName.isEmpty() ? "Guest" : fullName) + "\n");
                if (author.getDob() != null) {
                    LocalDate birthday = Instant.ofEpochMilli(author.getDob().getTime())
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate();
                    int age = Period.between(birthday, LocalDate.now()).getYears();
                    fileWriter.write("Age: " + age + "\n");
                } else {
                    fileWriter.write("Age: Unknown\n");
                }
                String phone = author.getPhoneNumber() != null ? author.getPhoneNumber() : request.getGuestPhoneNumber();
                fileWriter.write("Phone: " + (phone == null ? "N/A" : phone) + "\n");
                fileWriter.write("Email: " + (author.getEmail() == null ? "N/A" : author.getEmail()) + "\n");
                fileWriter.write("Group Size: " + request.getNumberOfPeople() + "\n");
                String medicalSummary = formatMedicalInfo(author.getMedicalInfo());
                if (!medicalSummary.isEmpty()) {
                    fileWriter.write("Medical Info: " + medicalSummary + "\n");
                }
                ArrayList<String> contacts = getFamilyMemberInfo(author);
                if (!contacts.isEmpty()) {
                    fileWriter.write("\nEmergency Contacts:\n");
                    for (String familyMember : contacts) {
                        fileWriter.write(familyMember + "\n");
                    }
                } else {
                    fileWriter.write("\n");
                }
            } else {
                fileWriter.write("Name: Guest\n");
                fileWriter.write("Age: Unknown\n");
                String phone = request.getGuestPhoneNumber();
                fileWriter.write("Phone: " + (phone == null ? "N/A" : phone) + "\n");
                fileWriter.write("Email: N/A\n");
                fileWriter.write("Group Size: " + request.getNumberOfPeople() + "\n\n");
            }

            if (request.getNumberOfPets() != 0) {
                fileWriter.write("Pet(s): Yes\nPet Info: "
                        + (request.getPetInfo() == null ? "" : request.getPetInfo()) + "\n");
            } else {
                fileWriter.write("Pet(s): No\n");
            }
            fileWriter.write("Location: " + (request.getLocation() == null ? "N/A" : request.getLocation()) + "\n");
            fileWriter.write("Assistance Needed: ");
            if (request.getNeededSkills() != null) {
                for (Skill skill : request.getNeededSkills()) {
                    if (skill != null) {
                        fileWriter.write(skill.label + " ");
                    }
                }
            }
            fileWriter.write("\nDescription: "
                    + (request.getDescription() == null ? "" : request.getDescription()) + "\n");

            Address volunteerAddress = toAddress(volunteer.getLocation());
            Address pickupAddress = toAddress(request.getLocation());
            Address shelterAddress = shelter == null ? null : toAddress(shelter.getLocation());

            writeDirectionsSection(fileWriter, mapTools,
                    "------------------------- Directions to Location -------------------------",
                    volunteerAddress, pickupAddress);
            writeDirectionsSection(fileWriter, mapTools,
                    "------------------------- Directions to Shelter -------------------------",
                    pickupAddress, shelterAddress);

            fileWriter.write("------------------------- Shelter Information -------------------------\n");
            if (shelter != null) {
                String shelterName = shelter.getName() == null || shelter.getName().isBlank()
                        ? "Unnamed Shelter" : shelter.getName().trim();
                fileWriter.write("Shelter Name: " + shelterName + "\n");
                fileWriter.write("Address: " + (shelter.getLocation() == null ? "N/A" : shelter.getLocation()) + "\n");
                fileWriter.write("Status: " + (shelter.isOpen() ? "Open" : "Closed") + "\n");
                fileWriter.write("Available Spaces: " + shelter.getAvailableSpaces() + "\n");
                fileWriter.write("Allows Pets: " + (shelter.getAllowsPets() ? "Yes" : "No") + "\n");
                fileWriter.write("Medical Staff: " + (shelter.hasMedicalStaff() ? "Yes" : "No") + "\n");
            } else {
                fileWriter.write("Shelter Name: None selected\nAddress: N/A\n");
            }
        }
    }

    /**
     * Converts a model {@link Location} to a routing {@link Address}.
     *
     * @param location the location to convert
     * @return the converted address, or null if the location is null
     */
    private static Address toAddress(Location location) {
        if (location == null) {
            return null;
        }
        return new Address(
                location.getAddress(),
                location.getCity(),
                location.getState(),
                location.getZipCode());
    }

    /**
     * Writes a driving-directions section into the exported trip file, falling back
     * gracefully if addresses are missing or map directions cannot be retrieved.
     *
     * @param fileWriter the open trip file writer
     * @param mapTools the map tools service
     * @param header the section banner line
     * @param start the starting address
     * @param end the destination address
     * @throws IOException if writing to the file fails
     */
    private static void writeDirectionsSection(FileWriter fileWriter, MapTools mapTools,
                                               String header, Address start, Address end) throws IOException {
        fileWriter.write("\n" + header + "\n");
        if (start == null || end == null || start.toString().isBlank() || end.toString().isBlank()) {
            fileWriter.write("Driving directions unavailable: missing address information.\n\n");
            return;
        }
        try {
            String[] directions = mapTools.getDrivingDirections(start, end);
            int stepNumber = 1;
            if (directions != null) {
                for (String step : directions) {
                    if (step != null && !step.isBlank()) {
                        fileWriter.write(stepNumber + ". " + step.trim() + "\n");
                        stepNumber++;
                    }
                }
            }
            if (stepNumber == 1) {
                fileWriter.write("No turn-by-turn directions returned.\n");
            }
            fileWriter.write("\n");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fileWriter.write("Driving directions interrupted.\n\n");
        } catch (IOException | IllegalStateException | IllegalArgumentException e) {
            fileWriter.write("Driving directions unavailable: " + e.getMessage() + "\n\n");
        }
    }

    /**
     * Formats non-blank medical notes for a user into a comma-separated summary.
     *
     * @param medicalInfo the user's medical notes
     * @return the formatted summary, or an empty string when none exist
     */
    private static String formatMedicalInfo(ArrayList<String> medicalInfo) {
        if (medicalInfo == null || medicalInfo.isEmpty()) {
            return "";
        }
        ArrayList<String> entries = new ArrayList<String>();
        for (String item : medicalInfo) {
            if (item != null && !item.isBlank()) {
                entries.add(item.trim());
            }
        }
        return String.join(", ", entries);
    }

    /**
     * Creates formatted emergency-contact information for a request author.
     *
     * @param user the request author
     * @return formatted emergency-contact information
     */
    private static ArrayList<String> getFamilyMemberInfo(User user) {
        ArrayList<String> familyMemberInfo = new ArrayList<String>();
        if (user == null || user.getEmergencyContacts() == null) {
            return familyMemberInfo;
        }
        for (EmergencyContact emergencyContact : user.getEmergencyContacts()) {
            if (emergencyContact == null) {
                continue;
            }
            String relationship = emergencyContact.getRelationship();
            if (relationship != null && !relationship.isBlank()) {
                familyMemberInfo.add(emergencyContact + "\nRelationship: " + relationship.trim() + "\n");
            } else {
                familyMemberInfo.add(emergencyContact + "\n");
            }
        }
        return familyMemberInfo;
    }
}