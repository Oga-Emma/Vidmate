package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.testing.InMemoryPreferences;
import javafx.css.PseudoClass;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeServiceTest {

    private final InMemoryPreferences preferences = new InMemoryPreferences();

    @Test
    void startsDarkAndRemembersAChange() {
        var service = new ThemeService(preferences);
        assertFalse(service.lightProperty().get());

        service.toggle();

        assertTrue(service.lightProperty().get());
        assertTrue(new ThemeService(preferences).lightProperty().get());
    }

    @Test
    void rootFollowsTheTheme() {
        var service = new ThemeService(preferences);
        var root = new Region();
        service.applyTo(root);
        assertFalse(isLight(root));

        service.toggle();
        assertTrue(isLight(root));

        service.toggle();
        assertFalse(isLight(root));
    }

    @Test
    void readsTheSettingOfTheRealApp() {
        assertNotNull(new ThemeService().lightProperty());
    }

    private static boolean isLight(Region root) {
        return root.getPseudoClassStates().contains(PseudoClass.getPseudoClass("light"));
    }
}
