package com.model;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.location.Address;
import com.location.MapTools;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

public class HurricaneReliefSystemTest {

    private HurricaneReliefSystem system;
    private UserList userList;
    private RequestList requestList;
    private ShelterList shelterList;
    private ArrayList<User> originalUsers;
    private ArrayList<HelpRequest> originalRequests;
    private ArrayList<Shelter> originalShelters;
    private MockedStatic<DataWriter> mockedDataWriter;
    private Date dob;
    private Location charlestonLocation;

    @BeforeEach
    public void setup() throws Exception {
        mockedDataWriter = mockStatic(DataWriter.class);

        system = HurricaneReliefSystem.getInstance();
        userList = UserList.getInstance();
        requestList = RequestList.getInstance();
        shelterList = ShelterList.getInstance();

        system.logout();

        originalUsers = new ArrayList<User>(userList.getUsers());
        originalRequests = new ArrayList<HelpRequest>(requestList.getRequests());
        originalShelters = new ArrayList<Shelter>(shelterList.getShelters());

        userList.getUsers().clear();
        requestList.getRequests().clear();
        shelterList.getShelters().clear();

        dob = new SimpleDateFormat("yyyy-MM-dd").parse("1990-04-12");
        charlestonLocation = new Location(
                "120 Broad Street", "Charleston", "SC", "29401");
    }

    @AfterEach
    public void tearDown() {
        system.logout();

        userList.getUsers().clear();
        userList.getUsers().addAll(originalUsers);

        requestList.getRequests().clear();
        requestList.getRequests().addAll(originalRequests);

        shelterList.getShelters().clear();
        shelterList.getShelters().addAll(originalShelters);

        if (mockedDataWriter != null) {
            mockedDataWriter.close();
        }
    }

    private Victim createVictim(String username) {
        return new Victim(UUID.randomUUID(), "Victim", "Frank", "Carter",
                username, "password", "frank@example.com", "843-111-1111",
                dob, charlestonLocation, new ArrayList<EmergencyContact>(),
                new ArrayList<String>());
    }

    private Volunteer createVolunteer(String username) {
        Volunteer volunteer = new Volunteer(UUID.randomUUID(), "Volunteer",
                "Rosa", "Delgado", username, "password",
                "rosa@example.com", "843-222-2222", dob,
                charlestonLocation, new ArrayList<EmergencyContact>(),
                new ArrayList<String>(), true);
        volunteer.addSkill(Skill.TRANSPORTATION);
        return volunteer;
    }

    private HelpRequest createRequest(User author, Location location,
                                      ArrayList<Skill> skills,
                                      Status status) {
        return new HelpRequest(author, "Need transportation", location, false,
                skills, 3, 1, "Buddy - Dog", status, Urgency.HIGH);
    }

    @Test
    void testCreateLocationStoresProvidedAddressInformation() {
        Location location = system.createLocation(
                "1 Vendue Range", "Charleston", "SC", "29401");

        assertEquals("1 Vendue Range", location.getAddress());
        assertEquals("Charleston", location.getCity());
        assertEquals("SC", location.getState());
        assertEquals("29401", location.getZipCode());
    }

    @Test
    void testLoginWithValidCredentialsSetsCurrentUser() {
        Victim victim = createVictim("frank");
        userList.addUser(victim);

        User loggedInUser = system.login("frank", "password");

        assertSame(victim, loggedInUser);
        assertSame(victim, system.getCurrentUser());
    }

    @Test
    void testLoginWithInvalidCredentialsReturnsNull() {
        userList.addUser(createVictim("frank"));

        User loggedInUser = system.login("frank", "wrong-password");

        assertNull(loggedInUser);
        assertNull(system.getCurrentUser());
    }

    @Test
    void testCreateAccountAddsNewVictimToUserList() {
        User createdUser = system.createAccount("Victim", "Maya", "Jones",
                "mayajones", "password", "maya@example.com", "843-555-0199",
                dob, charlestonLocation);

        assertNotNull(createdUser);
        assertEquals("mayajones", createdUser.getUsername());
        assertSame(createdUser, userList.getUser("mayajones"));
    }

    @Test
    void testAddRequestAddsRequestAndSetsCurrentRequest() {
        Victim victim = createVictim("frank");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);

        boolean added = system.addRequest(victim, "Need transportation",
                charlestonLocation, false, skills, 3, 1, "Buddy - Dog",
                Status.OPEN, Urgency.HIGH);

