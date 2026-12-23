package org.flexdock.docking.state;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockableFactory;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingPort;
import org.flexdock.docking.defaults.DefaultDockingStrategy;
import org.flexdock.docking.defaults.DockingSplitPane;
import org.flexdock.docking.state.tree.SplitNode;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.EventQueue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// In the same package as DockingPath to pass the root port, which is looked up through the window otherwise.
// The paths built by hand put C at the bottom of a vertical split; DockingPath.create needs split panes with
// a size or a constant percentage to record proportions.
class DockingPathRestoreTest {

    private final Viewport viewport = new Viewport();

    @AfterEach
    void resetSettings() {
        DockingManager.setSingleTabsAllowed(false);
        DefaultDockingStrategy.keepConstantPercentage(false);
        DockingManager.setDockableFactory(null);
    }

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
    void testDockableBelowGroupReturnsBelowGroup() {
        View a = createView("group.A");
        View b = createView("group.B");
        View c = createView("group.C");
        viewport.dock(a);
        a.dock(c, DockingConstants.SOUTH_REGION);
        a.dock(b, DockingConstants.SOUTH_REGION);
        DockingManager.close(c);

        assertTrue(restore(c, false));
        assertSame(c.getComponent(), getBottom());
    }

    @Test
    void testDockableBelowTabsReturnsBelowTabs() {
        View a = createView("tabs.A");
        View b = createView("tabs.B");
        View c = createView("tabs.C");
        viewport.dock(a);
        a.dock(c, DockingConstants.SOUTH_REGION);
        a.dock(b, DockingConstants.CENTER_REGION);
        DockingManager.close(c);

        assertTrue(restore(c, false));
        assertSame(c.getComponent(), getBottom());
    }

