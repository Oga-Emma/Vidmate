package com.github.ogaemma.vidmate.testing;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.BeforeAll;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Base for tests that need JavaFX. They use real views, but never put a window on the screen. */
public abstract class FxTest {

    private static boolean started;

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        if (started) return;
        started = true;
        var ready = new CountDownLatch(1);
        Platform.startup(ready::countDown);
        Platform.setImplicitExit(false);
        assertTrue(ready.await(20, TimeUnit.SECONDS), "JavaFX did not start");
    }

    protected static <T> T onFx(Callable<T> action) {
        var task = new FutureTask<>(action);
        if (Platform.isFxApplicationThread()) task.run();
        else Platform.runLater(task);
        try {
            return task.get(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError(e.getCause() == null ? e : e.getCause());
        }
    }

    protected static void runOnFx(Runnable action) {
        onFx(() -> {
            action.run();
            return null;
        });
    }

    /** Waits until the condition, checked on the JavaFX thread, holds. */
    protected static void waitUntil(String what, Callable<Boolean> condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            if (onFx(condition)) return;
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
        fail("Timed out waiting until " + what);
    }

    /** Creates the cells of lists and tables, which otherwise happens when a window is shown. */
    protected static void layOut(Parent root) {
        root.applyCss();
        root.layout();
    }

    protected static void click(Node node, MouseButton button, int count) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, button, count,
                false, false, false, false, false, false, false, true, false, true, null));
    }

    protected static void click(Node node) {
        click(node, MouseButton.PRIMARY, 1);
    }

    protected static void doubleClick(Node node) {
        click(node, MouseButton.PRIMARY, 2);
    }
}
