package com.controllers;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import com.model.EmergencyContact;
import com.model.HurricaneReliefSystem;
import com.model.Location;
import com.model.User;
import com.relief.App;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Shows the signed-in resident's profile and saves changes through the facade. */
public class ProfileController {
    @FXML private VBox profileView, editContactView, editLocationView, contactsView, addContactView, editMedicalView;
    @FXML private VBox editTitleBox, contactList, contactEditList;
    @FXML private HBox identityRow, bottomNav;
    @FXML private Button backButton;
    @FXML private Label initialsLabel, nameLabel, usernameLabel, typeLabel, editTitleLabel, editSubtitleLabel, feedbackLabel;
    @FXML private Label emailValue, phoneValue, dobValue, addressValue, cityStateValue;
    @FXML private FlowPane medicalList, medicalEditList;
    @FXML private TextField firstNameField, lastNameField, emailField, phoneField, dobField;
    @FXML private TextField addressField, cityField, stateField, zipField;
    @FXML private TextField contactFirstField, contactLastField, relationshipField, contactAgeField, contactPhoneField, contactEmailField;
    @FXML private TextField newMedicalField;

    private final HurricaneReliefSystem system = HurricaneReliefSystem.getInstance();
    private ArrayList<String> pendingMedical = new ArrayList<String>();

    @FXML
    private void initialize() {
        refreshProfile();
        showView(profileView, "", "");
    }

    /* ---------- Showing the profile ---------- */

    private void refreshProfile() {
        User user = system.getCurrentUser();
        contactList.getChildren().clear();
        medicalList.getChildren().clear();
        if (user == null) {
            nameLabel.setText("Not logged in");
            usernameLabel.setText("Please log in to see your profile.");
            typeLabel.setVisible(false);
            return;
        }
        String first = clean(user.getFirstName());
        String last = clean(user.getLastName());
        nameLabel.setText((first + " " + last).trim());
        initialsLabel.setText(initials(first, last));
        usernameLabel.setText("@" + clean(user.getUsername()));
        typeLabel.setText(typeName(user.getType()));

        emailValue.setText(orNotAdded(user.getEmail()));
        phoneValue.setText(orNotAdded(user.getPhoneNumber()));
        dobValue.setText(user.getDob() == null ? "Not added"
                : new SimpleDateFormat("MMMM d, yyyy", Locale.US).format(user.getDob()));

        Location location = user.getLocation();
        if (location == null || clean(location.getAddress()).isEmpty()) {
            addressValue.setText("No address added");
            cityStateValue.setText("");
        } else {
            addressValue.setText(clean(location.getAddress()));
            cityStateValue.setText(clean(location.getCity()) + ", " + clean(location.getState())
                    + " " + clean(location.getZipCode()));
        }

        ArrayList<EmergencyContact> contacts = user.getEmergencyContacts();
        if (contacts == null || contacts.isEmpty()) {
            contactList.getChildren().add(smallText("No emergency contacts added yet."));
        } else {
            for (EmergencyContact contact : contacts) {
                contactList.getChildren().add(contactRow(contact, false));
            }
        }

        ArrayList<String> medical = user.getMedicalInfo();
        if (medical == null || medical.isEmpty()) {
            medicalList.getChildren().add(smallText("No medical info added."));
        } else {
            for (String item : medical) {
                medicalList.getChildren().add(tag(item));
            }
        }
    }

    private HBox contactRow(EmergencyContact contact, boolean removable) {
        Label avatarText = new Label(initials(clean(contact.getFirstName()), clean(contact.getLastName())));
        avatarText.getStyleClass().add("profile-contact-initials");
        StackPane avatar = new StackPane(avatarText);
        avatar.setMinSize(36, 36);
        avatar.setPrefSize(36, 36);
        avatar.setMaxSize(36, 36);
        avatar.getStyleClass().add("profile-contact-avatar");

        Label name = new Label(clean(contact.getFirstName()) + " " + clean(contact.getLastName()));
        name.getStyleClass().add("card-title");
        VBox details = new VBox(2, name,
                smallText(clean(contact.getRelationship()) + " · " + clean(contact.getPhoneNumber())));
        if (!clean(contact.getEmail()).isEmpty()) {
            details.getChildren().add(smallText(clean(contact.getEmail())));
        }
        details.setMinWidth(0);
        HBox.setHgrow(details, Priority.ALWAYS);

        HBox row = new HBox(12, avatar, details);
        row.setAlignment(Pos.CENTER_LEFT);
        if (removable) {
            Button remove = new Button("Remove");
            remove.getStyleClass().add("profile-danger-link");
            remove.setOnAction(event -> removeContact(contact));
            row.getChildren().add(remove);
        }
        return row;
    }

    /* ---------- Contact info ---------- */

