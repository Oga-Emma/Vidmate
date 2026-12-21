package com.github.ogaemma.vidmate.view;

import javafx.fxml.FXMLLoader;
import javafx.util.Callback;

import java.util.Objects;

/** Finds the FXML files, which live in the "fxml" folder next to the application's root package. */
public final class ViewLoader {

    private static final String FXML_FOLDER = "/com/github/ogaemma/vidmate/fxml/";

    private ViewLoader() {
    }

    public static FXMLLoader forView(String fileName, Callback<Class<?>, Object> controllerFactory) {
        var url = Objects.requireNonNull(ViewLoader.class.getResource(FXML_FOLDER + fileName),
                () -> "Missing view: " + fileName);
        var loader = new FXMLLoader(url);
        loader.setControllerFactory(controllerFactory);
        return loader;
    }
}
