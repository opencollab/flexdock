package org.flexdock.perspective;

import org.flexdock.docking.defaults.DefaultDockingPort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
    void testClearFailureLeavesListeningOff() {
        assertThrows(IllegalStateException.class, () -> PerspectiveManager.clear(new FailingPort()));
        assertFalse(PerspectiveManager.isDockingStateListening());
    }

    @Test
    void testLayoutSequenceFailureLeavesListeningOff() {
        assertThrows(IllegalStateException.class, () -> new LayoutSequence().apply(new FailingPort()));
        assertFalse(PerspectiveManager.isDockingStateListening());
    }

}
