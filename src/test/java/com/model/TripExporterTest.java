package com.model;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.UUID;

import com.location.Address;
import com.location.MapTools;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

public class TripExporterTest {

    @TempDir
    Path tempDirectory;

    private Path tripFile;
    private User victim;
    private Volunteer volunteer;
    private Shelter shelter;
    private HelpRequest request;
    private MapTools mapTools;
    private MockedStatic<MapTools> mockedMapTools;

    @BeforeEach
    public void setup() throws Exception {
        Date dob = new SimpleDateFormat("yyyy-MM-dd").parse("1980-05-12");
        Location familyLocation = new Location("1 Vendue Range", "Charleston", "SC", "29401");
        Location volunteerLocation = new Location("10 King Street", "Charleston", "SC", "29403");
        Location shelterLocation = new Location("20 Meeting Street", "Charleston", "SC", "29402");
        victim = new Victim(UUID.randomUUID(), "Victim", "Frank", "Carter",
                "frankcarter123", "ilovesophie", "frankcarter@gmail.com", "843-111-1111",
                dob, familyLocation, new ArrayList<EmergencyContact>(), new ArrayList<String>());
        volunteer = new Volunteer(UUID.randomUUID(), "Volunteer", "Sophie", "Carter",
                "sophie123", "password", "sophie@example.com", "843-222-2222", dob,
                volunteerLocation, new ArrayList<EmergencyContact>(), new ArrayList<String>(), true);
        shelter = new Shelter("Charleston Shelter", shelterLocation, 100, 2, true, true,
                new ArrayList<Resource>());
        request = new HelpRequest(victim, "Need transportation", familyLocation, false,
                new ArrayList<Skill>(Arrays.asList(Skill.TRANSPORTATION, Skill.MEDICAL)),
                3, 0, "", Status.ASSIGNED, Urgency.HIGH);
        tripFile = tempDirectory.resolve("trip.txt");

        // Keep the real export and filesystem behavior, replacing only the map service.
        mapTools = mock(MapTools.class);
        when(mapTools.getDrivingDirections(any(Address.class), any(Address.class)))
                .thenReturn(new String[] {"Drive to the family", "Stop at the house"},
                        new String[] {"Turn toward the shelter", "Arrive at the shelter"});
        mockedMapTools = mockStatic(MapTools.class);
        mockedMapTools.when(MapTools::getInstance).thenReturn(mapTools);
    }

    @AfterEach
    public void tearDown() {
        if (mockedMapTools != null) {
            mockedMapTools.close();
        }

        Thread.interrupted();
    }

        @Test
    void testWritingFamilyMemberContactInfo() throws Exception {
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Phone: 843-111-1111\n"));
        assertTrue(saved.contains("Email: frankcarter@gmail.com\n"));
        assertFalse(saved.contains("sophie@example.com"));
    }

    @Test
    void testWritingNoEmergencyContacts() throws Exception {
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertEquals(2, saved.split("Name: ", -1).length - 1);
        assertFalse(saved.contains("Phone Number:"));
    }

