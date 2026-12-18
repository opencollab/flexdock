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

    private View[] createViews(String prefix, String... ids) {
        View[] views = new View[ids.length];
        for (int i = 0; i < ids.length; i++) {
            views[i] = createView(prefix + "." + ids[i]);
        }
        return views;
    }

    // e.g. V70(A H40(B [C D])): A above B, which is left of the tabs C and D, with the percentages of the dividers
    private static String describe(Component comp) {
        if (comp instanceof DockingPort) {
            return describe(((DockingPort) comp).getDockedComponent());
        }
        if (comp instanceof DockingSplitPane) {
            DockingSplitPane split = (DockingSplitPane) comp;
            return (split.getOrientation() == JSplitPane.VERTICAL_SPLIT ? "V" : "H")
                   + Math.round(100 * split.getPercent())
                   + "(" + describe(split.getLeftComponent()) + " " + describe(split.getRightComponent()) + ")";
        }
        if (comp instanceof JTabbedPane) {
            JTabbedPane tabs = (JTabbedPane) comp;
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < tabs.getTabCount(); i++) {
                ids.add(describe(tabs.getComponentAt(i)));
            }
            return ids.size() == 1 ? ids.get(0) : "[" + String.join(" ", ids) + "]";
        }
        String id = ((View) comp).getPersistentId();
        return id.substring(id.lastIndexOf('.') + 1);
    }

    private void assertRestored(String expected, DockingPath path, View view) throws Exception {
        assertTrue(path.restore(view, viewport));
        waitForDivider();
        assertEquals(expected, describe(viewport));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableBelowTabsReturnsBelowTabsWithoutOuterSplit(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("innertabs" + singleTabs + ".A");
        View b = createView("innertabs" + singleTabs + ".B");
        View c = createView("innertabs" + singleTabs + ".C");
        View d = createView("innertabs" + singleTabs + ".D");
        viewport.dock(a);
        dock(b, a, DockingConstants.EAST_REGION, .4f);
        b.dock(d, DockingConstants.CENTER_REGION);
        dock(c, b, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(c);
        DockingManager.close(a);

        assertRestored("V70([B D] C)", path, c);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableRightOfTabsReturnsRightOfTabsWithoutInnerSplit(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("outertabs" + singleTabs + ".A");
        View b = createView("outertabs" + singleTabs + ".B");
        View c = createView("outertabs" + singleTabs + ".C");
        View d = createView("outertabs" + singleTabs + ".D");
        viewport.dock(a);
        a.dock(d, DockingConstants.CENTER_REGION);
        dock(b, a, DockingConstants.EAST_REGION, .4f);
        dock(c, b, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(c);
        DockingManager.close(b);

        assertRestored("H40([A D] C)", path, c);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableKeepsSize(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("size" + singleTabs + ".A");
        View b = createView("size" + singleTabs + ".B");
        viewport.dock(a);
        dock(b, a, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(b);

        assertRestored("V70(A B)", path, b);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableReturnsBelowSiblingInsideOtherSplit(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View a = createView("extended" + singleTabs + ".A");
        View b = createView("extended" + singleTabs + ".B");
        View c = createView("extended" + singleTabs + ".C");
        View d = createView("extended" + singleTabs + ".D");
        viewport.dock(d);
        dock(a, d, DockingConstants.SOUTH_REGION, .2f);
        dock(b, a, DockingConstants.EAST_REGION, .4f);
        dock(c, b, DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(c);
        DockingManager.close(d);

        assertRestored("H40(A V70(B C))", path, c);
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

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableBelowSplitGroupReturnsBelowGroup(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("splitgroup" + singleTabs, "A", "B", "C", "D");
        viewport.dock(v[0]);
        dock(v[2], v[0], DockingConstants.SOUTH_REGION, .7f);
        dock(v[1], v[0], DockingConstants.SOUTH_REGION, .4f);
        dock(v[3], v[1], DockingConstants.EAST_REGION, .6f);
        assertEquals("V70(V40(A H60(B D)) C)", describe(viewport));

        assertRestored("V70(V40(A H60(B D)) C)", close(v[2]), v[2]);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testDockableBelowSplitGroupReturnsBelowGroupWithoutOuterSplit(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("innergroup" + singleTabs, "X", "A", "B", "C");
        viewport.dock(v[0]);
        dock(v[1], v[0], DockingConstants.EAST_REGION, .3f);
        dock(v[3], v[1], DockingConstants.SOUTH_REGION, .7f);
        dock(v[2], v[1], DockingConstants.SOUTH_REGION, .4f);
        assertEquals("H30(X V70(V40(A B) C))", describe(viewport));
        DockingPath path = close(v[3]);
        DockingManager.close(v[0]);

        assertRestored("V70(V40(A B) C)", path, v[3]);
    }

    // the split of the group must not be taken for the closed outer one
    @ParameterizedTest
    @ValueSource(strings = {DockingConstants.EAST_REGION, DockingConstants.WEST_REGION})
    void testClosedOuterSplitIsParallelToGroup(String region) throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("parallelouter" + region, "X", "A", "B", "C");
        viewport.dock(v[0]);
        dock(v[1], v[0], region, .3f);
        dock(v[3], v[1], DockingConstants.SOUTH_REGION, .7f);
        dock(v[2], v[1], DockingConstants.EAST_REGION, .4f);
        DockingPath path = close(v[3]);
        DockingManager.close(v[0]);

        assertRestored("V70(H40(A B) C)", path, v[3]);
    }

    @Test
    void testClosedMiddleSplitIsParallelToGroup() throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("parallelmiddle", "X", "A", "B", "C", "D");
        viewport.dock(v[0]);
        dock(v[1], v[0], DockingConstants.SOUTH_REGION, .3f);
        dock(v[4], v[1], DockingConstants.EAST_REGION, .6f);
        dock(v[3], v[1], DockingConstants.SOUTH_REGION, .7f);
        dock(v[2], v[1], DockingConstants.EAST_REGION, .4f);
        DockingPath path = close(v[3]);
        DockingManager.close(v[4]);

        assertRestored("V30(X V70(H40(A B) C))", path, v[3]);
    }

    @ParameterizedTest
    @ValueSource(strings = {DockingConstants.EAST_REGION, DockingConstants.SOUTH_REGION})
    void testDockableRightOfSplitGroupReturnsRightOfGroupWithoutInnerSplit(String region) throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("outergroup" + region, "A", "B", "C", "D");
        viewport.dock(v[0]);
        dock(v[3], v[0], DockingConstants.EAST_REGION, .6f);
        dock(v[1], v[0], region, .4f);
        dock(v[2], v[3], DockingConstants.SOUTH_REGION, .7f);
        String group = describe(viewport).replaceFirst("^H60\\((.*) V70\\(D C\\)\\)$", "$1");
        DockingPath path = close(v[2]);
        DockingManager.close(v[3]);
        assertEquals(group, describe(viewport));

        assertRestored("H60(" + group + " C)", path, v[2]);
    }

    @Test
    void testDockableReturnsToItsSideWhenRecordedTabIsClosed() throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("partgroup", "A", "B", "C", "D");
        viewport.dock(v[0]);
        dock(v[3], v[0], DockingConstants.EAST_REGION, .6f);
        v[0].dock(v[1], DockingConstants.CENTER_REGION);
        dock(v[2], v[3], DockingConstants.SOUTH_REGION, .7f);
        DockingPath path = close(v[2]);
        // the selected tab is the one recorded
        DockingManager.close(v[1]);

        assertRestored("H60(A V70(D C))", path, v[2]);
    }

    @Test
    void testOutermostMissingSplitIsUsedWithoutKnownSiblings() throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("unknown", "A", "B", "C", "D", "X");
        viewport.dock(v[4]);
        dock(v[2], v[4], DockingConstants.EAST_REGION, .3f);
        dock(v[1], v[2], DockingConstants.SOUTH_REGION, .6f);
        dock(v[0], v[2], DockingConstants.EAST_REGION, .7f);
        dock(v[3], v[1], DockingConstants.EAST_REGION, .4f);
        DockingPath path = close(v[2]);
        DockingManager.close(v[0]);
        DockingManager.close(v[1]);

        assertRestored("H30(X V60(C D))", path, v[2]);
    }

    @Test
    void testTabReturnsToTabsWithoutOuterSplit() throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("tabouter", "X", "A", "C", "D");
        viewport.dock(v[0]);
        dock(v[1], v[0], DockingConstants.EAST_REGION, .3f);
        dock(v[3], v[1], DockingConstants.SOUTH_REGION, .7f);
        v[3].dock(v[2], DockingConstants.CENTER_REGION);
        DockingPath path = close(v[2]);
        DockingManager.close(v[0]);

        assertRestored("V70(A [D C])", path, v[2]);
    }

    @Test
    void testTabOfClosedGroupReturnsBelowSplitGroup() throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("tabclosed", "A", "B", "C", "D");
        viewport.dock(v[0]);
        dock(v[2], v[0], DockingConstants.SOUTH_REGION, .6f);
        v[2].dock(v[3], DockingConstants.CENTER_REGION);
        dock(v[1], v[0], DockingConstants.EAST_REGION, .4f);
        DockingPath path = close(v[2]);
        DockingManager.close(v[3]);

        assertRestored("V60(H40(A B) C)", path, v[2]);
    }

    @Test
    void testDockableInTopHalfReturnsToTopHalf() throws Exception {
        DefaultDockingStrategy.keepConstantPercentage(true);
        View[] v = createViews("top", "A", "C", "D");
        viewport.dock(v[1]);
        dock(v[2], v[1], DockingConstants.SOUTH_REGION, .6f);
        dock(v[0], v[1], DockingConstants.EAST_REGION, .4f);

        assertRestored("V60(H40(C A) D)", close(v[1]), v[1]);
    }

    @Test
    void testTabReturnsBesideDockableWhereTabsAreNotAllowed() {
        Viewport port = new Viewport() {
            @Override
            public boolean isDockingAllowed(Component comp, String region) {
                return !CENTER_REGION.equals(region) || getDockedComponent() == null;
            }
        };
        View[] v = createViews("notabs", "A", "C");
        port.dock(v[0]);
        DockingPath path = new DockingPath();
        path.getNodes().add(new SplitNode(JSplitPane.VERTICAL_SPLIT, DockingConstants.BOTTOM, .3f, null));
        path.setTabbed(true);

        assertTrue(path.restore(v[1], port));
        JSplitPane split = (JSplitPane) port.getDockedComponent();
        assertSame(v[1].getComponent(), ((DockingPort) split.getBottomComponent()).getDockedComponent());
    }

}
