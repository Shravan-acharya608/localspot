package com.foodspot.desktop;

import javafx.application.Application;

/**
 * Plain launcher entrypoint so JavaFX launches cleanly from classpath via Gradle or java -cp.
 */
public final class FoodSpotDesktopLauncher {

    private FoodSpotDesktopLauncher() {}

    public static void main(String[] args) {
        Application.launch(FoodSpotDesktopApp.class, args);
    }
}
