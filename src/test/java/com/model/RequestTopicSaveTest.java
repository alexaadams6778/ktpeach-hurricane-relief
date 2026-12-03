package com.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    void selectedTopicSurvivesSaveAndReloadWithoutChangingSkills() throws Exception {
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
        users.add(resident);
        try {
            requests.getRequests().clear();
            for (String topic : List.of("Transportation", "Medical", "Supplies", "Shelter")) {
                assertTrue(system.addRequest(resident, "Support request for " + topic,
                        location, false, new ArrayList<>(), 1, 0, "", Status.OPEN, Urgency.MEDIUM, topic));
                assertEquals(topic, system.getCurrentRequest().getTopic());
            }
            assertTrue(system.addRequest(resident, "Legacy request", location, false,
                    new ArrayList<>(), 1, 0, "", Status.OPEN, Urgency.MEDIUM));

            List<HelpRequest> reloaded = DataLoader.loadRequests();
            assertEquals(5, reloaded.size());
            assertEquals(List.of("Transportation", "Medical", "Supplies", "Shelter"),
                    List.of(reloaded.get(0).getTopic(), reloaded.get(1).getTopic(),
                            reloaded.get(2).getTopic(), reloaded.get(3).getTopic()));
            assertTrue(reloaded.stream().allMatch(request -> request.getNeededSkills().isEmpty()));
            assertNull(reloaded.get(4).getTopic());
        } finally {
            users.remove(resident);
            requests.getRequests().clear();
            requests.getRequests().addAll(originalRequests);
            currentRequest.set(system, originalCurrent);
            Files.write(fixture, original);
        }
    }
}
