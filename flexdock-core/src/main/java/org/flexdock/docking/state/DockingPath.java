/*
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.flexdock.docking.state;

import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Window;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;



import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingPort;
import org.flexdock.docking.defaults.DockingSplitPane;
import org.flexdock.docking.state.tree.SplitNode;
import org.flexdock.util.DockingUtility;
import org.flexdock.util.SwingUtility;

/**
 * @author Christopher Butler
 */
@SuppressWarnings(value = { "serial" })
public class DockingPath implements Cloneable, DockingConstants, Serializable {

    public static final String RESTORE_PATH_KEY = "DockingPath.RESTORE_PATH_KEY";

    private transient String stringForm;
    private String rootPortId;
    private ArrayList<SplitNode> nodes; // contains SplitNode objects
    private String siblingId;
    private boolean tabbed;

    public DockingPath() {
        nodes = new ArrayList<>();
    }

    public static DockingPath create(String dockableId) {
        Dockable dockable = findDockable(dockableId);
        return create(dockable);
    }

    public static DockingPath create(Dockable dockable) {
        if(dockable==null || !isDocked(dockable)) {
            return null;
        }

        DockingPath path = new DockingPath(dockable);
        Component comp = dockable.getComponent();

        Container parent = comp.getParent();
        while(!isDockingRoot(parent)) {
            if(parent instanceof DockingPort) {
                SplitNode node = createNode((DockingPort)parent);
                path.addNode(node);
            }
            parent = parent.getParent();
        }
        if(isDockingRoot(parent)) {
            path.setRootPortId(((DockingPort)parent).getPersistentId());
        }

        path.initialize();
        return path;
    }

    public static SplitNode createNode(Dockable dockable) {
        if(dockable==null) {
            return null;
        }

        Container parent = dockable.getComponent().getParent();
        return parent instanceof DockingPort? createNode((DockingPort)parent): null;
    }

    public static SplitNode createNode(DockingPort port) {
        if(port==null) {
            return null;
        }

        Component c = ((Component)port).getParent();
        JSplitPane split = c instanceof JSplitPane? (JSplitPane)c: null;
        if(split==null) {
            return null;
        }

        return createNode(port, split);
    }

    private static SplitNode createNode(DockingPort port, JSplitPane split) {
        int orientation = split.getOrientation();
        boolean topLeft = split.getLeftComponent()==port? true: false;

        int region = 0;
        String siblingId = null;
        if(topLeft) {
            region = orientation==JSplitPane.VERTICAL_SPLIT? TOP: LEFT;
            siblingId = getSiblingId(split.getRightComponent());
        } else {
            region = orientation==JSplitPane.VERTICAL_SPLIT? BOTTOM: RIGHT;
            siblingId = getSiblingId(split.getLeftComponent());
        }

        int size = orientation==JSplitPane.VERTICAL_SPLIT? split.getHeight(): split.getWidth();
        int divLoc = split.getDividerLocation();

        float percentage;
        if (split instanceof DockingSplitPane && ((DockingSplitPane) split).getPercent() != -1) {
            percentage = (float) ((DockingSplitPane) split).getPercent();
        } else {
            percentage = divLoc / (float)size;
        }

        return new SplitNode(orientation, region, percentage, siblingId);
    }

    private static String getSiblingId(Component c) {
        if(c instanceof DockingPort) {
            c = ((DockingPort)c).getDockedComponent();
        }
        if(c instanceof JSplitPane) {
            return getSiblingId(getSideFacingOuterSplit((JSplitPane)c));
        }
        if(c instanceof JTabbedPane) {
            c = ((JTabbedPane)c).getSelectedComponent();
        }

        Dockable dockable = findDockable(c);
        return dockable==null? null: dockable.getPersistentId();
    }

    // Chooses the side of a split group to record a dockable from. Example: X | ((A | B) / C), where C and then X
    // are closed. The remaining A | B looks like the closed split of X, which had both A and B on its right.
    // If A is recorded, finding it on the left tells that this is another split; B would be on the right in both.
    // So take the side facing X, or in general the outermost split of the same orientation.
    private static Component getSideFacingOuterSplit(JSplitPane group) {
        JSplitPane outerSplit = group;
        for(Container parent = group.getParent(); parent!=null; parent = parent.getParent()) {
            if(parent instanceof JSplitPane && ((JSplitPane)parent).getOrientation()==group.getOrientation()) {
                outerSplit = (JSplitPane)parent;
            }
        }
        // without an outer split either side will do
        boolean topLeft = SwingUtilities.isDescendingFrom(group, outerSplit.getLeftComponent());
        return topLeft? group.getRightComponent(): group.getLeftComponent();
    }



