package org.flexdock.test.docking;

import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.perspective.PerspectiveManager;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.*;

// FlexDock is loaded again in an isolated class loader, as the shared one has DockingManager initialised already
class InitializationOrderTest {

    public static class PerspectiveManagerFirst implements Callable<Boolean> {

        @Override
        public Boolean call() {
            PerspectiveManager perspectiveManager = PerspectiveManager.getInstance();
            Viewport viewport = new Viewport();
            View a = new View("init.a", null, null);
            View b = new View("init.b", "B");
            viewport.dock(a);
            a.dock(b, DockingConstants.SOUTH_REGION);
            // the docking state listener records the state of each docked dockable
            return perspectiveManager.getDockingState(b) != null;
        }

    }

    public static class DockingManagerFirst extends PerspectiveManagerFirst {

        @Override
        public Boolean call() {
            DockingManager.getLayoutManager();
            return super.call();
        }

    }

    private static Object callIsolated(Class<?> scenarioClass) throws Exception {
        String[] paths = System.getProperty("java.class.path").split(File.pathSeparator);
        URL[] urls = new URL[paths.length];
        for (int i = 0; i < paths.length; i++) {
            urls[i] = new File(paths[i]).toURI().toURL();
        }
        try (URLClassLoader loader = new URLClassLoader(urls, null)) {
            Class<?> type = loader.loadClass(scenarioClass.getName());
            return ((Callable<?>) type.getDeclaredConstructor().newInstance()).call();
        }
    }

    @Test
    void testPerspectiveManagerFirstRecordsNoDockingState() throws Exception {
        assertEquals(Boolean.FALSE, callIsolated(PerspectiveManagerFirst.class));
    }

    @Test
    void testDockingManagerFirstRecordsDockingState() throws Exception {
        assertEquals(Boolean.TRUE, callIsolated(DockingManagerFirst.class));
    }

}
