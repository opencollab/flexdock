package org.flexdock.test.docking;

import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.perspective.PerspectiveManager;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.Test;

import javax.swing.UIManager;
import java.awt.EventQueue;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.AWTEventListenerProxy;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
        // The isolated FlexDock adds listeners to the shared UIManager, focus manager and toolkit, which must
        // not outlive the closed class loader: a later event would make them load classes from it
        KeyboardFocusManager focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        Toolkit toolkit = Toolkit.getDefaultToolkit();
        List<PropertyChangeListener> uiListeners = Arrays.asList(UIManager.getPropertyChangeListeners());
        List<PropertyChangeListener> focusListeners = Arrays.asList(focusManager.getPropertyChangeListeners());
        List<AWTEventListener> awtListeners = getAwtEventListeners(toolkit);
        try (URLClassLoader loader = new URLClassLoader(urls, null)) {
            Class<?> type = loader.loadClass(scenarioClass.getName());
            return ((Callable<?>) type.getDeclaredConstructor().newInstance()).call();
        } finally {
            // the focus listener is added in invokeLater
            EventQueue.invokeAndWait(() -> { });
            for (PropertyChangeListener listener : UIManager.getPropertyChangeListeners()) {
                if (!uiListeners.contains(listener)) {
                    UIManager.removePropertyChangeListener(listener);
                }
            }
            for (PropertyChangeListener listener : focusManager.getPropertyChangeListeners()) {
                if (!focusListeners.contains(listener)) {
                    focusManager.removePropertyChangeListener(listener);
                }
            }
            for (AWTEventListener listener : getAwtEventListeners(toolkit)) {
                if (!awtListeners.contains(listener)) {
                    toolkit.removeAWTEventListener(listener);
                }
            }
        }
    }

    private static List<AWTEventListener> getAwtEventListeners(Toolkit toolkit) {
        List<AWTEventListener> result = new ArrayList<>();
        // listeners come wrapped with their event mask
        for (AWTEventListener listener : toolkit.getAWTEventListeners()) {
            result.add(((AWTEventListenerProxy) listener).getListener());
        }
        return result;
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
