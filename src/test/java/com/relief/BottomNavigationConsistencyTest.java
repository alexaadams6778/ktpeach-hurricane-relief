package com.relief;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

class BottomNavigationConsistencyTest {
    private static final List<String> NAV_SCREENS = List.of(
            "home",
            "requests",
            "shelters",
            "shelter-details",
            "map",
            "profile",
            "volunteer-home",
            "volunteer-requests",
            "volunteer-request-details",
            "volunteer-assignment",
            "admin-home",
            "admin-requests"
    );

    @Test
    void allPrimaryAndDetailScreensShareIdenticalFiveSlotBottomNavigation() throws Exception {
        for (String screen : NAV_SCREENS) {
            Document document;
            try (InputStream stream = getClass().getResourceAsStream("/com/relief/" + screen + ".fxml")) {
                assertNotNull(stream, "Missing FXML for " + screen);
                document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(stream);
            }

            Element root = document.getDocumentElement();
            Element bottom = firstChildElement(root, "bottom");
            assertNotNull(bottom, screen + " must define <bottom>");

            Element bar = firstChildElement(bottom, "HBox");
            assertNotNull(bar, screen + " <bottom> must contain an HBox");
            assertEquals("false", bar.getAttribute("fillHeight"), screen + " HBox fillHeight");
            assertEquals("CENTER", bar.getAttribute("alignment"), screen + " HBox alignment");
            assertTrue(hasStyleClass(bar, "bottom-nav"), screen + " missing bottom-nav styleClass");
            assertTrue(hasStyleClass(bar, "map-bottom-nav"), screen + " missing map-bottom-nav styleClass");

            List<Element> buttons = childElements(bar, "Button");
            assertEquals(5, buttons.size(), screen + " should have 5 bottom nav buttons");

            assertSideButton(screen, buttons.get(0), "Home",
                    "M 2 10 L 12 2 L 22 10 M 5 8 L 5 22 L 10 22 L 10 14 L 14 14 L 14 22 L 19 22 L 19 8");
            assertSideButton(screen, buttons.get(1), "Requests",
                    "M 6 2 L 16 2 L 20 6 L 20 22 L 6 22 Z M 9 9 L 17 9 M 9 13 L 17 13 M 9 17 L 15 17");
            assertMapButton(screen, buttons.get(2));
            assertSideButton(screen, buttons.get(3), "Shelters",
                    "M 2 10 L 12 2 L 22 10 M 5 8 L 5 22 L 10 22 L 10 14 L 14 14 L 14 22 L 19 22 L 19 8");
            assertSideButton(screen, buttons.get(4), "Profile",
                    "M 16 6 A 4 4 0 1 1 8 6 A 4 4 0 1 1 16 6 M 4 22 L 4 19 C 4 13 20 13 20 19 L 20 22");

            String controllerName = root.getAttribute("fx:controller");
            assertFalse(controllerName.isBlank(), screen + " must declare fx:controller");
            Class<?> controllerClass = Class.forName(controllerName);
            String expectedAction = "map".equals(screen) ? "findRoute" : "showMap";
            Method mapHandler = controllerClass.getDeclaredMethod(expectedAction);
            assertNotNull(mapHandler, controllerName + " missing " + expectedAction);
            assertEquals("#" + expectedAction, buttons.get(2).getAttribute("onAction"),
                    screen + " Map button onAction");
        }
    }

    @Test
    void adminRequestsSelectsRequestsTabInsteadOfHome() throws Exception {
        Document document;
        try (InputStream stream = getClass().getResourceAsStream("/com/relief/admin-requests.fxml")) {
            assertNotNull(stream, "Missing FXML for admin-requests");
            document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(stream);
        }

        Element bottom = firstChildElement(document.getDocumentElement(), "bottom");
        Element bar = firstChildElement(bottom, "HBox");
        List<Element> buttons = childElements(bar, "Button");

        assertFalse(hasStyleClass(buttons.get(0), "nav-selected"), "Home must not be selected on admin-requests");
        assertTrue(hasStyleClass(buttons.get(1), "nav-selected"), "Requests must be selected on admin-requests");
    }

    @Test
    void volunteerRequestsSelectsRequestsTabInsteadOfHome() throws Exception {
        Document document;
        try (InputStream stream = getClass().getResourceAsStream("/com/relief/volunteer-requests.fxml")) {
            assertNotNull(stream, "Missing FXML for volunteer-requests");
            document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(stream);
        }

        Element bottom = firstChildElement(document.getDocumentElement(), "bottom");
        Element bar = firstChildElement(bottom, "HBox");
        List<Element> buttons = childElements(bar, "Button");

        assertFalse(hasStyleClass(buttons.get(0), "nav-selected"), "Home must not be selected on volunteer-requests");
        assertTrue(hasStyleClass(buttons.get(1), "nav-selected"), "Requests must be selected on volunteer-requests");
        assertTrue(App.hasView("volunteer-requests"), "App.hasView must find volunteer-requests.fxml");
    }

