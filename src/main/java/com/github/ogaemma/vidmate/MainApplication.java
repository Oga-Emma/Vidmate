package com.github.ogaemma.vidmate;

import com.github.ogaemma.vidmate.controller.ControllerFactory;
import com.github.ogaemma.vidmate.view.ViewLoader;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;

public class MainApplication extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        var loader = ViewLoader.forView("main-view.fxml", new ControllerFactory());
        stage.setTitle("Vidmate");
        stage.setScene(new Scene(loader.load()));

        var screenBounds = Screen.getPrimary().getVisualBounds();
        stage.setMinWidth(screenBounds.getWidth());
        stage.setMinHeight(screenBounds.getHeight());
        stage.setMaximized(true);
        stage.setResizable(true);

        stage.show();
    }
}
