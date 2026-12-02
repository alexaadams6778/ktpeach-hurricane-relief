package com.controllers;

import static com.controllers.DetailsTextExporter.field;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DetailsTextExporterTest {
    @TempDir
    Path directory;

    @Test
    void writesReadableUtf8ShelterConfirmation() throws Exception {
        Path file = directory.resolve("shelter-confirmation.txt");
        DetailsTextExporter.write(file, "Shelter confirmation",
                field("Shelter", "Centro José"), field("Spaces available", "0"),
                field("Available resources", "Water — 10\r\nBlankets — 5"));

        assertEquals("Shelter confirmation\n\nShelter: Centro José\nSpaces available: 0\n"
                + "Available resources: Water — 10\n  Blankets — 5\n",
                Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void omitsMissingOptionalRequestFields() throws Exception {
        Path file = directory.resolve("relief-request.txt");
        DetailsTextExporter.write(file, "Relief request details",
                field("Request reference", "#ABC12345"), field("Status", "Request complete"),
                field("Description", null), field("Pet details", "  "));

        assertEquals("Relief request details\n\nRequest reference: #ABC12345\nStatus: Request complete\n",
                Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void rejectsNonTextDestinationWithoutOverwritingIt() throws Exception {
        Path file = Files.writeString(directory.resolve("requests.json"), "[]");
        assertThrows(IllegalArgumentException.class,
                () -> DetailsTextExporter.write(file, "Relief request details", field("Status", "Open")));
        assertEquals("[]", Files.readString(file));
    }
}
