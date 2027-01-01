package org.flexdock.test.docking;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingPort;
import org.flexdock.docking.defaults.DefaultDockingPort;
import org.flexdock.docking.event.DockingEvent;
import org.flexdock.docking.event.DockingListener;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MaximizedDockingTest {

    private final DefaultDockingPort root = new DefaultDockingPort();
    private final Dockable a = createDockable("A");
    private final Dockable b = createDockable("B");
    private final Dockable c = createDockable("C");
    private final Dockable d = createDockable("D");

    private static Dockable createDockable(String name) {
        JPanel panel = new JPanel();
        panel.setName(name);
        return DockingManager.registerDockable(panel, name);
    }

    private static String describe(Component component) {
        if (component instanceof DockingPort) {
            return describe(((DockingPort) component).getDockedComponent());
        }
        if (component instanceof JSplitPane) {
            JSplitPane split = (JSplitPane) component;
            return "(" + describe(split.getLeftComponent()) + " " + describe(split.getRightComponent()) + ")";
        }
        if (component instanceof JTabbedPane) {
            List<String> tabs = new ArrayList<>();
            for (int i = 0; i < ((JTabbedPane) component).getTabCount(); i++) {
                tabs.add(((JTabbedPane) component).getComponentAt(i).getName());
            }
            return tabs.toString();
        }
        return component == null ? "-" : component.getName();
    }

    private void dockInNestedSplit() {
        root.dock(b, DockingConstants.CENTER_REGION);
        root.dock(a, DockingConstants.EAST_REGION);
        DockingManager.dock(d, a, DockingConstants.SOUTH_REGION);
        assertEquals("(B (A D))", describe(root));
    }

    private void checkClosing(Dockable hidden, String before, String after) {
        assertEquals(before, describe(root));
        DockingManager.toggleMaximized(a);
        DockingManager.close(hidden);
        assertFalse(DockingManager.isDocked(hidden));
        assertTrue(DockingManager.isMaximized(a));
        assertEquals("A", describe(root));

        DockingManager.toggleMaximized(a);
        assertEquals(after, describe(root));
    }

    @Test
    void testNoOtherDockables() {
        root.dock(a, DockingConstants.CENTER_REGION);
        DockingManager.toggleMaximized(a);
        DockingManager.toggleMaximized(a);
        assertEquals("A", describe(root));
        assertFalse(DockingManager.isMaximized(a));
    }

    // A dockable hidden by the maximized one is closed

    @Test
    void testOnlyNeighbour() {
        root.dock(a, DockingConstants.CENTER_REGION);
        root.dock(d, DockingConstants.EAST_REGION);
        checkClosing(d, "(A D)", "A");
    }

    @Test
    void testNeighbourInNestedSplit() {
        dockInNestedSplit();
        checkClosing(d, "(B (A D))", "(B A)");
    }

    @Test
    void testOnlyOtherTab() {
        root.dock(b, DockingConstants.CENTER_REGION);
        root.dock(d, DockingConstants.EAST_REGION);
        DockingManager.dock(a, d, DockingConstants.CENTER_REGION);
        checkClosing(d, "(B [D, A])", "(B A)");
    }

    @Test
    void testOneOfOtherTabs() {
        root.dock(b, DockingConstants.CENTER_REGION);
        root.dock(c, DockingConstants.EAST_REGION);
        DockingManager.dock(d, c, DockingConstants.CENTER_REGION);
        DockingManager.dock(a, c, DockingConstants.CENTER_REGION);
        checkClosing(d, "(B [C, D, A])", "(B [C, A])");
    }

    @Test
    void testTabOfRootPort() {
        root.dock(d, DockingConstants.CENTER_REGION);
        root.dock(a, DockingConstants.CENTER_REGION);
        checkClosing(d, "[D, A]", "A");
    }

    @Test
    void testOtherPortWithMaximizedDockable() {
        DefaultDockingPort otherRoot = new DefaultDockingPort();
        otherRoot.dock(b, DockingConstants.CENTER_REGION);
        otherRoot.dock(c, DockingConstants.EAST_REGION);
        DockingManager.toggleMaximized(b);

        root.dock(a, DockingConstants.CENTER_REGION);
        root.dock(d, DockingConstants.EAST_REGION);
        checkClosing(d, "(A D)", "A");

        assertEquals("B", describe(otherRoot));
        DockingManager.toggleMaximized(b);
        assertEquals("(B C)", describe(otherRoot));
    }

    // A listener changes the layout while a hidden dockable is closed

    private void closeHiddenDockable(Runnable reaction) {
        dockInNestedSplit();
        d.addDockingListener(new DockingListener.Stub() {
            @Override
            public void undockingComplete(DockingEvent evt) {
                reaction.run();
            }
        });
        DockingManager.toggleMaximized(a);
        DockingManager.close(d);
    }

    @Test
    void testListenerClosesMaximized() {
        closeHiddenDockable(() -> DockingManager.close(a));
        assertFalse(DockingManager.isDocked(a));
        assertEquals("B", describe(root));
    }

    @Test
    void testListenerMovesMaximized() {
        DefaultDockingPort otherRoot = new DefaultDockingPort();
        closeHiddenDockable(() -> DockingManager.dock(a, otherRoot, DockingConstants.CENTER_REGION));
        assertEquals("B", describe(root));
        assertEquals("A", describe(otherRoot));
        assertFalse(DockingManager.isMaximized(a));
    }

    @Test
    void testListenerMaximizesAgain() {
        closeHiddenDockable(() -> DockingManager.toggleMaximized(a));
        assertTrue(DockingManager.isMaximized(a));
        DockingManager.toggleMaximized(a);
        assertEquals("(B A)", describe(root));
    }

    @Test
    void testListenerMaximizesOther() {
        closeHiddenDockable(() -> DockingManager.toggleMaximized(b));
        assertTrue(DockingManager.isMaximized(b));
        DockingManager.toggleMaximized(b);
        assertEquals("(B A)", describe(root));
    }

    // A dockable hidden by the maximized one is docked in another port

    @Test
    void testMoveToOtherPort() {
        DefaultDockingPort otherRoot = new DefaultDockingPort();
        dockInNestedSplit();
        DockingManager.toggleMaximized(a);
        assertTrue(DockingManager.dock(d, otherRoot, DockingConstants.CENTER_REGION));
        assertEquals("D", describe(otherRoot));
        assertTrue(DockingManager.isMaximized(a));

        DockingManager.toggleMaximized(a);
        assertEquals("(B A)", describe(root));
    }

    // The maximized dockable itself is removed

    @Test
    void testCloseMaximized() {
        dockInNestedSplit();
        DockingManager.toggleMaximized(a);
        DockingManager.close(a);
        assertFalse(DockingManager.isDocked(a));
        assertEquals("(B D)", describe(root));
    }

    @Test
    void testUndockMaximized() {
        dockInNestedSplit();
        DockingManager.toggleMaximized(a);
        assertTrue(DockingManager.undock(a));
        assertEquals("(B D)", describe(root));
    }

    @Test
    void testMoveMaximizedToOtherPort() {
        DefaultDockingPort otherRoot = new DefaultDockingPort();
        dockInNestedSplit();
        DockingManager.toggleMaximized(a);
        assertTrue(DockingManager.dock(a, otherRoot, DockingConstants.CENTER_REGION));
        assertEquals("(B D)", describe(root));
        assertEquals("A", describe(otherRoot));
        assertFalse(DockingManager.isMaximized(a));
    }

}