    @FXML private void showEditContact() {
        User user = system.getCurrentUser();
        if (user == null) return;
        firstNameField.setText(clean(user.getFirstName()));
        lastNameField.setText(clean(user.getLastName()));
        emailField.setText(clean(user.getEmail()));
        phoneField.setText(clean(user.getPhoneNumber()));
        dobField.setText(user.getDob() == null ? "" : new SimpleDateFormat("yyyy-MM-dd").format(user.getDob()));
        showView(editContactView, "Contact info", "How volunteers and shelters can reach you.");
    }

    @FXML private void saveContactInfo() {
        String first = firstNameField.getText().trim();
        String last = lastNameField.getText().trim();
        String email = emailField.getText().trim();
        String phone = phoneField.getText().trim();
        if (first.isEmpty() || last.isEmpty()) {
            showFeedback("Please enter your first and last name.");
            return;
        }
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            showFeedback("Please enter a valid email address.");
            return;
        }
        Date dob = null;
        if (!dobField.getText().trim().isEmpty()) {
            try {
                SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
                format.setLenient(false);
                dob = format.parse(dobField.getText().trim());
            } catch (ParseException e) {
                showFeedback("Enter your date of birth as YYYY-MM-DD.");
                return;
            }
        }
        if (system.updateContactInfo(first, last, email, phone, dob)) {
            backToProfile();
        } else {
            showFeedback("Your contact info could not be saved. Please log in again.");
        }
    }

    /* ---------- Home location ---------- */

    @FXML private void showEditLocation() {
        User user = system.getCurrentUser();
        if (user == null) return;
        Location location = user.getLocation();
        addressField.setText(location == null ? "" : clean(location.getAddress()));
        cityField.setText(location == null ? "" : clean(location.getCity()));
        stateField.setText(location == null ? "" : clean(location.getState()));
        zipField.setText(location == null ? "" : clean(location.getZipCode()));
        showView(editLocationView, "Home location", "Used to suggest nearby shelters and fill in new requests.");
    }

    @FXML private void saveLocation() {
        String address = addressField.getText().trim();
        String city = cityField.getText().trim();
        String state = stateField.getText().trim().toUpperCase(Locale.ROOT);
        String zip = zipField.getText().trim();
        if (address.isEmpty() || city.isEmpty() || !state.matches("[A-Z]{2}") || !zip.matches("[0-9]{5}")) {
            showFeedback("Enter a street, city, two-letter state and five-digit ZIP code.");
            return;
        }
        Location location = system.createLocation(address, city, state, zip);
        if (system.updateHomeLocation(location)) {
            backToProfile();
        } else {
            showFeedback("Your location could not be saved. Please log in again.");
        }
    }

    /* ---------- Emergency contacts ---------- */

    @FXML private void showContacts() {
        refreshContactEditList();
        showView(contactsView, "Emergency contacts", "People we can reach if we can't reach you.");
    }

    private void refreshContactEditList() {
        contactEditList.getChildren().clear();
        User user = system.getCurrentUser();
        if (user == null || user.getEmergencyContacts() == null || user.getEmergencyContacts().isEmpty()) {
            contactEditList.getChildren().add(smallText("No emergency contacts added yet."));
            return;
        }
        for (EmergencyContact contact : user.getEmergencyContacts()) {
            contactEditList.getChildren().add(contactRow(contact, true));
        }
    }

    private void removeContact(EmergencyContact contact) {
        if (!confirm("Remove " + clean(contact.getFirstName()) + "?",
                "They will no longer be listed as one of your emergency contacts.")) {
            return;
        }
        if (system.removeEmergencyContact(contact)) {
            refreshContactEditList();
            refreshProfile();
        } else {
            showFeedback("That contact could not be removed.");
        }
    }

    @FXML private void showAddContact() {
        contactFirstField.clear();
        contactLastField.clear();
        relationshipField.clear();
        contactAgeField.clear();
        contactPhoneField.clear();
        contactEmailField.clear();
        showView(addContactView, "Add emergency contact", "Someone we can reach if we can't reach you.");
    }

    @FXML private void saveContact() {
        String first = contactFirstField.getText().trim();
        String last = contactLastField.getText().trim();
        String relationship = relationshipField.getText().trim();
        String phone = contactPhoneField.getText().trim();
        String email = contactEmailField.getText().trim();
        if (first.isEmpty() || last.isEmpty() || relationship.isEmpty() || phone.isEmpty()) {
            showFeedback("Please enter their name, relationship and phone number.");
            return;
        }
        if (!email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            showFeedback("Please enter a valid email address or leave it blank.");
            return;
        }
        int age = 0;
        if (!contactAgeField.getText().trim().isEmpty()) {
            try {
                age = Integer.parseInt(contactAgeField.getText().trim());
            } catch (NumberFormatException e) {
                age = -1;
            }
            if (age < 0) {
                showFeedback("Age must be a whole number.");
                return;
            }
        }
        if (system.getCurrentUser() == null) {
            showFeedback("Please log in again to add a contact.");
            return;
        }
        system.addEmergencyContact(new EmergencyContact(first, last, age, email, phone, relationship));
        system.saveUsers();
        backToProfile();
    }

    /* ---------- Medical info ---------- */

    @FXML private void showEditMedical() {
        User user = system.getCurrentUser();
        if (user == null) return;
        pendingMedical = user.getMedicalInfo() == null
                ? new ArrayList<String>() : new ArrayList<String>(user.getMedicalInfo());
        newMedicalField.clear();
        refreshMedicalEditList();
        showView(editMedicalView, "Medical info", "Shared only with volunteers assigned to your request.");
    }

    private void refreshMedicalEditList() {
        medicalEditList.getChildren().clear();
        if (pendingMedical.isEmpty()) {
            medicalEditList.getChildren().add(smallText("Nothing added yet."));
            return;
        }
        for (String item : pendingMedical) {
            Button remove = new Button("✕");
            remove.getStyleClass().add("profile-tag-remove");
            remove.setAccessibleText("Remove " + item);
            remove.setOnAction(event -> {
                pendingMedical.remove(item);
                refreshMedicalEditList();
            });
            Label text = new Label(item);
            HBox chip = new HBox(4, text, remove);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.getStyleClass().add("profile-tag");
            medicalEditList.getChildren().add(chip);
        }
    }

    @FXML private void addMedical() {
        String text = newMedicalField.getText().trim();
        if (text.isEmpty()) return;
        if (!pendingMedical.contains(text)) {
            pendingMedical.add(text);
        }
        newMedicalField.clear();
        refreshMedicalEditList();
    }

    @FXML private void saveMedical() {
        if (system.updateMedicalInfo(pendingMedical)) {
            backToProfile();
        } else {
            showFeedback("Your medical info could not be saved. Please log in again.");
        }
    }

    /* ---------- Account ---------- */

    @FXML private void logOut() throws IOException {
        if (confirm("Log out?", "You'll need your email and password to log back in. Your requests stay saved.")) {
            system.logout();
            App.setRoot("login");
        }
    }

    @FXML private void requestDeletion() {
        if (confirm("Request account deletion?",
                "An admin will review your request and delete your account and its information. "
                + "Open help requests will be cancelled. This can't be undone.")) {
            showPreview("Request account deletion", "Account deletion requests are not available yet.");
        }
    }

    /* ---------- Navigation ---------- */

    @FXML private void backToProfile() {
        refreshProfile();
        showView(profileView, "", "");
    }

    @FXML private void goHome() throws IOException {
        App.setRoot(App.getHomePage());
    }

    @FXML private void goShelters() throws IOException {
        App.setRoot("shelters");
    }

    @FXML private void showMap() throws IOException {
        App.openMap(null, "profile");
    }

    @FXML private void showRequests() {
        showPreview("Requests", "The requests screen is not connected to the bottom bar yet.");
    }

    /* ---------- Helpers ---------- */

    private void showView(VBox view, String title, String subtitle) {
        boolean onProfile = view == profileView;
        setShown(profileView, onProfile);
        setShown(editContactView, view == editContactView);
        setShown(editLocationView, view == editLocationView);
        setShown(contactsView, view == contactsView);
        setShown(addContactView, view == addContactView);
        setShown(editMedicalView, view == editMedicalView);
        setShown(identityRow, onProfile);
        setShown(bottomNav, onProfile);
        setShown(backButton, !onProfile);
        setShown(editTitleBox, !onProfile);
        editTitleLabel.setText(title);
        editSubtitleLabel.setText(subtitle);
        showFeedback("");
    }

    private void showFeedback(String message) {
        feedbackLabel.setText(message);
        setShown(feedbackLabel, !message.isEmpty());
    }

    private void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    private Label tag(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("profile-tag");
        return label;
    }

    private Label smallText(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("profile-small");
        return label;
    }

    private String initials(String first, String last) {
        String result = (first.isEmpty() ? "" : first.substring(0, 1))
                + (last.isEmpty() ? "" : last.substring(0, 1));
        return result.isEmpty() ? "?" : result.toUpperCase(Locale.ROOT);
    }

    private String typeName(String type) {
        if (type == null) return "";
        if (type.equalsIgnoreCase("Victim")) return "Resident";
        return type;
    }

    private String orNotAdded(String text) {
        return clean(text).isEmpty() ? "Not added" : clean(text);
    }

    private String clean(String text) {
        return text == null ? "" : text.trim();
    }

    private boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(profileView.getScene().getWindow());
        alert.setTitle("KTPeach");
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private void showPreview(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(profileView.getScene().getWindow());
        alert.setTitle("KTPeach");
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.showAndWait();
    }
}