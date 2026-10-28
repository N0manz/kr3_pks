package ru.mirea.legalservice.fx;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Создаёт главное окно из FXML. */
public class LegalServiceApplication extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/ru/mirea/legalservice/fx/main.fxml"));
        Scene scene = new Scene(loader.load(), 1280, 780);
        scene.getStylesheets().add(getClass().getResource("/ru/mirea/legalservice/fx/app.css").toExternalForm());
        stage.setTitle("Юридическая служба — обращения клиентов");
        stage.setMinWidth(1000);
        stage.setMinHeight(650);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        BackgroundTasks.shutdown();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