        assertTrue(added);
        assertEquals(1, requestList.getRequests().size());
        assertSame(system.getCurrentRequest(), requestList.getRequests().get(0));
        assertTrue(victim.getActiveRequests().contains(system.getCurrentRequest()));
    }

    @Test
    void testAddRequestRejectsBlankDescription() {
        Victim victim = createVictim("frank");

        boolean added = system.addRequest(victim, "   ", charlestonLocation,
                false, new ArrayList<Skill>(), 1, 0, "", Status.OPEN,
                Urgency.LOW);

        assertFalse(added);
        assertTrue(requestList.getRequests().isEmpty());
    }

    @Test
    void testCancelRequestAllowsAuthorToCancelOpenRequest() {
        Victim victim = createVictim("frank");
        HelpRequest request = createRequest(victim, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);
        requestList.addRequest(request);
        victim.addActiveRequest(request);

        boolean cancelled = system.cancelRequest(victim, request);

        assertTrue(cancelled);
        assertEquals(Status.CANCELLED, request.getStatus());
        assertFalse(requestList.getRequests().contains(request));
        assertFalse(victim.getActiveRequests().contains(request));
    }

    @Test
    void testCancelRequestRejectsDifferentUser() {
        Victim author = createVictim("frank");
        Victim differentUser = createVictim("maya");
        HelpRequest request = createRequest(author, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);
        requestList.addRequest(request);

        boolean cancelled = system.cancelRequest(differentUser, request);

        assertFalse(cancelled);
        assertEquals(Status.OPEN, request.getStatus());
    }

    @Test
    void testCommentAddsValidCommentToRequest() {
        Victim victim = createVictim("frank");
        HelpRequest request = createRequest(victim, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);

        boolean added = system.comment(request, victim,
                "2026-11-01 10:00", "We are waiting outside.");

        assertTrue(added);
        assertEquals(1, request.getCommentThread().size());
        assertEquals("We are waiting outside.",
                request.getCommentThread().get(0).getText());
    }

    @Test
    void testCommentRejectsBlankText() {
        Victim victim = createVictim("frank");
        HelpRequest request = createRequest(victim, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);

        boolean added = system.comment(request, victim,
                "2026-11-01 10:00", " ");

        assertFalse(added);
        assertTrue(request.getCommentThread().isEmpty());
    }

    @Test
    void testFindAvailableRequestsReturnsOnlyQualifiedOpenRequests() {
        Volunteer volunteer = createVolunteer("rosa");

        ArrayList<Skill> transportation = new ArrayList<Skill>();
        transportation.add(Skill.TRANSPORTATION);

        HelpRequest matchingRequest = createRequest(createVictim("frank"),
                charlestonLocation, transportation, Status.OPEN);
        HelpRequest unavailableRequest = createRequest(createVictim("maya"),
                charlestonLocation, transportation, Status.ASSIGNED);

        requestList.addRequest(matchingRequest);
        requestList.addRequest(unavailableRequest);

        ArrayList<HelpRequest> matches = system.findAvailableRequests(volunteer);

        assertEquals(1, matches.size());
        assertSame(matchingRequest, matches.get(0));
    }

    @Test
    void testRecommendedRequestsPrioritizesNearbySkillMatch() {
        Volunteer volunteer = createVolunteer("rosa");

        ArrayList<Skill> transportation = new ArrayList<Skill>();
        transportation.add(Skill.TRANSPORTATION);

        HelpRequest recommended = createRequest(createVictim("frank"),
                charlestonLocation, transportation, Status.OPEN);

        Location tallahassee = new Location(
                "418 Oak Street", "Tallahassee", "FL", "32301");
        HelpRequest lowerPriority = createRequest(createVictim("maya"),
                tallahassee, new ArrayList<Skill>(), Status.OPEN);

        requestList.addRequest(lowerPriority);
        requestList.addRequest(recommended);

        ArrayList<HelpRequest> requests =
                system.getRecommendedRequests(volunteer);

        assertEquals(2, requests.size());
        assertSame(recommended, requests.get(0));
    }

    @Test
    void testRecommendationExplanationDescribesSkillAndLocationMatch() {
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> transportation = new ArrayList<Skill>();
        transportation.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, transportation, Status.OPEN);

        String explanation =
                system.getRecommendationExplanation(volunteer, request);

        assertEquals("Recommended: matches your specialty skills and is "
                + "located nearby in Charleston.", explanation);
    }

    @Test
    void testVolunteerAssignsQualifiedVolunteerToOpenRequest() {
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> transportation = new ArrayList<Skill>();
        transportation.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, transportation, Status.OPEN);

        boolean assigned = system.volunteer(volunteer, request);

        assertTrue(assigned);
        assertEquals(Status.ASSIGNED, request.getStatus());
        assertSame(volunteer, request.getAssignedVolunteer());
        assertTrue(volunteer.getAssignedRequests().contains(request));
    }

    @Test
    void testUpdateRequestStatusMovesAssignedRequestToInProgress() {
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> transportation = new ArrayList<Skill>();
        transportation.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, transportation, Status.OPEN);

        volunteer.acceptRequest(request);

        boolean updated = system.updateRequestStatus(volunteer, request);

        assertTrue(updated);
        assertEquals(Status.IN_PROGRESS, request.getStatus());
    }

    @Test
    void testCompleteRequestRejectsVolunteer() {
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> transportation = new ArrayList<Skill>();
        transportation.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, transportation, Status.OPEN);
        requestList.addRequest(request);
        volunteer.acceptRequest(request);

        boolean completed = system.completeRequest(volunteer, request);

        assertFalse(completed);
        assertEquals(Status.ASSIGNED, request.getStatus());
    }

    @Test
    void testCompleteRequestAllowsShelterManager() {
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> transportation = new ArrayList<Skill>();
        transportation.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, transportation, Status.OPEN);
        requestList.addRequest(request);
        volunteer.acceptRequest(request);

        User shelterManager = mock(User.class);
        when(shelterManager.getType()).thenReturn("ShelterManager");

        boolean completed = system.completeRequest(shelterManager, request);

        assertTrue(completed);
        assertEquals(Status.COMPLETE, request.getStatus());
        assertTrue(volunteer.isAvailable());
    }

    @Test
    void testUpdateHurricaneDataReplacesCurrentData() {
        HurricaneData updatedData = new HurricaneData(120, 3);

        system.updateHurricaneData(updatedData);

        assertSame(updatedData, system.viewHurricaneData());
    }

    @Test
    void testViewRequestSelectsExistingRequestForLoggedInUser() {
        Volunteer volunteer = createVolunteer("rosa");
        userList.addUser(volunteer);
        system.login("rosa", "password");

        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);
        requestList.addRequest(request);

        assertTrue(system.viewRequest(request));
        assertSame(request, system.getCurrentRequest());
    }

    @Test
    void testViewRequestReturnsFalseWhenLoggedOut() {
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);
        requestList.addRequest(request);

        assertFalse(system.viewRequest(request));
        assertNull(system.getCurrentRequest());
    }

    @Test
    void testViewRequestReturnsFalseForUnknownRequest() {
        Volunteer volunteer = createVolunteer("rosa");
        userList.addUser(volunteer);
        system.login("rosa", "password");

        HelpRequest unsaved = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);

        assertFalse(system.viewRequest(unsaved));
        assertNull(system.getCurrentRequest());
    }

    @Test
    void testVerifyShelterManagerMatchesOnlyShelterManager() {
        Shelter shelter = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 300, 45, true, true, new ArrayList<Resource>());
        ShelterManager manager = new ShelterManager(UUID.randomUUID(),
                "ShelterManager", "Felix", "Vance", "felix.shelter", "pw",
                "felix@example.com", "843-555-0144", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>(), shelter);

        assertTrue(system.verifyShelterManager(manager));
        assertFalse(system.verifyShelterManager(createVolunteer("rosa")));
        assertFalse(system.verifyShelterManager(null));
    }

    @Test
    void testGetIncomingRequestsForManagerFiltersByShelterAndActiveStatus() {
        Shelter assigned = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 300, 45, true, true, new ArrayList<Resource>());
        Shelter other = new Shelter("Other Shelter",
                charlestonLocation, 100, 10, true, true, new ArrayList<Resource>());
        ShelterManager manager = new ShelterManager(UUID.randomUUID(),
                "ShelterManager", "Felix", "Vance", "felix.shelter", "pw",
                "felix@example.com", "843-555-0144", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>(), assigned);

        HelpRequest assignedMatch = createRequest(createVictim("frank1"),
                charlestonLocation, new ArrayList<Skill>(), Status.ASSIGNED);
        assignedMatch.setSelectedShelter(assigned);

        HelpRequest inProgressMatch = createRequest(createVictim("frank2"),
                charlestonLocation, new ArrayList<Skill>(), Status.IN_PROGRESS);
        inProgressMatch.setSelectedShelter(assigned);

        HelpRequest openIgnored = createRequest(createVictim("frank3"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);
        openIgnored.setSelectedShelter(assigned);

        HelpRequest completeIgnored = createRequest(createVictim("frank4"),
                charlestonLocation, new ArrayList<Skill>(), Status.COMPLETE);
        completeIgnored.setSelectedShelter(assigned);

        HelpRequest otherShelterIgnored = createRequest(createVictim("frank5"),
                charlestonLocation, new ArrayList<Skill>(), Status.IN_PROGRESS);
        otherShelterIgnored.setSelectedShelter(other);

        requestList.addRequest(assignedMatch);
        requestList.addRequest(inProgressMatch);
        requestList.addRequest(openIgnored);
        requestList.addRequest(completeIgnored);
        requestList.addRequest(otherShelterIgnored);

        ArrayList<HelpRequest> incoming = system.getIncomingRequestsForManager(manager);

        assertEquals(2, incoming.size());
        assertTrue(incoming.contains(assignedMatch));
        assertTrue(incoming.contains(inProgressMatch));
    }

    @Test
    void testCompleteRequestHandlesNullVolunteerSafely() {
        Shelter shelter = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 300, 45, true, true, new ArrayList<Resource>());
        ShelterManager manager = new ShelterManager(UUID.randomUUID(),
                "ShelterManager", "Felix", "Vance", "felix.shelter", "pw",
                "felix@example.com", "843-555-0144", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>(), shelter);

        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.IN_PROGRESS);
        requestList.addRequest(request);

        assertTrue(system.completeRequest(manager, request));
        assertEquals(Status.COMPLETE, request.getStatus());
        assertFalse(system.completeRequest(null, request));
    }

    @Test
    void testVolunteerHandlesNullUserSafely() {
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);

        assertFalse(system.volunteer(null, request));
    }

    @Test
    void testGetRecommendedShelterMatchesPetsMedicalCapacityAndArea() {
        Location northCharleston = new Location(
                "2950 Carner Ave", "North Charleston", "SC", "29405");
        Location tallahassee = new Location(
                "1200 Civic Center Rd", "Tallahassee", "FL", "32301");

        Shelter noPets = new Shelter("No Pets Shelter", charlestonLocation,
                200, 10, false, true, new ArrayList<Resource>());
        noPets.setHasMedicalStaff(true);

        Shelter outOfState = new Shelter("FL Pet Shelter", tallahassee,
                200, 10, true, true, new ArrayList<Resource>());
        outOfState.setHasMedicalStaff(true);

        Shelter bestMatch = new Shelter("Military Magnet Academy Shelter",
                northCharleston, 300, 45, true, true, new ArrayList<Resource>());
        bestMatch.setHasMedicalStaff(true);

        shelterList.addShelter(noPets);
        shelterList.addShelter(outOfState);
        shelterList.addShelter(bestMatch);

        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        request.setRequiresMedicalStaff(true);

        Shelter recommended = system.getRecommendedShelter(request);

        assertSame(bestMatch, recommended);
        assertNull(system.getRecommendedShelter(null));
    }

    @Test
    void testGetRecommendedShelterPrefersSelectedShelterWhenSet() {
        Shelter selected = new Shelter("Selected Shelter", charlestonLocation,
                100, 10, true, true, new ArrayList<Resource>());
        shelterList.addShelter(selected);

        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);
        request.setSelectedShelter(selected);

        assertSame(selected, system.getRecommendedShelter(request));
    }

    @Test
    void testVolunteerLinksRecommendedShelterForTransportationRequestWhenUnset() {
        Shelter match = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 300, 45, true, true, new ArrayList<Resource>());
        match.setHasMedicalStaff(true);
        shelterList.addShelter(match);

        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        request.setRequiresMedicalStaff(true);

        assertTrue(system.volunteer(volunteer, request));
        assertSame(match, request.getSelectedShelter());
        assertSame(request, system.getCurrentRequest());
    }

    @Test
    void testVolunteerPreservesExistingSelectedShelter() {
        Shelter chosen = new Shelter("Chosen Shelter", charlestonLocation,
                200, 10, true, true, new ArrayList<Resource>());
        Shelter other = new Shelter("Other Shelter", charlestonLocation,
                200, 5, true, true, new ArrayList<Resource>());
        shelterList.addShelter(other);
        shelterList.addShelter(chosen);

        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        request.setSelectedShelter(chosen);

        assertTrue(system.volunteer(volunteer, request));
        assertSame(chosen, request.getSelectedShelter());
    }

    @Test
    void testVolunteerDoesNotAssignShelterForNonTransportationRequest() {
        Shelter shelter = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 300, 45, true, true, new ArrayList<Resource>());
        shelterList.addShelter(shelter);

        Volunteer volunteer = createVolunteer("rosa");
        volunteer.addSkill(Skill.CONSTRUCTION);
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.CONSTRUCTION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);

        assertTrue(system.volunteer(volunteer, request));
        assertNull(request.getSelectedShelter());
    }

    @Test
    void testGetActiveAssignmentForCurrentVolunteerReturnsAssignedRequest() {
        Volunteer volunteer = createVolunteer("rosa");
        userList.addUser(volunteer);
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        requestList.addRequest(request);

        system.login("rosa", "password");
        assertNull(system.getActiveAssignmentForCurrentVolunteer());

        assertTrue(system.volunteer(volunteer, request));
        assertSame(request, system.getActiveAssignmentForCurrentVolunteer());
    }

    @Test
    void testExportTripInfoRejectsNonVolunteerAndMissingRequest() {
        Victim victim = createVictim("frank");
        assertThrows(IllegalArgumentException.class,
                () -> system.exportTripInfo(victim, null, "trip.txt"));

        Volunteer volunteer = createVolunteer("rosa");
        assertThrows(IllegalArgumentException.class,
                () -> system.exportTripInfo(volunteer, null, "trip.txt"));
    }

    @Test
    void testExportTripInfoWritesFamilyContactsShelterAndDirections(@TempDir Path tempDir)
            throws Exception {
        Shelter shelter = new Shelter("Military Magnet Academy Shelter",
                new Location("2950 Carner Ave", "North Charleston", "SC", "29405"),
                300, 45, true, true, new ArrayList<Resource>());
        shelter.setHasMedicalStaff(true);
        shelterList.addShelter(shelter);

        Victim victim = createVictim("frank");
        victim.getEmergencyContacts().add(new EmergencyContact("Deborah", "Carter", 42,
                "deborah@example.com", "843-555-0100", "Wife"));
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(victim, charlestonLocation, skills, Status.OPEN);
        request.setRequiresMedicalStaff(true);
        requestList.addRequest(request);
        system.volunteer(volunteer, request);

        MapTools mapTools = mock(MapTools.class);
        when(mapTools.getDrivingDirections(any(Address.class), any(Address.class)))
                .thenReturn(new String[] {"Head north on Broad St"},
                        new String[] {"Turn onto Carner Ave"});
        Path outputFile = tempDir.resolve("carter-trip.txt");

        try (MockedStatic<MapTools> mockedMapTools = mockStatic(MapTools.class)) {
            mockedMapTools.when(MapTools::getInstance).thenReturn(mapTools);
            system.exportTripInfo(volunteer, request, outputFile.toString());
        }

        String saved = Files.readString(outputFile);
        assertTrue(saved.contains("Name: Frank Carter"));
        assertTrue(saved.contains("Name: Deborah Carter"));
        assertTrue(saved.contains("Shelter Name: Military Magnet Academy Shelter"));
        assertTrue(saved.contains("1. Head north on Broad St"));
        assertTrue(saved.contains("1. Turn onto Carner Ave"));
    }

    @Test
    void testGetActiveAssignmentRestoresReloadedVolunteerAndAllowsStatusUpdate() {
        Volunteer originalVolunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        requestList.addRequest(request);
        assertTrue(system.volunteer(originalVolunteer, request));

        Volunteer reloadedVolunteer = new Volunteer(originalVolunteer.getUserID(),
                "Volunteer", "Rosa", "Delgado", "rosa", "password",
                "rosa@example.com", "843-222-2222", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>(), true);
        reloadedVolunteer.setVehicleDescription("Ford F-350 truck");
        userList.addUser(reloadedVolunteer);
        system.login("rosa", "password");

        HelpRequest active = system.getActiveAssignmentForCurrentVolunteer();
        assertSame(request, active);
        assertSame(reloadedVolunteer, active.getAssignedVolunteer());
        assertTrue(reloadedVolunteer.getAssignedRequests().contains(request));
        assertTrue(system.updateRequestStatus(reloadedVolunteer, active));
        assertEquals(Status.IN_PROGRESS, active.getStatus());
    }

    @Test
    void testUpdateRequestStatusRollsBackWhenSaveFails() {
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        requestList.addRequest(request);
        volunteer.acceptRequest(request);

        mockedDataWriter.when(() -> DataWriter.saveRequestsChecked(any()))
                .thenThrow(new IOException("disk full"));

        assertFalse(system.updateRequestStatus(volunteer, request));
        assertEquals(Status.ASSIGNED, request.getStatus());
    }

    @Test
    void testUpdateRequestStatusRejectsInvalidUserOrStatus() {
        Volunteer volunteer = createVolunteer("rosa");
        Victim victim = createVictim("frank");
        HelpRequest request = createRequest(victim, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);

        assertFalse(system.updateRequestStatus(null, request));
        assertFalse(system.updateRequestStatus(victim, request));
        assertFalse(system.updateRequestStatus(volunteer, request));

        volunteer.acceptRequest(request);
        assertTrue(system.updateRequestStatus(volunteer, request));
        assertFalse(system.updateRequestStatus(volunteer, request));
    }

    @Test
    void testGetActiveAssignmentIgnoresCompletedCurrentRequest() {
        Volunteer volunteer = createVolunteer("rosa");
        userList.addUser(volunteer);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);
        requestList.addRequest(request);
        system.login("rosa", "password");

        assertTrue(system.volunteer(volunteer, request));
        assertSame(request, system.getActiveAssignmentForCurrentVolunteer());

        request.setStatus(Status.COMPLETE);
        volunteer.releaseRequest(request);
        assertNull(system.getActiveAssignmentForCurrentVolunteer());
    }

    private ShelterManager createShelterManager(Shelter shelter) {
        return new ShelterManager(UUID.randomUUID(), "ShelterManager",
                "Felix", "Vance", "felix.shelter", "pw", "felix@example.com",
                "843-555-0144", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>(),
                shelter);
    }

    @Test
    void testCompleteRequestAndCheckInCompletesRequestUpdatesShelterAndReleasesVolunteer()
            throws IOException {
        Shelter shelter = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 10, 2, true, true, new ArrayList<Resource>());
        shelterList.addShelter(shelter);
        ShelterManager manager = createShelterManager(shelter);

        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        requestList.addRequest(request);
        system.volunteer(volunteer, request);
        system.updateRequestStatus(volunteer, request);
        request.setSelectedShelter(shelter);
        mockedDataWriter.clearInvocations();

        ArrayList<String> family = new ArrayList<String>(
                Arrays.asList("Frank Carter", "Deborah Carter", "Sophie Carter"));
        Shelter checkedShelter = system.completeRequestAndCheckIn(
                manager, request, shelter, family, "Buddy - Dog");

        assertSame(shelter, checkedShelter);
        assertEquals(Status.COMPLETE, request.getStatus());
        assertEquals(5, shelter.getCurrentOccupancy());
        assertEquals(5, shelter.getAvailableSpaces());
        assertEquals(family, shelter.getOccupants());
        assertEquals(Arrays.asList("Buddy - Dog"), shelter.getPets());
        assertTrue(volunteer.isAvailable());
        assertTrue(volunteer.getAssignedRequests().isEmpty());
        mockedDataWriter.verify(() -> DataWriter.saveSheltersChecked(shelterList.getShelters()));
        mockedDataWriter.verify(() -> DataWriter.saveRequestsChecked(requestList.getRequests()));
    }

    @Test
    void testCompleteRequestAndCheckInRejectsNonManagerWithoutMutating() {
        Shelter shelter = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 10, 2, true, true, new ArrayList<Resource>());
        shelterList.addShelter(shelter);
        Volunteer volunteer = createVolunteer("rosa");
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.OPEN);
        requestList.addRequest(request);
        volunteer.acceptRequest(request);

        ArrayList<String> family = new ArrayList<String>(Arrays.asList("Frank Carter"));
        assertThrows(IllegalArgumentException.class, () ->
                system.completeRequestAndCheckIn(volunteer, request, shelter, family, null));
        assertThrows(IllegalArgumentException.class, () ->
                system.completeRequestAndCheckIn(null, request, shelter, family, null));

        assertEquals(Status.ASSIGNED, request.getStatus());
        assertEquals(2, shelter.getCurrentOccupancy());
        assertTrue(shelter.getOccupants().isEmpty());
    }

    @Test
    void testCompleteRequestAndCheckInRejectsInsufficientCapacityWithoutMutating() {
        Shelter shelter = new Shelter("Small Shelter", charlestonLocation,
                4, 2, true, true, new ArrayList<Resource>());
        shelterList.addShelter(shelter);
        ShelterManager manager = createShelterManager(shelter);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.IN_PROGRESS);
        requestList.addRequest(request);

        ArrayList<String> family = new ArrayList<String>(
                Arrays.asList("Frank Carter", "Deborah Carter", "Sophie Carter"));
        assertThrows(IllegalArgumentException.class, () ->
                system.completeRequestAndCheckIn(manager, request, shelter, family, null));

        assertEquals(Status.IN_PROGRESS, request.getStatus());
        assertEquals(2, shelter.getCurrentOccupancy());
        assertEquals(2, shelter.getAvailableSpaces());
    }

    @Test
    void testCompleteRequestAndCheckInRejectsPetsWhenDisallowedWithoutMutating() {
        Shelter shelter = new Shelter("No Pets Shelter", charlestonLocation,
                20, 2, false, true, new ArrayList<Resource>());
        shelterList.addShelter(shelter);
        ShelterManager manager = createShelterManager(shelter);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.IN_PROGRESS);
        requestList.addRequest(request);

        ArrayList<String> family = new ArrayList<String>(Arrays.asList("Frank Carter"));
        assertThrows(IllegalArgumentException.class, () ->
                system.completeRequestAndCheckIn(manager, request, shelter, family, "Buddy"));

        assertEquals(Status.IN_PROGRESS, request.getStatus());
        assertEquals(2, shelter.getCurrentOccupancy());
        assertTrue(shelter.getPets().isEmpty());
    }

    @Test
    void testCompleteRequestAndCheckInRejectsClosedShelter() {
        Shelter shelter = new Shelter("Closed Shelter", charlestonLocation,
                20, 2, true, false, new ArrayList<Resource>());
        shelterList.addShelter(shelter);
        ShelterManager manager = createShelterManager(shelter);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, new ArrayList<Skill>(), Status.IN_PROGRESS);
        requestList.addRequest(request);

        ArrayList<String> family = new ArrayList<String>(Arrays.asList("Frank Carter"));
        assertThrows(IllegalArgumentException.class, () ->
                system.completeRequestAndCheckIn(manager, request, shelter, family, null));

        assertEquals(Status.IN_PROGRESS, request.getStatus());
        assertEquals(2, shelter.getCurrentOccupancy());
    }

    @Test
    void testCompleteRequestAndCheckInRollsBackWhenSaveFails() {
        Shelter shelter = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 10, 2, true, true, new ArrayList<Resource>());
        shelterList.addShelter(shelter);
        ShelterManager manager = createShelterManager(shelter);

        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        requestList.addRequest(request);
        volunteer.acceptRequest(request);
        volunteer.updateRequestStatus(request);

        mockedDataWriter.when(() -> DataWriter.saveRequestsChecked(any()))
                .thenThrow(new IOException("Simulated write failure"));

        ArrayList<String> family = new ArrayList<String>(
                Arrays.asList("Frank Carter", "Deborah Carter"));
        assertThrows(IOException.class, () ->
                system.completeRequestAndCheckIn(manager, request, shelter, family, "Buddy"));

        assertEquals(Status.IN_PROGRESS, request.getStatus());
        assertEquals(2, shelter.getCurrentOccupancy());
        assertTrue(shelter.getOccupants().isEmpty());
        assertTrue(shelter.getPets().isEmpty());
        assertFalse(volunteer.isAvailable());
        assertTrue(volunteer.getAssignedRequests().contains(request));
    }

    @Test
    void testFindSheltersForCurrentUserFallsBackToAreaRankWhenDistancesNotCached() {
        Victim victim = createVictim("frank");
        userList.addUser(victim);
        system.login("frank", "password");
        system.setShelterSearchLocation(new Location("120 Broad Street", "Charleston", "SC", "29401"));

        Shelter floridaShelter = new Shelter("Tallahassee Shelter",
                new Location("1200 Civic Center Rd", "Tallahassee", "FL", "32301"),
                100, 10, true, true, new ArrayList<Resource>());
        Shelter stateShelter = new Shelter("Columbia Shelter",
                new Location("500 Main St", "Columbia", "SC", "29201"),
                100, 10, true, true, new ArrayList<Resource>());
        Shelter zipShelter = new Shelter("Downtown Charleston Shelter",
                new Location("50 Meeting St", "Charleston", "SC", "29401"),
                100, 10, true, true, new ArrayList<Resource>());
        shelterList.addShelter(floridaShelter);
        shelterList.addShelter(stateShelter);
        shelterList.addShelter(zipShelter);

        ArrayList<Shelter> matches = system.findSheltersForCurrentUser(false, false, 1);

        assertEquals(3, matches.size());
        assertEquals(zipShelter.getShelterID(), matches.get(0).getShelterID());
        assertEquals(stateShelter.getShelterID(), matches.get(1).getShelterID());
        assertEquals(floridaShelter.getShelterID(), matches.get(2).getShelterID());
    }

    @Test
    void testLoadShelterDistancesCachesMilesSortsClosestFirstAndClearsOnLocationChange() throws Exception {
        Victim victim = createVictim("frank");
        userList.addUser(victim);
        system.login("frank", "password");
        system.setShelterSearchLocation(new Location("120 Broad Street", "Charleston", "SC", "29401"));

        Shelter fartherSameZip = new Shelter("Farther Same ZIP Shelter",
                new Location("999 King St", "Charleston", "SC", "29401"),
                100, 10, true, true, new ArrayList<Resource>());
        Shelter closerOtherCity = new Shelter("Closer Mount Pleasant Shelter",
                new Location("100 Coleman Blvd", "Mount Pleasant", "SC", "29464"),
                100, 10, true, true, new ArrayList<Resource>());
        Shelter closedShelter = new Shelter("Closed Shelter",
                new Location("10 Broad St", "Charleston", "SC", "29401"),
                100, 10, true, false, new ArrayList<Resource>());
        shelterList.addShelter(fartherSameZip);
        shelterList.addShelter(closerOtherCity);
        shelterList.addShelter(closedShelter);

        MapTools mapTools = mock(MapTools.class);
        when(mapTools.getDrivingDistances(any(Address.class), any(List.class)))
                .thenReturn(new double[] { 8046.72, 1931.2128 }); // 5.0 mi, 1.2 mi

        Map<UUID, Double> loaded;
        try (MockedStatic<MapTools> mockedMapTools = mockStatic(MapTools.class)) {
            mockedMapTools.when(MapTools::getInstance).thenReturn(mapTools);
            loaded = system.loadShelterDistancesForCurrentSearch();
        }

        assertTrue(system.hasCachedShelterDistances());
        assertEquals(5.0, loaded.get(fartherSameZip.getShelterID()), 0.01);
        assertEquals(1.2, system.getCachedShelterDistanceMiles(closerOtherCity), 0.01);
        assertNull(system.getCachedShelterDistanceMiles(closedShelter));

        ArrayList<Shelter> sorted = system.findSheltersForCurrentUser(false, false, 1);
        assertEquals(2, sorted.size());
        assertEquals(closerOtherCity.getShelterID(), sorted.get(0).getShelterID());
        assertEquals(fartherSameZip.getShelterID(), sorted.get(1).getShelterID());

        system.setShelterSearchLocation(new Location("200 King Street", "Charleston", "SC", "29401"));
        assertFalse(system.hasCachedShelterDistances());
        assertNull(system.getCachedShelterDistanceMiles(closerOtherCity));
        assertEquals("200 King Street", system.getShelterSearchLocation().getAddress());
    }

    @Test
    void testGetAssignedShelterResolvesCanonicalShelterAndHandlesUnassigned() {
        Shelter canonical = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 300, 45, true, true, new ArrayList<Resource>());
        shelterList.addShelter(canonical);

        Shelter staleCopy = new Shelter(canonical.getShelterID(),
                "Military Magnet Academy Shelter", charlestonLocation,
                300, 10, true, false, new ArrayList<Resource>());
        ShelterManager manager = createShelterManager(staleCopy);

        Shelter resolved = system.getAssignedShelter(manager);
        assertSame(canonical, resolved);
        assertEquals(255, resolved.getAvailableSpaces());
        assertTrue(resolved.isOpen());

        assertNull(system.getAssignedShelter(null));
        assertNull(system.getAssignedShelter(createShelterManager(null)));
    }

    @Test
    void testGetIncomingRequestsForManagerHandlesNullAndPreservesVolunteerVehicleDetails() {
        Shelter canonical = new Shelter("Military Magnet Academy Shelter",
                charlestonLocation, 300, 45, true, true, new ArrayList<Resource>());
        shelterList.addShelter(canonical);

        Shelter staleCopy = new Shelter(canonical.getShelterID(),
                "Military Magnet Academy Shelter", charlestonLocation,
                300, 45, true, true, new ArrayList<Resource>());
        ShelterManager manager = createShelterManager(staleCopy);

        Volunteer volunteer = createVolunteer("rosa");
        volunteer.setVehicleDescription("Ford F-350 truck");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(createVictim("frank"),
                charlestonLocation, skills, Status.OPEN);
        request.setSelectedShelter(canonical);
        requestList.addRequest(request);
        assertTrue(system.volunteer(volunteer, request));
        assertTrue(system.updateRequestStatus(volunteer, request));

        ArrayList<HelpRequest> incoming = system.getIncomingRequestsForManager(manager);
        assertEquals(1, incoming.size());
        HelpRequest matched = incoming.get(0);
        assertEquals(Status.IN_PROGRESS, matched.getStatus());
        assertSame(volunteer, matched.getAssignedVolunteer());
        assertEquals("Ford F-350 truck",
                ((Volunteer) matched.getAssignedVolunteer()).getVehicleDescription());

        assertTrue(system.getIncomingRequestsForManager(null).isEmpty());
        assertTrue(system.getIncomingRequestsForManager(createShelterManager(null)).isEmpty());
    }

    @Test
    void testVerifyAdminSupportsAdminAndSystemAdminTypes() {
        SystemAdmin adminType = new SystemAdmin(UUID.randomUUID(), "Admin",
                "Jordan", "Lee", "jordan.lee", "pw", "jordan@example.com",
                "843-555-0100", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>());
        SystemAdmin systemAdminType = new SystemAdmin(UUID.randomUUID(), "SystemAdmin",
                "Pat", "Smith", "pat.smith", "pw", "pat@example.com",
                "843-555-0101", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>());

        assertTrue(system.verifyAdmin(adminType));
        assertTrue(system.verifyAdmin(systemAdminType));
        assertFalse(system.verifyAdmin(createVictim("frank")));
        assertFalse(system.verifyAdmin(createShelterManager(null)));
        assertFalse(system.verifyAdmin(null));
    }

    @Test
    void testGetRequestsForAdminOrdersNewestFirstAndRejectsUnauthorizedUsers() {
        HelpRequest first = createRequest(createVictim("frank"), charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);
        HelpRequest second = createRequest(createVictim("maya"), charlestonLocation,
                new ArrayList<Skill>(), Status.IN_PROGRESS);
        requestList.addRequest(first);
        requestList.addRequest(second);

        SystemAdmin admin = new SystemAdmin(UUID.randomUUID(), "Admin",
                "Jordan", "Lee", "jordan.lee", "pw", "jordan@example.com",
                "843-555-0100", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>());
        ShelterManager manager = createShelterManager(null);

        ArrayList<HelpRequest> adminView = system.getRequestsForAdmin(admin);
        assertEquals(2, adminView.size());
        assertSame(second, adminView.get(0));
        assertSame(first, adminView.get(1));

        ArrayList<HelpRequest> managerView = system.getRequestsForAdmin(manager);
        assertEquals(2, managerView.size());

        assertTrue(system.getRequestsForAdmin(createVictim("frank")).isEmpty());
        assertTrue(system.getRequestsForAdmin(createVolunteer("rosa")).isEmpty());
        assertTrue(system.getRequestsForAdmin(null).isEmpty());
    }

    @Test
    void testRemoveRequestByAdminPersistsAndReleasesVolunteer() throws IOException {
        SystemAdmin admin = new SystemAdmin(UUID.randomUUID(), "Admin",
                "Jordan", "Lee", "jordan.lee", "pw", "jordan@example.com",
                "843-555-0100", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>());
        Victim victim = createVictim("frank");
        Volunteer volunteer = createVolunteer("rosa");
        ArrayList<Skill> skills = new ArrayList<Skill>();
        skills.add(Skill.TRANSPORTATION);
        HelpRequest request = createRequest(victim, charlestonLocation, skills, Status.OPEN);
        victim.addActiveRequest(request);
        requestList.addRequest(request);
        assertTrue(system.volunteer(volunteer, request));
        assertFalse(volunteer.isAvailable());

        system.removeRequest(admin, request);

        assertFalse(requestList.getRequests().contains(request));
        assertFalse(victim.getActiveRequests().contains(request));
        assertTrue(volunteer.isAvailable());
        assertNull(system.getCurrentRequest());
        mockedDataWriter.verify(() -> DataWriter.saveRequestsChecked(requestList.getRequests()));
    }

    @Test
    void testRemoveRequestRollsBackOnPersistenceFailureAndRejectsNonAdmin() {
        SystemAdmin admin = new SystemAdmin(UUID.randomUUID(), "Admin",
                "Jordan", "Lee", "jordan.lee", "pw", "jordan@example.com",
                "843-555-0100", dob, charlestonLocation,
                new ArrayList<EmergencyContact>(), new ArrayList<String>());
        ShelterManager manager = createShelterManager(null);
        HelpRequest request = createRequest(createVictim("frank"), charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);
        requestList.addRequest(request);

        assertThrows(IllegalArgumentException.class, () -> system.removeRequest(manager, request));
        assertTrue(requestList.getRequests().contains(request));

        mockedDataWriter.when(() -> DataWriter.saveRequestsChecked(any()))
                .thenThrow(new IOException("disk full"));

        assertThrows(IOException.class, () -> system.removeRequest(admin, request));
        assertTrue(requestList.getRequests().contains(request));
    }

    @Test
    void testGetRequestsForVolunteerOrdersActiveFirstThenPastAndHandlesNull() {
        Volunteer rosa = createVolunteer("rosa");
        Volunteer other = createVolunteer("colby");
        Victim frank = createVictim("frank");

        HelpRequest pastFirst = createRequest(frank, charlestonLocation,
                new ArrayList<Skill>(), Status.COMPLETE);
        pastFirst.setAssignedVolunteer(rosa);

        HelpRequest activeOld = createRequest(frank, charlestonLocation,
                new ArrayList<Skill>(), Status.ASSIGNED);
        activeOld.setAssignedVolunteer(rosa);

        HelpRequest pastSecond = createRequest(frank, charlestonLocation,
                new ArrayList<Skill>(), Status.COMPLETE);
        pastSecond.setAssignedVolunteer(rosa);

        HelpRequest activeNew = createRequest(frank, charlestonLocation,
                new ArrayList<Skill>(), Status.IN_PROGRESS);
        activeNew.setAssignedVolunteer(rosa);

        HelpRequest openUnassigned = createRequest(frank, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);

        HelpRequest otherVolunteerRequest = createRequest(frank, charlestonLocation,
                new ArrayList<Skill>(), Status.ASSIGNED);
        otherVolunteerRequest.setAssignedVolunteer(other);

        requestList.addRequest(pastFirst);
        requestList.addRequest(activeOld);
        requestList.addRequest(pastSecond);
        requestList.addRequest(activeNew);
        requestList.addRequest(openUnassigned);
        requestList.addRequest(otherVolunteerRequest);

        ArrayList<HelpRequest> results = system.getRequestsForVolunteer(rosa);
        assertEquals(4, results.size());
        assertSame(activeNew, results.get(0));
        assertSame(activeOld, results.get(1));
        assertSame(pastSecond, results.get(2));
        assertSame(pastFirst, results.get(3));

        assertTrue(system.getRequestsForVolunteer(null).isEmpty());
    }

    @Test
    void testCancelOwnRequestRemovesRequestPersistsAndReleasesVolunteer() throws IOException {
        Victim victim = createVictim("frank");
        Volunteer volunteer = createVolunteer("rosa");
        userList.getUsers().add(victim);
        userList.getUsers().add(volunteer);
        HelpRequest request = createRequest(victim, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);
        victim.addActiveRequest(request);
        requestList.addRequest(request);
        assertTrue(system.volunteer(volunteer, request));
        assertFalse(volunteer.isAvailable());

        assertEquals(victim, system.login("frank", "password"));
        assertTrue(system.viewOwnRequest(request.getRequestID()));

        system.cancelOwnRequest(request.getRequestID());

        assertFalse(requestList.getRequests().contains(request));
        assertFalse(victim.getActiveRequests().contains(request));
        assertTrue(volunteer.isAvailable());
        assertFalse(volunteer.getAssignedRequests().contains(request));
        assertNull(request.getAssignedVolunteer());
        assertNull(system.getCurrentRequest());
        assertNull(system.getViewedRequestForCurrentUser());
        mockedDataWriter.verify(() -> DataWriter.saveRequestsChecked(requestList.getRequests()));
    }

    @Test
    void testCancelOwnRequestRollsBackOnPersistenceFailure() {
        Victim victim = createVictim("frank");
        Volunteer volunteer = createVolunteer("rosa");
        userList.getUsers().add(victim);
        userList.getUsers().add(volunteer);
        HelpRequest request = createRequest(victim, charlestonLocation,
                new ArrayList<Skill>(), Status.OPEN);
        victim.addActiveRequest(request);
        requestList.addRequest(request);
        assertTrue(system.volunteer(volunteer, request));

        assertEquals(victim, system.login("frank", "password"));
        assertTrue(system.viewOwnRequest(request.getRequestID()));

        mockedDataWriter.when(() -> DataWriter.saveRequestsChecked(any()))
                .thenThrow(new IOException("disk full"));

        assertThrows(IOException.class, () -> system.cancelOwnRequest(request.getRequestID()));

        assertTrue(requestList.getRequests().contains(request));
        assertEquals(Status.ASSIGNED, request.getStatus());
        assertEquals(volunteer, request.getAssignedVolunteer());
        assertTrue(volunteer.getAssignedRequests().contains(request));
        assertFalse(volunteer.isAvailable());
        assertTrue(victim.getActiveRequests().contains(request));
    }
}