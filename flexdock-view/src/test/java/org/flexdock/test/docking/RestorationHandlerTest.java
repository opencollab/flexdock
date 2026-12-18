package org.flexdock.test.docking;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingPort;
import org.flexdock.docking.state.DockingState;
import org.flexdock.perspective.PerspectiveManager;
import org.flexdock.perspective.restore.handlers.AlreadyRestoredHandler;
import org.flexdock.perspective.restore.handlers.DockPathHandler;
import org.flexdock.perspective.restore.handlers.PointHandler;
import org.flexdock.perspective.restore.handlers.RelativeHandler;
import org.flexdock.util.DockingUtility;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;

// DockingManager.display needs a window, so the handlers it chains (see RestorationManager) are
// tested one by one instead
class RestorationHandlerTest {

    private static DockingState createState(String dockableId, String parentId, String region, float ratio) {
        DockingState state = new DockingState(dockableId);
        state.setRelativeParentId(parentId);
        state.setRegion(region);
        state.setSplitRatio(ratio);

        return state;
    }

    private static boolean isDocked(Dockable dockable) {
        return DockingManager.isDocked(dockable);
    }

    @Test
    void testRelativeHandlerRedocksClosedDockableNextToParent() {
        Viewport viewport = new Viewport();
        View parent = new View("restore.parent", null, null);
        View child = new View("restore.child", "Child");
        viewport.dock(parent);
        parent.dock(child, DockingConstants.WEST_REGION, .3f);
        PerspectiveManager.getInstance().getDockingState(parent, true);
        DockingManager.close(child);
        assertFalse(isDocked(child));

        boolean restored = new RelativeHandler().restore(child,
                createState("restore.child", "restore.parent", DockingConstants.WEST_REGION, .3f), new HashMap<>());

        assertTrue(restored);
        assertTrue(isDocked(child));
        assertSame(child.getComponent(), viewport.getComponent(DockingConstants.WEST_REGION));
        assertSame(parent.getComponent(), viewport.getComponent(DockingConstants.EAST_REGION));
    }

    @Test
    void testRelativeHandlerDeclinesWithoutParent() {
        View child = new View("restore.orphan", "Orphan");

        assertFalse(new RelativeHandler().restore(child,
                    createState("restore.orphan", null, DockingConstants.WEST_REGION, .3f), new HashMap<>()));

        assertFalse(new RelativeHandler().restore(child, null, new HashMap<>()));
        assertFalse(isDocked(child));
    }

    @Test
    void testRelativeHandlerDeclinesWhenParentIsNotDocked() {
        // Registered, so the state resolves its parent, but never docked
        new View("restore.closed.parent", "Parent");
        View child = new View("restore.closed.child", "Child");

        assertFalse(new RelativeHandler().restore(child,
                    createState("restore.closed.child", "restore.closed.parent", DockingConstants.WEST_REGION, .3f),
                    new HashMap<>()));

        assertFalse(isDocked(child));
    }

    @Test
    void testRelativeHandlerTakesPlaceOfClosedParent() {
        // A, B and C were stacked; B closed next to C, then C next to A; then D docked right of A
        Viewport viewport = new Viewport();
        View a = new View("restore.chain.a", null, null);
        View b = new View("restore.chain.b", "B");
        new View("restore.chain.c", "C");
        View d = new View("restore.chain.d", "D");
        viewport.dock(a);
        a.dock(d, DockingConstants.EAST_REGION, .5f);
        PerspectiveManager.getInstance().getDockingState(a, true);
        DockingState stateC = PerspectiveManager.getInstance().getDockingState("restore.chain.c", true);
        stateC.setRelativeParentId("restore.chain.a");
        stateC.setRegion(DockingConstants.SOUTH_REGION);
        stateC.setSplitRatio(.7f);

        assertTrue(new RelativeHandler().restore(b,
                   createState("restore.chain.b", "restore.chain.c", DockingConstants.NORTH_REGION, .5f),
                   new HashMap<>()));

        assertSame(d.getComponent(), viewport.getComponent(DockingConstants.EAST_REGION));
        DockingPort column = DockingUtility.getParentDockingPort(viewport.getComponent(DockingConstants.WEST_REGION));
        assertSame(a.getComponent(), column.getComponent(DockingConstants.NORTH_REGION));
        assertSame(b.getComponent(), column.getComponent(DockingConstants.SOUTH_REGION));
    }

