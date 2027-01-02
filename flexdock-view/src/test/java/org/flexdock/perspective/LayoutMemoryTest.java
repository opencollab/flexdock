package org.flexdock.perspective;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingPort;
import org.flexdock.docking.defaults.DefaultDockingStrategy;
import org.flexdock.docking.defaults.DockingSplitPane;
import org.flexdock.docking.state.DockingPath;
import org.flexdock.docking.state.PersistenceException;
import org.flexdock.docking.state.tree.DockableNode;
import org.flexdock.docking.state.tree.SplitNode;
import org.flexdock.perspective.persist.PerspectiveModel;
import org.flexdock.perspective.persist.xml.XMLPersister;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import java.awt.Component;
import java.awt.EventQueue;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

// In the same package as LayoutMemory to pass the root port, which is looked up through the window otherwise
class LayoutMemoryTest {

    private static final String LAYOUT = "H0.75(V0.80(E [O J K]) V0.70(V0.40(P T) W))";

    private final Viewport root = new Viewport();
    private final View e = new View("memory.E", "E");
    private final View o = new View("memory.O", "O");
    private final View j = new View("memory.J", "J");
    private final View k = new View("memory.K", "K");
    private final View p = new View("memory.P", "P");
    private final View t = new View("memory.T", "T");
    private final View w = new View("memory.W", "W");
    private Layout layout = new Layout();

    private interface Body {
        void run();
    }

