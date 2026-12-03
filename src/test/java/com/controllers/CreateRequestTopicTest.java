package com.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class CreateRequestTopicTest {
    @Test
    void supportButtonsPointToTheMatchingSelectableTopics() throws Exception {
        NodeList toggles;
        try (InputStream fxml = getClass().getResourceAsStream("/com/relief/createRequest.fxml")) {
            assertNotNull(fxml);
            toggles = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(fxml).getElementsByTagName("ToggleButton");
        }
        Map<String, String> topics = new HashMap<>();
        Map<String, String> supportTargets = new HashMap<>();
        for (int i = 0; i < toggles.getLength(); i++) {
            Element toggle = (Element) toggles.item(i);
            if ("$topicGroup".equals(toggle.getAttribute("toggleGroup"))) {
                topics.put("$" + toggle.getAttribute("fx:id"), toggle.getAttribute("text"));
            } else if ("#selectSupportTopic".equals(toggle.getAttribute("onAction"))) {
                supportTargets.put(toggle.getAttribute("text"), toggle.getAttribute("userData"));
            }
        }
        supportTargets.replaceAll((support, target) -> topics.get(target));
        assertEquals(Map.of("Ride to a shelter", "Transportation", "Medical staff", "Medical",
                "Supplies delivery", "Supplies", "Find a shelter", "Shelter"), supportTargets);
    }
}
