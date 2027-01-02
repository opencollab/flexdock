package org.flexdock.perspective;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.defaults.DefaultDockingStrategy;
import org.flexdock.docking.drag.DragOperation;
import org.flexdock.docking.floating.frames.DockingFrame;
import org.flexdock.util.DockingUtility;
import org.flexdock.view.View;
import org.flexdock.view.Viewport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

// Docking states are recorded and dockables minimised or floated only in a window, so this is skipped without a display
class RestoreInWindowTest {

    private final View a = new View("window.A", "A");
    private final View b = new View("window.B", "B");
    private final View c = new View("window.C", "C");
    private JFrame frame = null;

    // FlexDock records docking states in invokeLater
    private static void runOnEdt(Runnable body) throws Exception {
        EventQueue.invokeAndWait(body);
        EventQueue.invokeAndWait(() -> { });
    }

    @AfterEach
    void disposeFrame() throws Exception {
        if (frame != null) {
            runOnEdt(() -> {
                for (View view : Arrays.asList(a, b, c)) {
                    DockingManager.undock((Dockable) view);
                    DockingManager.unregisterDockable((Dockable) view);
                }
                // a port left in the closed window could be taken for the main one
                frame.setContentPane(new JPanel());
                frame.dispose();
            });
        }
    }

    // A with the tabs B and C below it
    private void showFrame() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        runOnEdt(() -> {
            Viewport root = new Viewport();
            root.setPreferredSize(new Dimension(600, 400));
            frame = new JFrame();
            frame.setContentPane(root);
            root.dock((Dockable) a);
            DockingManager.dock((Dockable) b, (Dockable) a, DockingConstants.SOUTH_REGION);
            DockingManager.dock((Dockable) c, (Dockable) b, DockingConstants.CENTER_REGION);
            frame.pack();
        });
    }

    private static void assertTogether(View... views) {
        for (View view : views) {
            assertEquals(new HashSet<>(Arrays.asList(views)), view.getDockingPort().getDockables());
        }
    }

    @Test
    void testUnpinnedTabReturnsToItsGroup() throws Exception {
        showFrame();
        runOnEdt(() -> DockingManager.setMinimized((Dockable) b, true, frame));
        assertTrue(DockingUtility.isMinimized((Dockable) b));
        runOnEdt(() -> DockingManager.close((Dockable) c));

        runOnEdt(() -> DockingManager.setMinimized((Dockable) b, false, frame));
        assertFalse(DockingUtility.isMinimized((Dockable) b));
        assertTogether(a);

        runOnEdt(() -> DockingManager.display((Dockable) c));
        assertTogether(a);
        assertTogether(b, c);
    }

    private void dropOutsideWindow(View view) {
        MouseEvent event = new MouseEvent(view, MouseEvent.MOUSE_DRAGGED, 0, 0, 10, 10, 1, false);
        DragOperation operation = new DragOperation(view, new Point(10, 10), event);
        new DefaultDockingStrategy().dock((Dockable) view, null, DockingConstants.UNKNOWN_REGION, operation);
    }

    @Test
    void testFloatingDockableReturnsToItsWindow() throws Exception {
        showFrame();
        runOnEdt(() -> frame.setVisible(true));
        runOnEdt(() -> dropOutsideWindow(c));
        assertTrue(DockingUtility.isFloating((Dockable) c));
        runOnEdt(() -> DockingManager.close((Dockable) b));
        runOnEdt(() -> DockingManager.close((Dockable) c));
        assertFalse(DockingManager.isDocked((Dockable) c));

        runOnEdt(() -> DockingManager.display((Dockable) c));
        assertTogether(c);
        assertInstanceOf(DockingFrame.class, SwingUtilities.getWindowAncestor(c));

        runOnEdt(() -> DockingManager.display((Dockable) b));
        assertTogether(a);
        assertTogether(b);
    }

}
