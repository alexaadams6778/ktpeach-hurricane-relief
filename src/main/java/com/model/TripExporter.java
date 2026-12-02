package com.model;

import java.io.FileWriter;
import java.io.IOException;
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
        try (FileWriter fileWriter = new FileWriter(fileName)) {
            User author = request.getAuthor();
            fileWriter.write("------------------------- Trip Information ------------------------\n");
            fileWriter.write("Family Member Info:\n");
            if (author != null) {
                String fullName = ((author.getFirstName() == null ? "" : author.getFirstName().trim()) + " "
                        + (author.getLastName() == null ? "" : author.getLastName().trim())).trim();
                fileWriter.write("Name: " + (fullName.isEmpty() ? "Guest" : fullName) + "\n");
                if (author.getDob() != null) {
                    LocalDate birthday = author.getDob().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                    int age = Period.between(birthday, LocalDate.now()).getYears();
                    fileWriter.write("Age: " + age + "\n");
                } else {
                    fileWriter.write("Age: Unknown\n");
                }
                String phone = author.getPhoneNumber() != null ? author.getPhoneNumber() : request.getGuestPhoneNumber();
                fileWriter.write("Phone: " + (phone == null ? "N/A" : phone) + "\n");
                fileWriter.write("Email: " + (author.getEmail() == null ? "N/A" : author.getEmail()) + "\n\n");
                for (String familyMember : getFamilyMemberInfo(author)) {
                    fileWriter.write(familyMember + "\n");
                }
            } else {
                fileWriter.write("Name: Guest\n");
                fileWriter.write("Age: Unknown\n");
                String phone = request.getGuestPhoneNumber();
                fileWriter.write("Phone: " + (phone == null ? "N/A" : phone) + "\n");
                fileWriter.write("Email: N/A\n\n");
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

            if (shelter != null) {
                fileWriter.write("\nShelter Name: " + shelter.getName()
                        + "\nAddress: " + (shelter.getLocation() == null ? "N/A" : shelter.getLocation()));
            } else {
                fileWriter.write("\nShelter Name: None selected\nAddress: N/A");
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
            if (directions != null) {
                for (String step : directions) {
                    fileWriter.write(step + "\n");
                }
            }
            fileWriter.write("\n");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fileWriter.write("Driving directions interrupted.\n\n");
        } catch (IOException | IllegalStateException e) {
            fileWriter.write("Driving directions unavailable: " + e.getMessage() + "\n\n");
        }
    }

    /**
     * Creates formatted emergency-contact information for a request author.
     *
     * @param user the request author
     * @return formatted emergency-contact information
     */
    private static ArrayList<String> getFamilyMemberInfo(User user) {
        ArrayList<String> familyMemberInfo = new ArrayList<String>();
        for (EmergencyContact emergencyContact : user.getEmergencyContacts()) {
            familyMemberInfo.add(emergencyContact + "\n");
        }
        return familyMemberInfo;
    }
}