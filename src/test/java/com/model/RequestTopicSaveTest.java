package com.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RequestTopicSaveTest {
    @Test
    void derivedCategoriesSurviveReloadAndDriveVolunteerAndShelterMatching() throws Exception {
        Path fixture = Path.of(DataWriter.class.getResource("/data/requests.json").toURI());
        byte[] original = Files.readAllBytes(fixture);
        HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
        RequestList requests = RequestList.getInstance();
        ArrayList<HelpRequest> originalRequests = new ArrayList<>(requests.getRequests());
        Field currentRequest = HurricaneReliefSystem.class.getDeclaredField("currentRequest");
        currentRequest.setAccessible(true);
        Object originalCurrent = currentRequest.get(system);
        Location location = new Location("1 Main Street", "Charleston", "SC", "29401");
        Victim resident = new Victim(UUID.randomUUID(), "Victim", "Test", "Resident",
                "topic-save-test", "", "", "", null, location, new ArrayList<>(), new ArrayList<>());
        var users = UserList.getInstance().getUsers();
        var shelters = ShelterList.getInstance().getShelters();
        ArrayList<Shelter> originalShelters = new ArrayList<>(shelters);
        users.add(resident);
        try {
            requests.getRequests().clear();
            List<RequestCategory> categories = List.of(RequestCategory.TRANSPORTATION,
                    RequestCategory.MEDICAL, RequestCategory.SUPPLIES, RequestCategory.SHELTER);
            assertTrue(system.addRequest(resident, "Need multiple kinds of support",
                    location, false, new ArrayList<>(), 1, 0, "", Status.OPEN, Urgency.MEDIUM, categories));
            assertEquals(categories, system.getCurrentRequest().getCategories());
            assertTrue(system.addRequest(resident, "Legacy request", location, false,
                    new ArrayList<>(List.of(Skill.CPR)), 1, 0, "", Status.OPEN, Urgency.MEDIUM));

            List<HelpRequest> reloaded = DataLoader.loadRequests();
            assertEquals(2, reloaded.size());
            HelpRequest categorized = reloaded.get(0);
            assertEquals(categories, categorized.getCategories());
            assertEquals(List.of(Skill.TRANSPORTATION, Skill.MEDICAL), categorized.getNeededSkills());
            Volunteer volunteer = new Volunteer(UUID.randomUUID(), "Volunteer", "Test", "Volunteer",
                    "category-match-test", "", "", "", null, location, new ArrayList<>(), new ArrayList<>(), false);
            volunteer.addSkill(Skill.TRANSPORTATION);
            assertFalse(volunteer.canAcceptRequest(categorized));
            volunteer.addSkill(Skill.MEDICAL);
            assertTrue(volunteer.canAcceptRequest(categorized));
            Shelter unstaffed = new Shelter("Unstaffed", location, 10, 0, true, true, new ArrayList<>());
            Shelter staffed = new Shelter("Staffed", location, 10, 0, true, true, new ArrayList<>());
            staffed.setHasMedicalStaff(true);
            shelters.clear();
            shelters.addAll(List.of(unstaffed, staffed));
            assertEquals(staffed, system.getRecommendedShelter(categorized));
            categorized.setNeededSkills(new ArrayList<>());
            assertEquals(List.of(Skill.TRANSPORTATION, Skill.MEDICAL), categorized.getNeededSkills());
            assertEquals(List.of(), reloaded.get(1).getCategories());
            assertEquals(List.of(Skill.CPR), reloaded.get(1).getNeededSkills());
        } finally {
            users.remove(resident);
            shelters.clear();
            shelters.addAll(originalShelters);
            requests.getRequests().clear();
            requests.getRequests().addAll(originalRequests);
            currentRequest.set(system, originalCurrent);
            Files.write(fixture, original);
        }
    }
}
