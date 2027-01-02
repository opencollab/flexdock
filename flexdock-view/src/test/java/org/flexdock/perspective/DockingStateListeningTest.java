package org.flexdock.perspective;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.defaults.DefaultDockingPort;
import org.flexdock.docking.event.DockingEvent;
import org.flexdock.docking.event.DockingListener;
import org.flexdock.docking.state.DockingState;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// In the same package as PerspectiveManager, as the docking state listening switch is package-private
class DockingStateListeningTest {

    // stands for application code that throws while the port is cleared
    private static class FailingPort extends DefaultDockingPort {

        @Override
        public void clear() {
            throw new IllegalStateException("clear failed");
        }

    }

    @BeforeEach
    @AfterEach
    void enableListening() {
        PerspectiveManager.setDockingStateListening(true);
    }

    @Test
    void testClearFailureRestoresListening() {
        assertThrows(IllegalStateException.class, () -> PerspectiveManager.clear(new FailingPort()));
        assertTrue(PerspectiveManager.isDockingStateListening());
    }

    @Test
    void testLayoutSequenceFailureRestoresListening() {
        assertThrows(IllegalStateException.class, () -> new LayoutSequence().apply(new FailingPort()));
        assertTrue(PerspectiveManager.isDockingStateListening());
    }

    @Test
    void testUnloadedDockablesAreNotRecordedAsClosed() {
        View view = new View("listening.A", "A");
        new Viewport().dock((Dockable) view);
        List<Boolean> listening = new ArrayList<>();
        view.addDockingListener(new DockingListener.Stub() {
            @Override
            public void undockingComplete(DockingEvent evt) {
                listening.add(PerspectiveManager.isDockingStateListening());
            }
        });

        Perspective perspective = new Perspective("listening", "listening");
        perspective.getLayout().setDockingState("listening.A", new DockingState("listening.A"));
        perspective.unload();

        assertFalse(DockingManager.isDocked((Dockable) view));
        assertEquals(Collections.singletonList(false), listening);
        assertTrue(PerspectiveManager.isDockingStateListening());
    }

}
