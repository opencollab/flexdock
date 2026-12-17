package org.flexdock.docking.activation;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingManager;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.lang.ref.WeakReference;

import static org.junit.jupiter.api.Assertions.*;

// A tracker belongs to a window, which cannot be created headless, so the test creates it directly
class ActiveDockableTrackerTest {

    @Test
    @SuppressWarnings("PMD.DoNotCallGarbageCollectionExplicitly")
    void testUnregisteredActiveDockableIsNotKept() throws InterruptedException {
        ActiveDockableTracker tracker = new ActiveDockableTracker();
        Dockable dockable = DockingManager.registerDockable(new JPanel(), "Active");
        tracker.setActive(dockable);
        assertTrue(dockable.getDockingProperties().isActive());
        DockingManager.unregisterDockable(dockable);
        WeakReference<Dockable> reference = new WeakReference<>(dockable);
        dockable = null;

        for (int i = 0; (i < 10) && (reference.get() != null); i++) {
            System.gc();
            Thread.sleep(100);
        }

        assertNull(reference.get());
        // Keeps the tracker reachable during the collection, or it would not hold anything
        assertNotNull(tracker);
    }

}
