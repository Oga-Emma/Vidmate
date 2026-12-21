package com.github.ogaemma.vidmate.view;

import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/** A name with its value at the far end, and a line above. */
public class FactRow extends HBox {

    public FactRow(String name, String value) {
        getStyleClass().add("fact-row");
        var nameLabel = new Label(name);
        nameLabel.getStyleClass().add("fact-name");
        nameLabel.setMinWidth(Region.USE_PREF_SIZE);

        var gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);

        var valueLabel = new Label(value);
        valueLabel.getStyleClass().add("fact-value");
        valueLabel.setTextOverrun(OverrunStyle.LEADING_ELLIPSIS); // the end of a path says the most
        valueLabel.setTooltip(new Tooltip(value));
        getChildren().addAll(nameLabel, gap, valueLabel);
    }
}