    // FlexDock defers divider updates made on other threads
    private void runOnEdt(Body body) throws Exception {
        try {
            EventQueue.invokeAndWait(() -> {
                dockAll();
                body.run();
            });
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Error) {
                throw (Error) e.getCause();
            }
            throw e;
        }
    }

    // An editor with tabs below it, and a column of three on the right
    private void dockAll() {
        DefaultDockingStrategy.keepConstantPercentage(true);
        root.dock((Dockable) e);
        dock(w, e, DockingConstants.EAST_REGION, .75f);
        dock(p, w, DockingConstants.NORTH_REGION, .7f);
        dock(t, p, DockingConstants.SOUTH_REGION, .4f);
        dock(o, e, DockingConstants.SOUTH_REGION, .8f);
        o.dock((Dockable) j, DockingConstants.CENTER_REGION);
        o.dock((Dockable) k, DockingConstants.CENTER_REGION);
        assertEquals(LAYOUT, describe(root));
    }

    @AfterEach
    void resetStrategy() {
        DockingManager.setSingleTabsAllowed(false);
        DefaultDockingStrategy.keepConstantPercentage(false);
    }

    private static void dock(View view, View parent, String region, float proportion) {
        DockingManager.dock((Dockable) view, (Dockable) parent, region);
        DockingManager.setSplitProportion((Dockable) view, proportion);
    }

    private void close(View view) {
        LayoutMemory.update(layout, view, root);
        DockingManager.close(view);
    }

    private void open(View view) {
        assertTrue(restore(view));
    }

    private boolean restore(View view) {
        return LayoutMemory.restore(view, layout.getDockingState(view), root);
    }

    private static String describe(Component component) {
        if (component instanceof DockingPort) {
            return describe(((DockingPort) component).getDockedComponent());
        }
        if (component instanceof DockingSplitPane) {
            DockingSplitPane split = (DockingSplitPane) component;
            return (split.getOrientation() == JSplitPane.VERTICAL_SPLIT ? "V" : "H")
                   + String.format(Locale.ENGLISH, "%.2f", split.getPercent())
                   + "(" + describe(split.getLeftComponent()) + " " + describe(split.getRightComponent()) + ")";
        }
        if (component instanceof JTabbedPane) {
            List<String> tabs = new ArrayList<>();
            for (int i = 0; i < ((JTabbedPane) component).getTabCount(); i++) {
                tabs.add(describe(((JTabbedPane) component).getComponentAt(i)));
            }
            // with single tabs allowed, a dockable alone in its port has a tab pane too
            return tabs.size() == 1 ? tabs.get(0) : "[" + String.join(" ", tabs) + "]";
        }
        return ((View) component).getPersistentId().replace("memory.", "");
    }

    private static List<List<View>> getOrders(List<View> views) {
        if (views.isEmpty()) {
            return Collections.singletonList(Collections.emptyList());
        }
        List<List<View>> result = new ArrayList<>();
        for (View view : views) {
            List<View> others = new ArrayList<>(views);
            others.remove(view);
            for (List<View> order : getOrders(others)) {
                List<View> extended = new ArrayList<>(order);
                extended.add(0, view);
                result.add(extended);
            }
        }
        return result;
    }

    private void checkAllOrders(View... views) {
        for (List<View> closing : getOrders(Arrays.asList(views))) {
            for (List<View> opening : getOrders(Arrays.asList(views))) {
                closing.forEach(this::close);
                opening.forEach(this::open);
                assertEquals(LAYOUT, describe(root), "closed " + closing + ", opened " + opening);
            }
        }
    }

    // Where a dockable returns

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testSplitDockablesReturnInAnyOrder(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        runOnEdt(() -> {
            checkAllOrders(p, t);
            checkAllOrders(p, w);
            checkAllOrders(t, w);
            checkAllOrders(p, t, w);
            checkAllOrders(e, p, t, w);
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testClosedTabsReturnToTheirGroup(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        runOnEdt(() -> {
            for (View view : Arrays.asList(o, j, k, e, p, t)) {
                close(view);
            }
            assertEquals("W", describe(root));

            for (View view : Arrays.asList(e, o, t, j, p, k)) {
                open(view);
            }
            assertEquals(LAYOUT, describe(root));
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testTabsReturnToTheirPositionInAnyOrder(boolean singleTabs) throws Exception {
        DockingManager.setSingleTabsAllowed(singleTabs);
        runOnEdt(() -> checkAllOrders(o, j, k));
    }

    @Test
    void testMovedTabKeepsTitleAndIcon() throws Exception {
        runOnEdt(() -> {
            Icon icon = new ImageIcon();
            o.getDockingProperties().setTabIcon(icon);
            close(o);
            open(o);

            JTabbedPane tabs = (JTabbedPane) o.getParent();
            assertSame(o, tabs.getSelectedComponent());
            assertEquals("O", tabs.getTitleAt(0));
            assertSame(icon, tabs.getIconAt(0));
        });
    }

    // Tabs are not kept as child components in the order shown, once one of them has been inserted
    @Test
    void testPathListsTabsInTheOrderShown() throws Exception {
        runOnEdt(() -> {
            DockingManager.toggleMaximized((Dockable) o);
            DockingManager.toggleMaximized((Dockable) o);
            close(k);
            assertEquals(Arrays.asList("memory.O", "memory.J", "memory.K"),
                         layout.getDockingState(k).getPath().getTabIds());
        });
    }

    @Test
    void testDockableFollowsMovedNeighbour() throws Exception {
        runOnEdt(() -> {
            close(p);
            close(t);
            dock(t, e, DockingConstants.WEST_REGION, .3f);
            open(p);
            assertEquals("H0.75(V0.80(H0.30(V0.40(P T) E) [O J K]) W)", describe(root));
        });
    }

    @Test
    void testNeighbourMovedAwayFromOthersIsNotFollowed() throws Exception {
        runOnEdt(() -> {
            close(w);
            dock(t, e, DockingConstants.WEST_REGION, .3f);
            open(w);
            assertEquals("H0.75(V0.80(H0.30(T E) [O J K]) V0.70(P W))", describe(root));
        });
    }

    @Test
    void testNeighbourMovedIntoOtherTabsIsNotFollowed() throws Exception {
        runOnEdt(() -> {
            close(p);
            close(t);
            o.dock((Dockable) t, DockingConstants.CENTER_REGION);
            open(p);
            assertEquals("H0.75(V0.80(E [O J K T]) V0.70(P W))", describe(root));
        });
    }

    @Test
    void testMovedNeighboursAreUsedIfThereAreNoOthers() throws Exception {
        runOnEdt(() -> {
            for (View view : Arrays.asList(p, e, o, j, k, t)) {
                close(view);
            }
            w.dock((Dockable) t, DockingConstants.CENTER_REGION);
            open(p);
            assertEquals("V0.40(P [W T])", describe(root));
        });
    }

    @Test
    void testUnknownPlaceIsLeftToOtherHandlers() throws Exception {
        runOnEdt(() -> {
            View neverDocked = new View("memory.N", "N");
            DockingManager.registerDockable((Dockable) neverDocked);
            layout.getDockingState(neverDocked, true);
            assertFalse(restore(neverDocked));

            // as in a layout file of an older version
            layout.getDockingState(p, true).setPath(DockingPath.create(p));
            DockingManager.close(p);
            assertFalse(restore(p));

            // neither of them is a neighbour
            close(t);
            assertEquals(Arrays.asList("E J K O", "W"), getNeighbours(t));
            assertFalse(LayoutMemory.restore(t, layout.getDockingState(t), null));
        });
    }

    @Test
    void testDockableInNestedPortIsNotRecorded() throws Exception {
        runOnEdt(() -> {
            close(p);
            Viewport nested = new Viewport();
            w.getContentPane().add(nested);
            View n = new View("memory.N", "N");
            nested.dock((Dockable) n);

            close(n);
            assertNull(layout.getDockingState(n));
            open(p);
            assertEquals(LAYOUT, describe(root));
        });
    }

    // What is recorded

    private List<String> getNeighbours(View view) {
        List<String> result = new ArrayList<>();
        for (SplitNode split : layout.getDockingState(view).getPath().getNodes()) {
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < split.getChildCount(); i++) {
                ids.add(((DockableNode) split.getChildAt(i)).getDockableId().replace("memory.", ""));
            }
            Collections.sort(ids);
            result.add(String.join(" ", ids));
        }
        return result;
    }

    @Test
    void testPathListsDockedAndClosedNeighbours() throws Exception {
        runOnEdt(() -> {
            close(p);
            close(t);
            assertEquals(Arrays.asList("E J K O", "W", "P"), getNeighbours(t));
            List<SplitNode> splits = layout.getDockingState(t).getPath().getNodes();
            assertNull(splits.get(0).getSiblingId());
            assertEquals("memory.P", splits.get(2).getSiblingId());

            close(j);
            close(k);
            assertEquals(Arrays.asList("memory.O", "memory.J", "memory.K"),
                         layout.getDockingState(j).getPath().getTabIds());
        });
    }

    @Test
    void testUnregisteredDockableIsForgotten() throws Exception {
        runOnEdt(() -> {
            close(p);
            close(t);
            DockingManager.unregisterDockable((Dockable) p);
            close(w);
            assertEquals(Arrays.asList("E J K O", "W"), getNeighbours(t));
        });
    }

    @Test
    void testDividerMovedWhileDockableIsClosed() throws Exception {
        runOnEdt(() -> {
            close(p);
            DockingSplitPane split = (DockingSplitPane) root.getDockedComponent();
            split.setDividerLocation(.6);
            close(t);
            close(w);
            for (View view : Arrays.asList(p, t, w)) {
                open(view);
            }
            assertEquals("H0.60(V0.80(E [O J K]) V0.70(V0.40(P T) W))", describe(root));
        });
    }

    @Test
    void testUnknownDividerPositionIsNotRestored() throws Exception {
        runOnEdt(() -> {
            for (float percentage : new float[] {0f, 1f}) {
                close(p);
                layout.getDockingState(p).getPath().getLastNode().setPercentage(percentage);
                open(p);
                assertEquals(LAYOUT.replace("V0.40", "V0.50"), describe(root));
            }
        });
    }

    @Test
    void testPlacesAreKeptInLayoutFile() throws Exception {
        runOnEdt(() -> {
            Perspective perspective = new Perspective("memory", "memory");
            layout = perspective.getLayout();
            for (View view : Arrays.asList(p, t, k, j)) {
                close(view);
            }
            ((DockingSplitPane) root.getDockedComponent()).setDividerLocation(.6);
            perspective.cacheLayoutState(root);

            layout = saveAndLoad(perspective).getLayout();
            for (View view : Arrays.asList(t, k, p, j)) {
                open(view);
            }
            assertEquals("H0.60(V0.80(E [O J K]) V0.70(V0.40(P T) W))", describe(root));
        });
    }

    @Test
    void testStoringWhileMaximizedKeepsPlaces() throws Exception {
        runOnEdt(() -> {
            Perspective perspective = new Perspective("memory", "memory");
            layout = perspective.getLayout();
            close(p);
            DockingManager.toggleMaximized((Dockable) e);
            perspective.cacheLayoutState(root);
            DockingManager.toggleMaximized((Dockable) e);
            open(p);
            assertEquals(LAYOUT, describe(root));
        });
    }

    private static Perspective saveAndLoad(Perspective perspective) {
        PerspectiveModel model = new PerspectiveModel("memory", "memory", new Perspective[] {perspective});
        XMLPersister persister = XMLPersister.newDefaultInstance();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            persister.store(output, model);
            return persister.load(new ByteArrayInputStream(output.toByteArray())).getPerspectives()[0];
        } catch (IOException | PersistenceException e) {
            throw new AssertionError(e);
        }
    }

}