    @Test
    void testRelativeHandlerDeclinesWhenParentIsMinimized() {
        Viewport viewport = new Viewport();
        View a = new View("restore.minimized.a", null, null);
        View b = new View("restore.minimized.b", "B");
        new View("restore.minimized.c", "C");
        viewport.dock(a);
        DockingState stateC = PerspectiveManager.getInstance().getDockingState("restore.minimized.c", true);
        stateC.setRelativeParentId("restore.minimized.a");
        // all that is needed to dock B in place of C, if C was not minimized
        PerspectiveManager.getInstance().getDockingState(a, true);
        stateC.setRegion(DockingConstants.SOUTH_REGION);
        stateC.setSplitRatio(.7f);
        stateC.setMinimizedConstraint(DockingConstants.BOTTOM);

        assertFalse(new RelativeHandler().restore(b,
                    createState("restore.minimized.b", "restore.minimized.c", DockingConstants.NORTH_REGION, .5f),
                    new HashMap<>()));

        assertFalse(isDocked(b));
    }

    @Test
    void testRelativeHandlerDeclinesWhenClosedParentsReferToEachOther() {
        View b = new View("restore.cycle.b", "B");
        new View("restore.cycle.c", "C");
        new View("restore.cycle.d", "D");
        DockingState stateC = PerspectiveManager.getInstance().getDockingState("restore.cycle.c", true);
        stateC.setRelativeParentId("restore.cycle.d");
        DockingState stateD = PerspectiveManager.getInstance().getDockingState("restore.cycle.d", true);
        stateD.setRelativeParentId("restore.cycle.c");

        assertFalse(new RelativeHandler().restore(b,
                    createState("restore.cycle.b", "restore.cycle.c", DockingConstants.NORTH_REGION, .5f),
                    new HashMap<>()));

        assertFalse(isDocked(b));
    }

    @Test
    void testRelativeHandlerDeclinesWhenParentIsFloating() {
        Viewport viewport = new Viewport();
        View parent = new View("restore.floating.parent", null, null);
        View child = new View("restore.floating.child", "Child");
        viewport.dock(parent);
        PerspectiveManager.getInstance().getDockingState(parent, true).setFloatingGroup("restore.group");

        assertFalse(new RelativeHandler().restore(child,
                    createState("restore.floating.child", "restore.floating.parent", DockingConstants.WEST_REGION, .3f),
                    new HashMap<>()));

        assertFalse(isDocked(child));
    }

    @Test
    void testAlreadyRestoredHandlerOnlyAcceptsDockedDockables() {
        Viewport viewport = new Viewport();
        View docked = new View("restore.docked", "Docked");
        View closed = new View("restore.never.docked", "Closed");
        viewport.dock(docked);

        assertTrue(new AlreadyRestoredHandler().restore(docked, new DockingState("restore.docked"), new HashMap<>()));
        assertFalse(new AlreadyRestoredHandler().restore(closed, new DockingState("restore.never.docked"),
                    new HashMap<>()));
    }

    @Test
    void testDockPathHandlerDeclinesWithoutStateOrPath() {
        View view = new View("restore.nopath", "No path");

        assertFalse(new DockPathHandler().restore(view, null, new HashMap<>()));
        assertFalse(new DockPathHandler().restore(view, new DockingState("restore.nopath"), new HashMap<>()));
    }

    @Test
    void testPointHandlerDeclinesWithoutStateOrWindow() {
        View view = new View("restore.nopoint", "No point");

        assertFalse(new PointHandler().restore(view, null, new HashMap<>()));
        // Headless, so there is no docking window to restore into
        assertFalse(new PointHandler().restore(view, new DockingState("restore.nopoint"), new HashMap<>()));
    }

}
