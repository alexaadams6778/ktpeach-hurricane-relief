package com.relief;

import javafx.application.Application;
import com.model.HurricaneReliefSystem;
import com.model.Shelter;
import com.model.User;
import java.util.UUID;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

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

    public static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    /** A null destination uses the latest request's choice when active, otherwise the closest match. */
    public static void openMap(Shelter destination, String returnPage) throws IOException {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        mapOwner = user == null ? null : user.getUserID();
        mapDestination = destination;
        mapReturnPage = "shelter-details".equals(returnPage) || "shelters".equals(returnPage) || "requests".equals(returnPage)
                ? returnPage : "home";
        setRoot("map");
    }

    public static Shelter getMapDestination() {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        return user != null && user.getUserID().equals(mapOwner) ? mapDestination : null;
    }

    public static String getMapReturnPage() {
        User user = HurricaneReliefSystem.getInstance().getCurrentUser();
        return user != null && user.getUserID().equals(mapOwner) ? mapReturnPage : "home";
    }

    private static Parent loadFXML(String fxml) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(App.class.getResource(fxml + ".fxml"));
        return fxmlLoader.load();
    }

    public static void main(String[] args) {
        launch();
    }

}