    @Test
    void testDockableBelowGroupWithTabsReturnsBelowGroup() {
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
        assertSame(c.getComponent(), getBottom());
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

    @Test
    void testDockableBelowGroupReturnsBelowGroupWithSingleTabs() {
        DockingManager.setSingleTabsAllowed(true);
        View a = createView("singlegroup.A");
        View b = createView("singlegroup.B");
        View c = createView("singlegroup.C");
        viewport.dock(a);
        a.dock(c, DockingConstants.SOUTH_REGION);
        a.dock(b, DockingConstants.SOUTH_REGION);
        // create() is where tabbed is recorded; its NaN proportions do not matter here
        DockingPath path = DockingPath.create(c);
        DockingManager.close(c);

        assertTrue(path.restore(c, viewport));
        assertEquals(1, getTabs(c).getTabCount());
        assertSame(getTabs(c), getBottom());
    }

    @Test
    void testTabReturnsToTabsWithSingleTabs() {
        DockingManager.setSingleTabsAllowed(true);
        View a = createView("singletabs.A");
        View b = createView("singletabs.B");
        View c = createView("singletabs.C");
        viewport.dock(a);
        a.dock(b, DockingConstants.SOUTH_REGION);
        b.dock(c, DockingConstants.CENTER_REGION);
        // create() is where tabbed is recorded; its NaN proportions do not matter here
        DockingPath path = DockingPath.create(c);
        DockingManager.close(c);

        assertTrue(path.restore(c, viewport));
        assertSame(getTabs(b), getTabs(c));
        assertSame(getTabs(c), getBottom());
    }

    // The proportions below are recorded only by split panes with constant percentage, as the port has no size
    private static void dock(View view, View neighbour, String region, float percent) throws Exception {
        neighbour.dock(view, region);
        DockingManager.setSplitProportion((Dockable) view, percent);
        waitForDivider();
    }

    // the divider is moved in a later event
    private static void waitForDivider() throws Exception {
        EventQueue.invokeAndWait(() -> { });
    }

    private static DockingPath close(View view) {
        DockingPath path = DockingPath.create(view);
        DockingManager.close(view);
        return path;
    }

    private void assertSplit(int orientation, float percent, Component topLeft, Component bottomRight) throws Exception {
        waitForDivider();
        DockingSplitPane split = (DockingSplitPane) viewport.getDockedComponent();
        assertEquals(orientation, split.getOrientation());
        assertSame(topLeft, ((DockingPort) split.getLeftComponent()).getDockedComponent());
        assertSame(bottomRight, ((DockingPort) split.getRightComponent()).getDockedComponent());
        assertEquals(percent, split.getPercent(), .001);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableBelowTabsReturnsBelowTabsWithoutOuterSplit(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("innertabs.A" + singleTabs);
        View b = createView("innertabs.B" + singleTabs);
        View c = createView("innertabs.C" + singleTabs);
        View d = createView("innertabs.D" + singleTabs);
        viewport.dock(a);
        dock(b, a, DockingConstants.EAST_REGION, .4f);
        b.dock(d, DockingConstants.CENTER_REGION);
        dock(c, b, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(c);
        DockingManager.close(a);

        assertTrue(path.restore(c, viewport));
        assertSplit(JSplitPane.VERTICAL_SPLIT, .7f, getTabs(b), singleTabs ? getTabs(c) : c);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableRightOfTabsReturnsRightOfTabsWithoutInnerSplit(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("outertabs.A" + singleTabs);
        View b = createView("outertabs.B" + singleTabs);
        View c = createView("outertabs.C" + singleTabs);
        View d = createView("outertabs.D" + singleTabs);
        viewport.dock(a);
        a.dock(d, DockingConstants.CENTER_REGION);
        dock(b, a, DockingConstants.EAST_REGION, .4f);
        dock(c, b, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(c);
        DockingManager.close(b);

        assertTrue(path.restore(c, viewport));
        assertSplit(JSplitPane.HORIZONTAL_SPLIT, .4f, getTabs(a), singleTabs ? getTabs(c) : c);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableKeepsSize(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("size.A" + singleTabs);
        View b = createView("size.B" + singleTabs);
        viewport.dock(a);
        dock(b, a, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(b);

        assertTrue(path.restore(b, viewport));
        assertSplit(JSplitPane.VERTICAL_SPLIT, .7f, singleTabs ? getTabs(a) : a, singleTabs ? getTabs(b) : b);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableReturnsBelowSiblingInsideOtherSplit(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("extended.A" + singleTabs);
        View b = createView("extended.B" + singleTabs);
        View c = createView("extended.C" + singleTabs);
        View d = createView("extended.D" + singleTabs);
        viewport.dock(d);
        dock(a, d, DockingConstants.SOUTH_REGION, .2f);
        dock(b, a, DockingConstants.EAST_REGION, .4f);
        dock(c, b, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(c);
        DockingManager.close(d);

        assertTrue(path.restore(c, viewport));
        waitForDivider();
        DockingSplitPane inner = (DockingSplitPane) SwingUtilities.getAncestorOfClass(JSplitPane.class, c);
        assertSame(inner, SwingUtilities.getAncestorOfClass(JSplitPane.class, b));
        assertEquals(JSplitPane.VERTICAL_SPLIT, inner.getOrientation());
        assertEquals(.7, inner.getPercent(), .001);
    }

    @Test
    void testUnregisteredSiblingIsNotCreatedAgain() {
        View a = createView("unregistered.A");
        View b = createView("unregistered.B");
        View c = createView("unregistered.C");
        viewport.dock(a);
        a.dock(b, DockingConstants.EAST_REGION);
        b.dock(c, DockingConstants.SOUTH_REGION);
        DockingPath path = close(c);
        DockingManager.close(b);
        DockingManager.unregisterDockable((Dockable) b);
        List<String> createdIds = new ArrayList<>();
        DockingManager.setDockableFactory(new DockableFactory.Stub() {
            @Override
            public Dockable getDockable(String dockableId) {
                createdIds.add(dockableId);
                return new View(dockableId, dockableId);
            }
        });

        assertTrue(path.restore(c, viewport));
        assertEquals(Collections.emptyList(), createdIds);
    }

}
