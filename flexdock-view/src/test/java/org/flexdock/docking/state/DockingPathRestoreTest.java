package org.flexdock.docking.state;

import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingPort;
import org.flexdock.docking.state.tree.SplitNode;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.Test;

import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import java.awt.Component;

import static org.junit.jupiter.api.Assertions.*;

// In the same package as DockingPath to pass the root port, which is looked up through the window otherwise.
// Each test restores C, which was at the bottom of a vertical split, after closing it; the path is built by
// hand, as DockingPath.create needs sized split panes to record proportions.
class DockingPathRestoreTest {

    private final Viewport viewport = new Viewport();

    private View createView(String id) {
        return new View(getClass().getSimpleName() + "." + id, id);
    }

    private boolean restore(View view, boolean tabbed) {
        DockingPath path = new DockingPath();
        path.getNodes().add(new SplitNode(JSplitPane.VERTICAL_SPLIT, DockingConstants.BOTTOM, .3f, null));
        path.setTabbed(tabbed);
        return path.restore(view, viewport);
    }

    private Component getBottom() {
        JSplitPane split = (JSplitPane) viewport.getDockedComponent();
        assertEquals(JSplitPane.VERTICAL_SPLIT, split.getOrientation());
        return ((DockingPort) split.getBottomComponent()).getDockedComponent();
    }

    private static JTabbedPane getTabs(View view) {
        return (JTabbedPane) view.getComponent().getParent();
    }

    @Test
    void testDockableBelowGroupReturnsAsTab() {
        View a = createView("group.A");
        View b = createView("group.B");
        View c = createView("group.C");
        viewport.dock(a);
        a.dock(c, DockingConstants.SOUTH_REGION);
        a.dock(b, DockingConstants.SOUTH_REGION);
        DockingManager.close(c);

        assertTrue(restore(c, false));
        assertSame(getTabs(b), getTabs(c));
        assertSame(getTabs(c), getBottom());
    }

    @Test
    void testDockableBelowTabsReturnsAsTab() {
        View a = createView("tabs.A");
        View b = createView("tabs.B");
        View c = createView("tabs.C");
        viewport.dock(a);
        a.dock(c, DockingConstants.SOUTH_REGION);
        a.dock(b, DockingConstants.CENTER_REGION);
        DockingManager.close(c);

        assertTrue(restore(c, false));
        assertSame(getTabs(b), getTabs(c));
        assertSame(getTabs(c), viewport.getDockedComponent());
    }

    @Test
    void testDockableBelowGroupWithTabsReturnsAsTab() {
        View a = createView("grouptabs.A");
        View b = createView("grouptabs.B");
        View c = createView("grouptabs.C");
        View d = createView("grouptabs.D");
        viewport.dock(a);
        a.dock(c, DockingConstants.SOUTH_REGION);
        a.dock(b, DockingConstants.SOUTH_REGION);
        b.dock(d, DockingConstants.CENTER_REGION);
        DockingManager.close(c);

        assertTrue(restore(c, false));
        assertSame(getTabs(b), getTabs(c));
        assertSame(getTabs(c), getBottom());
    }

    @Test
    void testTabReturnsToTabsAfterSplitClosed() {
        View a = createView("tabsplit.A");
        View b = createView("tabsplit.B");
        View c = createView("tabsplit.C");
        View d = createView("tabsplit.D");
        viewport.dock(a);
        a.dock(b, DockingConstants.SOUTH_REGION);
        b.dock(c, DockingConstants.CENTER_REGION);
        b.dock(d, DockingConstants.CENTER_REGION);
        DockingManager.close(c);
        DockingManager.close(a);

        assertTrue(restore(c, true));
        assertSame(getTabs(b), getTabs(c));
        assertSame(getTabs(c), viewport.getDockedComponent());
    }

    @Test
    void testTabReturnsNextToRemainingDockable() {
        View a = createView("tabsingle.A");
        View b = createView("tabsingle.B");
        View c = createView("tabsingle.C");
        viewport.dock(a);
        a.dock(b, DockingConstants.SOUTH_REGION);
        b.dock(c, DockingConstants.CENTER_REGION);
        DockingManager.close(c);

        assertTrue(restore(c, true));
        assertSame(getTabs(b), getTabs(c));
        assertSame(getTabs(c), getBottom());
    }

    @Test
    void testTabReturnsToRemainingTabs() {
        View a = createView("tabmany.A");
        View b = createView("tabmany.B");
        View c = createView("tabmany.C");
        View d = createView("tabmany.D");
        viewport.dock(a);
        a.dock(b, DockingConstants.SOUTH_REGION);
        b.dock(c, DockingConstants.CENTER_REGION);
        b.dock(d, DockingConstants.CENTER_REGION);
        DockingManager.close(c);

        assertTrue(restore(c, true));
        assertSame(getTabs(b), getTabs(c));
        assertSame(getTabs(c), getBottom());
    }

}
