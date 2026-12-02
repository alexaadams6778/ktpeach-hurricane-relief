package com.controllers;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import javafx.scene.control.Alert;
import javafx.stage.FileChooser;
import javafx.stage.Window;

final class DetailsTextExporter {
    private DetailsTextExporter() { }

    static void save(Window owner, String title, String defaultName, String... fields) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export " + title.toLowerCase(Locale.ROOT));
        chooser.setInitialFileName(defaultName);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text files (*.txt)", "*.txt"));
        File file = chooser.showSaveDialog(owner);
        if (file == null) return;

        try {
            write(file.toPath(), title, fields);
        } catch (IllegalArgumentException e) {
            showError(owner, e.getMessage());
        } catch (IOException e) {
            showError(owner, "The export could not be saved. Check the destination and try again.");
        }
    }

    static String field(String label, String value) {
        if (value == null || value.isBlank()) return "";
        return label + ": " + value.strip().replaceAll("\\R", "\n  ") + "\n";
    }

    static void write(Path file, String title, String... fields) throws IOException {
        if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txt")) {
            throw new IllegalArgumentException("Choose a filename ending in .txt.");
        }
        Files.writeString(file, title + "\n\n" + String.join("", fields), StandardCharsets.UTF_8);
    }

    private static void showError(Window owner, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.initOwner(owner);
        alert.setHeaderText("Export failed");
        alert.showAndWait();
    }
}
