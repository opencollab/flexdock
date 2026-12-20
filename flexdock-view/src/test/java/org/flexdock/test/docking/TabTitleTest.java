package org.flexdock.test.docking;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.defaults.DefaultDockingPort;
import org.flexdock.view.View;
import org.junit.jupiter.api.Test;

import javax.swing.JTabbedPane;

import static org.junit.jupiter.api.Assertions.*;

class TabTitleTest {

    private static JTabbedPane dockAsTabs(String... titles) {
        DefaultDockingPort port = new DefaultDockingPort();
        for (int i = 0; i < titles.length; i++) {
            assertTrue(port.dock((Dockable) new View("tabtitle." + System.nanoTime() + "." + i, titles[i]),
                                 DockingConstants.CENTER_REGION));
        }

        return (JTabbedPane) port.getDockedComponent();
    }

    @Test
    void testDuplicateTitleIsNumbered() {
        JTabbedPane tabs = dockAsTabs("Editor", "Editor");

        assertEquals("Editor", tabs.getTitleAt(0));
        assertEquals("Editor1", tabs.getTitleAt(1));
    }

    @Test
    void testDuplicateTitleIsNumberedIgnoringCase() {
        JTabbedPane tabs = dockAsTabs("Editor", "EDITOR");

        assertEquals("EDITOR1", tabs.getTitleAt(1));
    }

    @Test
    void testLowerCaseDuplicateTitleIsNumbered() {
        JTabbedPane tabs = dockAsTabs("editor", "editor");

        assertEquals("editor1", tabs.getTitleAt(1));
    }

    @Test
    void testDistinctTitlesAreKept() {
        JTabbedPane tabs = dockAsTabs("Editor", "Console");

        assertEquals("Editor", tabs.getTitleAt(0));
        assertEquals("Console", tabs.getTitleAt(1));
    }

}