    @Test
    void testWritingOneEmergencyContact() throws Exception {
        victim.getEmergencyContacts().add(new EmergencyContact("Alex", "Carter", 18,
                "alex@example.com", "843-333-3333", "Child"));
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Name: Alex Carter\nAge: 18\n"
                + "Phone Number: 843-333-3333\nEmail: alex@example.com\n"));
    }

    @Test
    void testWritingMultipleEmergencyContacts() throws Exception {
        victim.getEmergencyContacts().add(new EmergencyContact("Alex", "Carter", 18,
                "alex@example.com", "843-333-3333", "Child"));
        victim.getEmergencyContacts().add(new EmergencyContact("Pat", "Jones", 65,
                "pat@example.com", "843-444-4444", "Parent"));
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        int firstContact = saved.indexOf("Name: Alex Carter");
        int secondContact = saved.indexOf("Name: Pat Jones");
        assertTrue(firstContact >= 0);
        assertTrue(secondContact > firstContact);
        assertTrue(saved.contains("Age: 65\nPhone Number: 843-444-4444\nEmail: pat@example.com"));
    }

    @Test
    void testWritingNoPets() throws Exception {
        request.setPetInfo("Old pet information");
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Pet(s): No\n"));
        assertFalse(saved.contains("Pet Info:"));
    }

    @Test
    void testWritingPets() throws Exception {
        request.setNumberOfPets(2);
        request.setPetInfo("Two small dogs");
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Pet(s): Yes\nPet Info: Two small dogs\n"));
        assertFalse(saved.contains("Pet(s): No"));
    }

    @Test
    void testWritingRequestLocation() throws Exception {
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Location: 1 Vendue Range, Charleston, SC 29401\n"));
    }

    @Test
    void testWritingLocationDifferentFromAuthor() throws Exception {
        request.setLocation(new Location("30 Broad Street", "Columbia", "SC", "29201"));
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Location: 30 Broad Street, Columbia, SC 29201\n"));
    }

    @Test
    void testWritingAssistanceNeeded() throws Exception {
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Assistance Needed: Transportation Medical \n"));
    }

    @Test
    void testWritingNoAssistanceSkills() throws Exception {
        request.getNeededSkills().clear();
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Assistance Needed: \nDescription:"));
    }

    @Test
    void testWritingDescription() throws Exception {
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Description: Need transportation\n"));
    }

    @Test
    void testWritingDescriptionWithSpecialCharacters() throws Exception {
        request.setDescription("Bring \"large\" van\nUse side entrance");
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Description: Bring \"large\" van\nUse side entrance\n"));
    }

    @Test
    void testWritingTripReplacesExistingFile() throws Exception {
        Files.writeString(tripFile, "Old trip details that must be replaced");
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertFalse(saved.contains("Old trip details"));
        assertEquals(1, saved.split("Trip Information", -1).length - 1);
    }

    @Test
    void testWritingTripWithSpaceInFileName() throws Exception {
        tripFile = tempDirectory.resolve("Frank Carter trip.txt");
        TripExporter.exportTripInfo(request, volunteer, shelter, tripFile.toString());
        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Name: Frank Carter"));
    }

    @Test
    void testExportTripInfoCheckedHandlesNullDobAndMissingDirections() throws Exception {
        victim.setDob(null);
        when(mapTools.getDrivingDirections(any(Address.class), any(Address.class)))
                .thenThrow(new IllegalStateException("MAP_API_KEY environment variable has not been set."));

        TripExporter.exportTripInfoChecked(request, volunteer, null, tripFile.toString());

        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Age: Unknown\n"));
        assertTrue(saved.contains("Driving directions unavailable:"));
        assertTrue(saved.contains("Shelter Name: None selected"));
    }

    @Test
    void testExportTripInfoCheckedRejectsMissingArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> TripExporter.exportTripInfoChecked(null, volunteer, shelter, tripFile.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> TripExporter.exportTripInfoChecked(request, null, shelter, tripFile.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> TripExporter.exportTripInfoChecked(request, volunteer, shelter, "  "));
    }

    @Test
    void testExportIncludesFamilyDetailsEmergencyContactShelterInfoAndNumberedDirections() throws Exception {
        victim.getMedicalInfo().add("Asthma inhaler");
        victim.getEmergencyContacts().add(new EmergencyContact("Deborah", "Carter", 42,
                "deborah@example.com", "843-555-0100", "Spouse"));

        TripExporter.exportTripInfoChecked(request, volunteer, shelter, tripFile.toString());

        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Group Size: 3\n"));
        assertTrue(saved.contains("Medical Info: Asthma inhaler\n"));
        assertTrue(saved.contains("Emergency Contacts:\nName: Deborah Carter"));
        assertTrue(saved.contains("Relationship: Spouse\n"));
        assertTrue(saved.contains("Directions to Location"));
        assertTrue(saved.contains("1. Drive to the family\n2. Stop at the house\n"));
        assertTrue(saved.contains("Directions to Shelter"));
        assertTrue(saved.contains("1. Turn toward the shelter\n2. Arrive at the shelter\n"));
        assertTrue(saved.contains("Shelter Information"));
        assertTrue(saved.contains("Shelter Name: Charleston Shelter\n"));
        assertTrue(saved.contains("Status: Open\n"));
        assertTrue(saved.contains("Available Spaces: 98\n"));
        assertTrue(saved.contains("Allows Pets: Yes\n"));
        assertTrue(saved.contains("Medical Staff: No\n"));
    }

    @Test
    void testExportHandlesNullEmergencyContactsAndEmptyDirections() throws Exception {
        User authorWithoutContactList = new Victim(UUID.randomUUID(), "Victim", "Sam", "Ray",
                "samray", "pw", "sam@example.com", "843-999-0000", null,
                request.getLocation(), null, null);
        HelpRequest guestListRequest = new HelpRequest(authorWithoutContactList, "Need ride",
                request.getLocation(), false, new ArrayList<Skill>(), 2, 0, "", Status.ASSIGNED, Urgency.MEDIUM);
        when(mapTools.getDrivingDirections(any(Address.class), any(Address.class)))
                .thenReturn(new String[0]);

        TripExporter.exportTripInfoChecked(guestListRequest, volunteer, shelter, tripFile.toString());

        String saved = Files.readString(tripFile);
        assertTrue(saved.contains("Name: Sam Ray\n"));
        assertTrue(saved.contains("No turn-by-turn directions returned.\n"));
        assertFalse(saved.contains("Emergency Contacts:"));
    }

}
