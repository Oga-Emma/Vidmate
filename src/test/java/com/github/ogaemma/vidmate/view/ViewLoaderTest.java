package com.github.ogaemma.vidmate.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ViewLoaderTest {

    @Test
    void missingViewIsNamed() {
        var error = assertThrows(NullPointerException.class, () -> ViewLoader.forView("no-view.fxml", type -> null));

        assertEquals("Missing view: no-view.fxml", error.getMessage());
    }
}
