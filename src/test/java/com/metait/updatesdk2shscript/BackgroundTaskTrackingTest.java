package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.controller.MainController;
import javafx.application.Platform;
import javafx.concurrent.Task;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

public class BackgroundTaskTrackingTest {

    @BeforeAll
    public static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Platform already initialized
        }
    }

    @Test
    public void testBackgroundTaskTracking() throws Exception {
        CountDownLatch testFinished = new CountDownLatch(1);
        Throwable[] error = new Throwable[1];

        Platform.runLater(() -> {
            try {
                MainController controller = new MainController();
                assertFalse(controller.hasActiveBackgroundTasks());

                CountDownLatch taskRunningLatch = new CountDownLatch(1);
                CountDownLatch finishTaskLatch = new CountDownLatch(1);

                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() throws Exception {
                        taskRunningLatch.countDown();
                        finishTaskLatch.await(5, TimeUnit.SECONDS);
                        return null;
                    }
                };

                task.setOnSucceeded(e -> {
                    // Once succeeded, let JavaFX thread handle removal
                    Platform.runLater(() -> {
                        try {
                            assertFalse(controller.hasActiveBackgroundTasks());
                            testFinished.countDown();
                        } catch (Throwable t) {
                            error[0] = t;
                            testFinished.countDown();
                        }
                    });
                });

                controller.startBackgroundTask(task, "Testipalvelu käynnissä");

                // Asynchronously verify task is running
                new Thread(() -> {
                    try {
                        assertTrue(taskRunningLatch.await(2, TimeUnit.SECONDS));
                        assertTrue(controller.hasActiveBackgroundTasks());
                        String desc = controller.getActiveBackgroundTasksDescription();
                        assertTrue(desc.contains("Testipalvelu käynnissä"));

                        // Allow task to finish
                        finishTaskLatch.countDown();
                    } catch (Throwable t) {
                        error[0] = t;
                        testFinished.countDown();
                    }
                }).start();

            } catch (Throwable t) {
                error[0] = t;
                testFinished.countDown();
            }
        });

        assertTrue(testFinished.await(5, TimeUnit.SECONDS), "Test timed out");
        if (error[0] != null) {
            if (error[0] instanceof Exception ex) throw ex;
            throw new RuntimeException(error[0]);
        }
    }
}
