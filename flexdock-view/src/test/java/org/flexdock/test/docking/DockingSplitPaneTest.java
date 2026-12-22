package org.flexdock.test.docking;

import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.defaults.DefaultDockingPort;
import org.flexdock.docking.defaults.DockingSplitPane;
import org.junit.jupiter.api.Test;

import javax.swing.JSplitPane;

import static org.junit.jupiter.api.Assertions.*;

class DockingSplitPaneTest {

    private static DockingSplitPane createUnsizedSplit() {
        return new DockingSplitPane(new DefaultDockingPort(), DockingConstants.WEST_REGION);
    }

    @Test
    void testPercentSetBeforeSizeIsAppliedOnceSized() {
        DockingSplitPane split = createUnsizedSplit();

        split.setDividerLocation(.3);
        split.setBounds(0, 0, 1000, 600);

        int expected = (int) ((1000 - split.getDividerSize()) * .3);
        assertEquals(expected, split.getDividerLocation());
    }

    @Test
    void testIntLocationReplacesPendingPercent() {
        DockingSplitPane split = createUnsizedSplit();

        split.setDividerLocation(.3);
        split.setDividerLocation(100);
        split.setBounds(0, 0, 1000, 600);

        assertEquals(100, split.getDividerLocation());
    }

    @Test
    void testConstantPercentSurvivesLayoutWithoutSize() {
        DockingSplitPane split = new DockingSplitPane(new DefaultDockingPort(), DockingConstants.SOUTH_REGION);
        split.setOrientation(JSplitPane.VERTICAL_SPLIT);
        split.setConstantPercent(true);
        split.setDividerLocation(.8);

        split.setBounds(0, 0, 100, 0);
        split.doLayout();
        split.setBounds(0, 0, 100, 500);
        split.doLayout();

        assertEquals(.8, split.getPercent(), .001);
        assertEquals(400, split.getDividerLocation());
    }

    @Test
    void testInitialRatioReplacesUnknownConstantPercent() {
        DockingSplitPane split = createUnsizedSplit();
        split.setConstantPercent(true);
        split.setInitialDividerRatio(.3);
        // e.g. a proportion recorded from a split pane without size
        split.setDividerLocation(Double.NaN);

        split.setBounds(0, 0, 0, 600);
        split.doLayout();
        split.setBounds(0, 0, 1000, 600);

        assertEquals(300, split.getDividerLocation());
    }

    @Test
    void testLayoutKeepsIntLocation() {
        DockingSplitPane split = createUnsizedSplit();
        split.setBounds(0, 0, 1000, 600);
        split.setDividerLocation(100);

        split.doLayout();

        assertEquals(100, split.getDividerLocation());
    }

}
