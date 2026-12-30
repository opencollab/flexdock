package org.flexdock.test.docking;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.defaults.DefaultDockingPort;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;

import static org.junit.jupiter.api.Assertions.*;

class MaximizedDockingTest {

    private final DefaultDockingPort root = new DefaultDockingPort();
    private final Dockable a = DockingManager.registerDockable(new JPanel(), "A");

    @Test
    void testNoOtherDockables() {
        root.dock(a, DockingConstants.CENTER_REGION);
        DockingManager.toggleMaximized(a);
        DockingManager.toggleMaximized(a);
        assertSame(a.getComponent(), root.getDockedComponent());
        assertFalse(DockingManager.isMaximized(a));
    }

}