    private static boolean isDockingRoot(Container c) {
        return c instanceof DockingPort && ((DockingPort)c).isRoot();
    }

    public static DockingPath getRestorePath(Dockable dockable) {
        Object obj = dockable==null? null: dockable.getClientProperty(RESTORE_PATH_KEY);
        return obj instanceof DockingPath? (DockingPath)obj: null;
    }

    public static DockingPath updateRestorePath(Dockable dockable, DockingPath restorePath) {
        if(dockable==null || restorePath==null) {
            return null;
        }
        dockable.putClientProperty(RESTORE_PATH_KEY, restorePath);
        return restorePath;
    }

    private DockingPath(Dockable dockable) {
        siblingId = findSiblingId(dockable);
        // with single tabs allowed, a dockable alone in its port has a tab pane too
        Container parent = dockable.getComponent().getParent();
        tabbed = parent instanceof JTabbedPane && ((JTabbedPane)parent).getTabCount() > 1;
        nodes = new ArrayList<>();
    }

    public boolean isTabbed() {
        return this.tabbed;
    }

    public void setTabbed(boolean isTabbed) {
        this.tabbed = isTabbed;
    }

    public String getSiblingId() {
        return this.siblingId;
    }

    public void setSiblingId(String siblingId) {
        this.siblingId = siblingId;
    }

    private DockingPath(String parent, boolean tabs, ArrayList<SplitNode> nodeList) {
        siblingId = parent;
        tabbed = tabs;
        nodes = nodeList;
    }

    public List<SplitNode> getNodes() {
        return nodes;
    }

    public DockingPort getRootPort() {
        return DockingManager.getDockingPort(rootPortId);
    }

    public String getRootPortId() {
        return this.rootPortId;
    }

    public void setRootPortId(String portId) {
        rootPortId = portId;
    }

    private void addNode(SplitNode node) {
        nodes.add(node);
    }

    private void initialize() {
        Collections.reverse(nodes);
    }

    private String findSiblingId(Dockable dockable) {
        Component comp = dockable.getComponent();
        JSplitPane split = comp.getParent() instanceof JSplitPane? (JSplitPane)comp.getParent(): null;
        if(split==null) {
            return null;
        }

        Component sibling = split.getLeftComponent();
        if(comp==sibling) {
            sibling = split.getRightComponent();
        }

        Dockable d = findDockable(sibling);
        return d==null? null: d.getPersistentId();
    }

    @Override
    public String toString() {
        if(stringForm==null) {
            StringBuilder sb = new StringBuilder("/RootPort[id=").append(rootPortId).append("]");
            for(Iterator<SplitNode> it=nodes.iterator(); it.hasNext();) {
                SplitNode node = it.next();
                sb.append("/").append(node.toString());
            }
            sb.append("/Dockable");
            stringForm = sb.toString();
        }
        return stringForm;
    }

    public boolean restore(String dockable) {
        return restore(DockingManager.getDockable(dockable));
    }

    private DockingPort getRootDockingPort() {
        DockingPort port = DockingManager.getDockingPort(rootPortId);
        if(port!=null) {
            return port;
        }

        Window activeWindow = SwingUtility.getActiveWindow();
        return DockingManager.getRootDockingPort(activeWindow);
    }

    public boolean restore(Dockable dockable) {
        if(dockable==null || isDocked(dockable)) {
            return false;
        }

        return restore(dockable, getRootDockingPort());
    }

    // package-private for tests, as the root port cannot be looked up without a window
    boolean restore(Dockable dockable, DockingPort rootPort) {
        if(nodes.isEmpty()) {
            return dock(dockable, rootPort, CENTER_REGION, null);
        }

        // the last split has closed with the dockable, unless other tabs kept it
        int count = tabbed? nodes.size(): nodes.size()-1;
        // index of the outermost split that is gone
        int missing = 0;
        DockingPort port = rootPort;
        for(int i=0; i<count; i++) {
            DockingPort nodePort = findNodePort(i, port);
            if(nodePort!=null) {
                port = nodePort;
                missing = i+1;
            }
        }

        Component current = port.getDockedComponent();
        if(tabbed && !(current instanceof JSplitPane) && port.isDockingAllowed(dockable.getComponent(), CENTER_REGION)) {
            return dock(dockable, port, CENTER_REGION, null);
        }

        // a dockable that was not a tab goes beside everything in the port, not into it
        SplitNode node = findSharedNode(port, missing);
        return dock(dockable, port, getRegion(node, current), node);
    }

