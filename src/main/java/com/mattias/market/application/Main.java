package com.mattias.market.application;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            // Cargamos el FXML desde la ruta de resources que ya tienes configurada
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/mattias/market/view/Dashboard.fxml"));
            Parent root = loader.load();
            
            Scene scene = new Scene(root);
            
            // Conectamos el CSS que ya creaste
            scene.getStylesheets().add(getClass().getResource("/com/mattias/market/view/styles.css").toExternalForm());
            
            primaryStage.setTitle("Smart Market Dashboard");
            primaryStage.setScene(scene);
            primaryStage.show();
            
        } catch(Exception e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        launch(args); // Ahora sí funcionará porque "Main extends Application"
    }
}