package com.relief;

import java.io.IOException;
import java.util.UUID;

import com.model.HurricaneReliefSystem;
import com.model.Shelter;
import com.model.SystemAdmin;
import com.model.User;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

/**
 * JavaFX App
 */
public class App extends Application {

    private static Scene scene;
    private static Shelter mapDestination;
    private static UUID mapOwner;
    private static String mapReturnPage = "home";

    @Override
    public void start(Stage stage) throws IOException {
        scene = new Scene(loadFXML("signup"), 375, 780);
        stage.setTitle("KTPeach — Hurricane Relief");
        stage.setMinWidth(375);
        stage.setMinHeight(620);
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Switches the active scene root to the given FXML screen.
     *
     * @param fxml the FXML file name without extension
     * @throws IOException if the FXML file cannot be loaded
     */
    public static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    static void returnToLogin(Runnable endSession) throws IOException {
        Parent login = loadFXML("login");
        try {
            endSession.run();
        } finally {
            mapDestination = null;
            mapOwner = null;
            mapReturnPage = "home";
            scene.setRoot(login);
        }
    }

    /**
     * Returns the FXML name of the home screen for the currently logged-in user.
     *
     * @return the role-specific home FXML name
     */
    public static String getHomePage() {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        if (user != null && user.getType() != null) {
            if (user.getType().equalsIgnoreCase("Volunteer")) {
                return "volunteer-home";
            }
            if (user.getType().equalsIgnoreCase("ShelterManager")
                    || user instanceof SystemAdmin) {
                return "admin-home";
            }
        }
        return "home";
    }

    /**
     * Checks whether an FXML view resource exists in the application package.
     *
     * @param fxml the FXML file name without extension
     * @return true if the FXML resource can be loaded
     */
    public static boolean hasView(String fxml) {
        return fxml != null && App.class.getResource(fxml + ".fxml") != null;
    }

    /**
     * Opens the map screen for the given destination shelter and return page.
     * A null destination uses the latest request's choice when active, otherwise the closest match.
     *
     * @param destination the shelter to route to, or null to auto-select
     * @param returnPage the FXML screen name to return to when going back
     * @throws IOException if the map screen cannot be loaded
     */
    public static void openMap(Shelter destination, String returnPage) throws IOException {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        mapOwner = user == null ? null : user.getUserID();
        mapDestination = destination;
        mapReturnPage = "shelter-details".equals(returnPage) || "shelters".equals(returnPage)
                || "requests".equals(returnPage) || "volunteer-home".equals(returnPage)
                || "volunteer-requests".equals(returnPage)
                || "admin-home".equals(returnPage) || "admin-requests".equals(returnPage)
                || "profile".equals(returnPage)
                || "volunteer-request-details".equals(returnPage)
                || "volunteer-assignment".equals(returnPage)
                ? returnPage : getHomePage();
        setRoot("map");
    }

    /**
     * Returns the shelter destination selected for the current user's map session.
     *
     * @return the selected destination shelter, or null if none or owned by another user
     */
    public static Shelter getMapDestination() {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        return user != null && user.getUserID().equals(mapOwner) ? mapDestination : null;
    }

    /**
     * Returns the screen name the map back action should navigate to.
     *
     * @return the return page FXML name
     */
    public static String getMapReturnPage() {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        return user != null && user.getUserID().equals(mapOwner) ? mapReturnPage : getHomePage();
    }

    private static Parent loadFXML(String fxml) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(App.class.getResource(fxml + ".fxml"));
        Parent root = fxmlLoader.load();
        if (root instanceof BorderPane) {
            GlobalNavigation.install(fxml, (BorderPane) root);
        }
        return root;
    }

    /**
     * Launches the JavaFX application.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch();
    }

}
