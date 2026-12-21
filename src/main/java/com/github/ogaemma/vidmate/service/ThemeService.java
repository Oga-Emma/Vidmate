package com.github.ogaemma.vidmate.service;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.css.PseudoClass;
import javafx.scene.Node;

import java.util.prefs.Preferences;

/** Light or dark appearance: one setting for the whole app, remembered between launches. */
public class ThemeService {

    private static final PseudoClass LIGHT_CLASS = PseudoClass.getPseudoClass("light");
    private static final String PREFERENCES_NODE = "com/github/ogaemma/vidmate";
    private static final String LIGHT_KEY = "lightTheme";

    private final Preferences preferences;
    private final ReadOnlyBooleanWrapper light;

    public ThemeService() {
        this(Preferences.userRoot().node(PREFERENCES_NODE));
    }

    public ThemeService(Preferences preferences) {
        this.preferences = preferences;
        this.light = new ReadOnlyBooleanWrapper(preferences.getBoolean(LIGHT_KEY, false));
    }

    public ReadOnlyBooleanProperty lightProperty() {
        return light.getReadOnlyProperty();
    }

    public void toggle() {
        light.set(!light.get());
        preferences.putBoolean(LIGHT_KEY, light.get());
    }

    /** Keeps the scene's root node in step with the theme; app.css swaps its colors on ".root:light". */
    public void applyTo(Node root) {
        root.pseudoClassStateChanged(LIGHT_CLASS, light.get());
        light.addListener((obs, was, isLight) -> root.pseudoClassStateChanged(LIGHT_CLASS, isLight));
    }
}