    // returns null if the split of the node is gone
    private DockingPort findNodePort(int index, DockingPort port) {
        SplitNode node = nodes.get(index);
        Component comp = port.getDockedComponent();
        if(!(comp instanceof JSplitPane) || ((JSplitPane)comp).getOrientation()!=node.getOrientation()) {
            return null;
        }
        JSplitPane split = (JSplitPane)comp;
        boolean topLeft = node.getRegion()==LEFT || node.getRegion()==TOP;
        DockingPort nodePort = (DockingPort)(topLeft? split.getLeftComponent(): split.getRightComponent());
        DockingPort siblingPort = (DockingPort)(topLeft? split.getRightComponent(): split.getLeftComponent());
        return isOtherSplit(index, nodePort, siblingPort)? null: nodePort;
    }

    // a split of the same orientation is another one if the siblings are on the wrong sides of it
    private boolean isOtherSplit(int index, DockingPort nodePort, DockingPort siblingPort) {
        if(contains(nodePort, nodes.get(index).getSiblingId())) {
            return true;
        }
        for(SplitNode innerNode: nodes.subList(index+1, nodes.size())) {
            if(contains(siblingPort, innerNode.getSiblingId())) {
                return true;
            }
        }
        return false;
    }

    // several splits of the path may be gone: find the innermost one shared with a dockable still in the port,
    // or else take the outermost one
    private SplitNode findSharedNode(DockingPort port, int missing) {
        for(int i=nodes.size()-1; i>missing; i--) {
            if(contains(port, nodes.get(i).getSiblingId())) {
                return nodes.get(i);
            }
        }
        return nodes.get(Math.min(missing, nodes.size()-1));
    }

    private static boolean contains(DockingPort port, String dockableId) {
        // compare ids, as looking up an unregistered dockable could create it again
        for(Dockable d: port.getDockables()) {
            if(d.getPersistentId().equals(dockableId)) {
                return true;
            }
        }
        return false;
    }

    private String getRegion(SplitNode node, Component dockedComponent) {
        if(dockedComponent==null) {
            return CENTER_REGION;
        }
        return DockingUtility.getRegion(node.getRegion());
    }

    public SplitNode getLastNode() {
        return nodes.isEmpty()? null: nodes.get(nodes.size()-1);
    }

    private boolean dock(Dockable dockable, DockingPort port, String region, SplitNode ctrlNode) {
        boolean ret = DockingManager.dock(dockable, port, region);
        if(ctrlNode==null) {
            return ret;
        }

        final float percent = ctrlNode.getPercentage();
        final Component docked = dockable.getComponent();

        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                resizeSplitPane(docked, percent);
            }
        });
        return ret;
    }

    private void resizeSplitPane(Component comp, float percentage) {
        Container parent = comp.getParent();
        // with single tabs allowed, a dockable alone in its port has a tab pane too
        if(parent instanceof JTabbedPane) {
            parent = parent.getParent();
        }
        Container grandParent = parent==null? null: parent.getParent();
        if(!(grandParent instanceof JSplitPane)) {
            return;
        }

        JSplitPane split = (JSplitPane)grandParent;
//              int splitSize = split.getOrientation()==DockingConstants.VERTICAL? split.getHeight(): split.getWidth();
//              int divLoc = (int)(percentage * (float)splitSize);
        split.setDividerLocation(percentage);
    }

    private static Dockable findDockable(Component c) {
        return DockingManager.getDockable(c);
    }

    private static Dockable findDockable(String id) {
        return DockingManager.getDockable(id);
    }

    private static boolean isDocked(Dockable dockable) {
        return DockingManager.isDocked(dockable);
    }

    public int getDepth() {
        return nodes.size();
    }

    public SplitNode getNode(int indx) {
        return indx<0 || indx>=getDepth()? null: nodes.get(indx);
    }

    @Override
    public Object clone() {
        ArrayList<SplitNode> nodeList = null;
        if(nodes!=null) {
            nodeList = new ArrayList<>(nodes.size());
            for(Iterator<SplitNode> it=nodes.iterator(); it.hasNext();) {
                SplitNode node = it.next();
                nodeList.add((SplitNode)node.clone());
            }
        }

        DockingPath path = new DockingPath(siblingId, tabbed, nodeList);
        path.rootPortId = rootPortId;
        return path;
    }

}
