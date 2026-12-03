package com.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.model.RequestCategory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class CreateRequestTopicTest {
    @Test
    void supportPillsAreIndependentAndEachDerivesOneCategory() throws Exception {
        NodeList toggles;
        try (InputStream fxml = getClass().getResourceAsStream("/com/relief/createRequest.fxml")) {
            assertNotNull(fxml);
            toggles = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(fxml).getElementsByTagName("ToggleButton");
        }
        List<RequestCategory> categories = new ArrayList<>();
        for (int i = 0; i < toggles.getLength(); i++) {
            Element toggle = (Element) toggles.item(i);
            assertFalse("$topicGroup".equals(toggle.getAttribute("toggleGroup")));
            if (!"supportNeeds".equals(((Element) toggle.getParentNode()).getAttribute("fx:id"))) {
                continue;
            }
            assertFalse(toggle.hasAttribute("toggleGroup"));
            List<RequestCategory> category = RequestCategory.fromSupportNeeds(List.of(toggle.getAttribute("text")));
            assertEquals(1, category.size());
            categories.addAll(category);
        }
        assertEquals(List.of(RequestCategory.TRANSPORTATION, RequestCategory.MEDICAL,
                RequestCategory.SUPPLIES, RequestCategory.SHELTER), categories);
    }

    @Test
    void multipleNeedsDeriveEveryCategoryInStableOrder() {
        assertEquals(List.of(RequestCategory.TRANSPORTATION, RequestCategory.MEDICAL,
                        RequestCategory.SUPPLIES, RequestCategory.SHELTER),
                RequestCategory.fromSupportNeeds(List.of("Find a shelter", "Medical staff",
                        "Ride to a shelter", "Supplies delivery")));
        assertEquals(List.of(RequestCategory.MEDICAL, RequestCategory.SHELTER),
                RequestCategory.fromSupportNeeds(List.of("Find a shelter", "Medical staff")));
        assertEquals(List.of(), RequestCategory.fromSupportNeeds(List.of()));
    }
}