    private static void assertSideButton(String screen, Element button, String labelText, String iconPath) {
        assertEquals(labelText, button.getAttribute("accessibleText"), screen + " accessibleText");
        assertEquals("0", button.getAttribute("minWidth"), screen + " " + labelText + " minWidth");
        assertEquals("0", button.getAttribute("prefWidth"), screen + " " + labelText + " prefWidth");
        assertEquals("Infinity", button.getAttribute("maxWidth"), screen + " " + labelText + " maxWidth");
        assertEquals("44", button.getAttribute("minHeight"), screen + " " + labelText + " minHeight");
        assertEquals("44", button.getAttribute("prefHeight"), screen + " " + labelText + " prefHeight");
        assertEquals("44", button.getAttribute("maxHeight"), screen + " " + labelText + " maxHeight");
        assertEquals("ALWAYS", button.getAttribute("HBox.hgrow"), screen + " " + labelText + " hgrow");
        assertTrue(hasStyleClass(button, "nav-button"), screen + " " + labelText + " nav-button styleClass");
        assertFalse(hasStyleClass(button, "map-nav-button"), screen + " " + labelText + " map-nav-button");

        Element graphic = firstChildElement(button, "graphic");
        Element vbox = firstChildElement(graphic, "VBox");
        assertNotNull(vbox, screen + " " + labelText + " graphic VBox");
        assertEquals("5", vbox.getAttribute("spacing"), screen + " " + labelText + " graphic spacing");
        Element svg = firstChildElement(vbox, "SVGPath");
        Element label = firstChildElement(vbox, "Label");
        assertNotNull(svg, screen + " " + labelText + " SVGPath");
        assertNotNull(label, screen + " " + labelText + " Label");
        assertEquals(iconPath, svg.getAttribute("content"), screen + " " + labelText + " icon path");
        assertEquals(labelText, label.getAttribute("text"), screen + " " + labelText + " label text");
        assertTrue(hasStyleClass(label, "nav-label"), screen + " " + labelText + " nav-label");
    }

    private static void assertMapButton(String screen, Element button) {
        assertEquals("Map to your selected or suggested shelter", button.getAttribute("accessibleText"),
                screen + " Map accessibleText");
        assertEquals("64", button.getAttribute("minWidth"), screen + " Map minWidth");
        assertEquals("64", button.getAttribute("prefWidth"), screen + " Map prefWidth");
        assertEquals("64", button.getAttribute("maxWidth"), screen + " Map maxWidth");
        assertEquals("64", button.getAttribute("minHeight"), screen + " Map minHeight");
        assertEquals("64", button.getAttribute("prefHeight"), screen + " Map prefHeight");
        assertEquals("64", button.getAttribute("maxHeight"), screen + " Map maxHeight");
        assertTrue(hasStyleClass(button, "map-nav-button"), screen + " Map map-nav-button styleClass");
        assertEquals("map".equals(screen), hasStyleClass(button, "map-nav-selected"),
                screen + " Map map-nav-selected state");

        Element graphic = firstChildElement(button, "graphic");
        Element vbox = firstChildElement(graphic, "VBox");
        assertNotNull(vbox, screen + " Map graphic VBox");
        assertEquals("2", vbox.getAttribute("spacing"), screen + " Map graphic spacing");
        Element svg = firstChildElement(vbox, "SVGPath");
        Element label = firstChildElement(vbox, "Label");
        assertNotNull(svg, screen + " Map SVGPath");
        assertNotNull(label, screen + " Map Label");
        assertEquals("M 3 5 L 9 2 L 15 5 L 21 2 L 21 19 L 15 22 L 9 19 L 3 22 Z M 9 2 L 9 19 M 15 5 L 15 22",
                svg.getAttribute("content"), screen + " Map icon path");
        assertEquals("Map", label.getAttribute("text"), screen + " Map label text");
        assertTrue(hasStyleClass(svg, "map-nav-icon"), screen + " Map map-nav-icon");
        assertTrue(hasStyleClass(label, "map-nav-label"), screen + " Map map-nav-label");
    }

    private static boolean hasStyleClass(Element element, String target) {
        String raw = element.getAttribute("styleClass");
        for (String token : raw.split(",")) {
            if (target.equals(token.trim())) {
                return true;
            }
        }
        return false;
    }

    private static Element firstChildElement(Element parent, String tagName) {
        for (Element child : childElements(parent, tagName)) {
            return child;
        }
        return null;
    }

    private static List<Element> childElements(Element parent, String tagName) {
        List<Element> result = new ArrayList<>();
        if (parent == null) {
            return result;
        }
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element && tagName.equals(child.getNodeName())) {
                result.add((Element) child);
            }
        }
        return result;
    }
}
