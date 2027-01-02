package org.flexdock.test.docking;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingStrategy;
import org.flexdock.docking.defaults.DefaultDockingPort;
import org.flexdock.docking.defaults.DefaultDockingStrategy;
import org.flexdock.docking.event.DockingEvent;
import org.flexdock.docking.event.DockingListener;
import org.flexdock.event.EventManager;
import org.flexdock.util.DockingUtility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DockingPortTest {

    private DefaultDockingPort port;
    private Dockable first;
    private Dockable second;
    private Dockable third;

    @BeforeEach
    void createPort() {
        port = new DefaultDockingPort();
        first = DockingManager.registerDockable(new JPanel(), "First");
        second = DockingManager.registerDockable(new JPanel(), "Second");
        third = DockingManager.registerDockable(new JPanel(), "Third");
    }

    private void assertSplit(Dockable docked, String region, int orientation) {
        port.dock(docked, region);

        JSplitPane split = assertInstanceOf(JSplitPane.class, port.getDockedComponent());
        assertEquals(orientation, split.getOrientation());
        assertSame(docked.getComponent(), port.getComponent(region));
        assertSame(first.getComponent(), port.getComponent(DockingUtility.flipRegion(region)));
    }

    @Test
    void testFirstDockableGoesToCenterWhateverTheRegion() {
        assertTrue(port.dock(first, DockingConstants.EAST_REGION));

        assertSame(first.getComponent(), port.getDockedComponent());
        assertTrue(DockingManager.isDocked(port, first));
    }

    @Test
    void testCenterRegionCreatesTabsAndSelectsNewest() {
        port.dock(first, DockingConstants.CENTER_REGION);
        port.dock(second, DockingConstants.CENTER_REGION);
        port.dock(third, DockingConstants.CENTER_REGION);

        JTabbedPane tabs = assertInstanceOf(JTabbedPane.class, port.getDockedComponent());
        assertEquals(3, tabs.getTabCount());
        assertSame(third.getComponent(), tabs.getSelectedComponent());
    }

    @Test
    void testHorizontalRegionsCreateHorizontalSplit() {
        port.dock(first, DockingConstants.CENTER_REGION);

        assertSplit(second, DockingConstants.WEST_REGION, JSplitPane.HORIZONTAL_SPLIT);
    }

    @Test
    void testVerticalRegionsCreateVerticalSplit() {
        port.dock(first, DockingConstants.CENTER_REGION);

        assertSplit(second, DockingConstants.NORTH_REGION, JSplitPane.VERTICAL_SPLIT);
    }

    @Test
    void testUndockFromTabsLeavesSingleComponent() {
        port.dock(first, DockingConstants.CENTER_REGION);
        port.dock(second, DockingConstants.CENTER_REGION);

        assertTrue(DockingManager.undock(second));

        assertSame(first.getComponent(), port.getDockedComponent());
        assertFalse(DockingManager.isDocked(second));
    }

    @Test
    void testUndockFromSplitCollapsesIt() {
        port.dock(first, DockingConstants.CENTER_REGION);
        port.dock(second, DockingConstants.SOUTH_REGION);

        assertTrue(DockingManager.undock(second));

        assertSame(first.getComponent(), port.getDockedComponent());
    }

    @Test
    void testUndockOfLastDockableEmptiesPort() {
        port.dock(first, DockingConstants.CENTER_REGION);

        assertTrue(DockingManager.undock(first));

        assertNull(port.getDockedComponent());
    }

    // Undocks the third dockable, while a listener closes the given one in undockingStarted
    private boolean undockThirdWhileClosing(Dockable closed) {
        port.dock(first, DockingConstants.CENTER_REGION);
        port.dock(second, DockingConstants.EAST_REGION);
        DockingManager.dock(third, second, DockingConstants.SOUTH_REGION);
        DockingListener listener = new DockingListener.Stub() {
            private boolean notified = false;

            @Override
            public void undockingStarted(DockingEvent evt) {
                // closing sends this event too
                if (!notified) {
                    notified = true;
                    DockingManager.close(closed);
                }
            }
        };

        EventManager.addListener(listener);
        try {
            return DockingManager.undock(third);
        } finally {
            EventManager.removeListener(listener);
        }
    }

    @Test
    void testListenerClosesNeighbourBeforeUndocking() {
        assertTrue(undockThirdWhileClosing(second));

        assertFalse(DockingManager.isDocked(third));
        assertSame(first.getComponent(), port.getDockedComponent());
    }

    @Test
    void testListenerClosesDockableBeforeUndocking() {
        assertFalse(undockThirdWhileClosing(third));

        assertFalse(DockingManager.isDocked(third));
        assertTrue(DockingManager.isDocked(second));
    }

    @Test
    void testMoveUndocksByStrategyOfSourcePort() {
        List<Dockable> undocked = new ArrayList<>();
        DockingStrategy strategy = new DefaultDockingStrategy() {
            @Override
            public boolean undock(Dockable dockable) {
                undocked.add(dockable);
                return super.undock(dockable);
            }
        };

        DefaultDockingPort source = new DefaultDockingPort() {
            @Override
            public DockingStrategy getDockingStrategy() {
                return strategy;
            }
        };

        source.dock(first, DockingConstants.CENTER_REGION);
        // the target port has the default strategy, which does not record
        assertTrue(DockingManager.dock(first, port, DockingConstants.CENTER_REGION));
        assertEquals(Collections.singletonList(first), undocked);
        assertSame(first.getComponent(), port.getDockedComponent());
    }

}
