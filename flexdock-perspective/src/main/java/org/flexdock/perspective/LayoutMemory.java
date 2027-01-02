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
package org.flexdock.perspective;

import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JTabbedPane;

import org.flexdock.docking.Dockable;
import org.flexdock.docking.DockingConstants;
import org.flexdock.docking.DockingManager;
import org.flexdock.docking.DockingPort;
import org.flexdock.docking.state.DockingPath;
import org.flexdock.docking.state.DockingState;
import org.flexdock.docking.state.LayoutNode;
import org.flexdock.docking.state.tree.DockableNode;
import org.flexdock.docking.state.tree.DockingNode;
import org.flexdock.docking.state.tree.DockingPortNode;
import org.flexdock.docking.state.tree.SplitNode;
import org.flexdock.util.DockingUtility;

/**
 * Lists the neighbours of each closed dockable in its docking path, so that it can return to its place whatever the
 * order of closing and reopening. A dockable is placed next to the nearest of its neighbours that are docked now.
 */
class LayoutMemory {

    /** Where to dock: into a port as a tab (no split), or beside everything the port contains. */
    private static class Place {
        private final DockingPortNode port;
        private final SplitNode split;

        Place(DockingPortNode port, SplitNode split) {
            this.port = port;
            this.split = split;
        }

        String getRegion() {
            return split == null ? DockingConstants.CENTER_REGION : DockingUtility.getRegion(split.getRegion());
        }
    }

    private LayoutMemory() {
    }

    /**
     * Rewrites the paths of the closed dockables together, as each of them lists the others: they are added to the
     * tree of the root port, and their paths are taken from the result.
     *
     * @param closing the docked {@code Dockable} that is about to close
     */
    static void update(Layout layout, Dockable closing, DockingPort rootPort) {
        // the clone does not refer to the docking ports
        LayoutNode root = (LayoutNode) LayoutBuilder.getInstance().createLayout(rootPort).clone();
        Set<String> dockedIds = getDockableIds(root);
        // the tree does not list what is docked in a port inside a dockable
        if (!dockedIds.contains(closing.getPersistentId())) {
            return;
        }

        Set<String> closedIds = new LinkedHashSet<>();
        layout.add(closing);
        layout.getDockingState(closing).setPath(DockingPath.create(closing));
        closedIds.add(closing.getPersistentId());

        for (String id : DockingManager.getDockableIds()) {
            DockingState state = layout.getDockingState(id);
            if (state != null && state.hasDockingPath() && !dockedIds.contains(id)) {
                Place place = findPlace(state.getPath(), root);
                if (place != null) {
                    insert(id, place, state.getPath().getTabIds());
                    closedIds.add(id);
                }
            }
        }

        Map<String, DockableNode> nodes = getDockableNodes(root);
        for (String id : closedIds) {
            updatePath(layout.getDockingState(id).getPath(), nodes.get(id));
        }
    }

    static boolean restore(Dockable dockable, DockingState state, DockingPort rootPort) {
        if (!state.hasDockingPath() || rootPort == null) {
            return false;
        }
        Place place = findPlace(state.getPath(), LayoutBuilder.getInstance().createLayout(rootPort));
        if (place == null || !DockingManager.dock(dockable, place.port.getDockingPort(), place.getRegion())) {
            return false;
        }
        if (place.split == null) {
            moveTab(dockable, getTabIndex(place.port, state.getPath().getTabIds(), dockable.getPersistentId()));
        } else {
            float percentage = place.split.getPercentage();
            // not known if the split pane has not been laid out
            if (percentage > 0f && percentage < 1f) {
                DockingManager.setSplitProportion(dockable, percentage);
            }
        }
        return true;
    }

    private static Place findPlace(DockingPath path, LayoutNode layout) {
        // dockables that were moved in among others since are used only if there is nothing else to go by
        Place place = findPlace(path, layout, true);
        return place == null ? findPlace(path, layout, false) : place;
    }

    private static Place findPlace(DockingPath path, LayoutNode layout, boolean skipMoved) {
        List<String> tabIds = path.getTabIds();
        List<SplitNode> splits = path.getNodes();
        Set<String> neighbourIds = new LinkedHashSet<>(tabIds);
        for (SplitNode split : splits) {
            neighbourIds.addAll(getDockableIds(split));
        }

        for (String tabId : tabIds) {
            DockingPortNode port = findPort(Collections.singleton(tabId), tabIds, neighbourIds, layout, skipMoved);
            if (port != null) {
                return new Place(port, null);
            }
        }

        for (int i = splits.size() - 1; i >= 0; i--) {
            Set<String> siblingIds = getDockableIds(splits.get(i));
            DockingPortNode port = findPort(siblingIds, siblingIds, neighbourIds, layout, skipMoved);
            if (port != null) {
                return new Place(port, splits.get(i));
            }
        }
        return null;
    }

    /**
     * Returns the smallest port with all given dockables that are docked, but without the ones known to be elsewhere.
     */
    private static DockingPortNode findPort(Set<String> ids, Collection<String> siblingIds, Set<String> neighbourIds,
                                            LayoutNode layout, boolean skipMoved) {

        Set<String> outsideIds = new LinkedHashSet<>(neighbourIds);
        outsideIds.removeAll(siblingIds);

        Map<String, DockableNode> nodes = getDockableNodes(layout);
        Set<String> dockedIds = new LinkedHashSet<>(ids);
        dockedIds.retainAll(nodes.keySet());
        for (String dockedId : dockedIds) {
            DockingPortNode port = (DockingPortNode) nodes.get(dockedId).getParent();
            if (skipMoved && !Collections.disjoint(getDockableIds(port), outsideIds)) {
                continue;
            }
            while (!getDockableIds(port).containsAll(dockedIds)) {
                DockingPortNode superPort = (DockingPortNode) port.getParent().getParent();
                if (!Collections.disjoint(getDockableIds(superPort), outsideIds)) {
                    break;
                }
                port = superPort;
            }
            return port;
        }
        return null;
    }

    /** Returns the index before the first of the tabs in the port that is listed after the given one. */
    private static int getTabIndex(DockingPortNode port, List<String> tabIds, String id) {
        List<String> followerIds = tabIds.subList(tabIds.indexOf(id) + 1, tabIds.size());
        int index = 0;
        while (index < port.getChildCount()
                && !followerIds.contains(((DockableNode) port.getChildAt(index)).getDockableId())) {
            index++;
        }
        return index;
    }

    private static void moveTab(Dockable dockable, int index) {
        JTabbedPane tabs = (JTabbedPane) dockable.getComponent().getParent();
        int last = tabs.getTabCount() - 1;
        // inserting a component that has a tab already moves it
        tabs.insertTab(tabs.getTitleAt(last), tabs.getIconAt(last), dockable.getComponent(),
                       tabs.getToolTipTextAt(last), index);

        tabs.setSelectedIndex(index);
    }

    private static void insert(String id, Place place, List<String> tabIds) {
        DockableNode leaf = new DockableNode(id);
        if (place.split == null) {
            place.port.insert(leaf, getTabIndex(place.port, tabIds, id));
            return;
        }

        DockingPortNode elderPort = new DockingPortNode();
        while (place.port.getChildCount() > 0) {
            elderPort.add((LayoutNode) place.port.getChildAt(0));
        }

        DockingPortNode port = new DockingPortNode();
        port.add(leaf);
        SplitNode split = new SplitNode(place.split.getOrientation(), 0, place.split.getPercentage(), null);
        split.add(elderPort);
        split.insert(port, DockingUtility.isRegionTopLeft(place.getRegion()) ? 0 : 1);
        place.port.add(split);
    }

    private static void updatePath(DockingPath path, DockableNode leaf) {
        LayoutNode port = (LayoutNode) leaf.getParent();
        path.getTabIds().clear();
        path.getTabIds().addAll(getDockableIds(port));

        path.getNodes().clear();
        while (port.getParent() instanceof SplitNode) {
            SplitNode split = (SplitNode) port.getParent();
            path.getNodes().add(0, createPathNode(split, split.getIndex(port)));
            port = (LayoutNode) split.getParent();
        }
    }

    private static SplitNode createPathNode(SplitNode split, int index) {
        int region;
        if (split.getOrientation() == DockingConstants.VERTICAL) {
            region = index == 0 ? DockingConstants.TOP : DockingConstants.BOTTOM;
        } else {
            region = index == 0 ? DockingConstants.LEFT : DockingConstants.RIGHT;
        }

        DockingPortNode siblingPort = (DockingPortNode) split.getChildAt(1 - index);
        Set<String> siblingIds = getDockableIds(siblingPort);
        // as in DockingPath.create, there is no single sibling if the other side is split
        String siblingId = siblingPort.getDepth() == 1 ? siblingIds.iterator().next() : null;
        SplitNode result = new SplitNode(split.getOrientation(), region, split.getPercentage(), siblingId);
        for (String id : siblingIds) {
            result.add(new DockableNode(id));
        }
        return result;
    }

    private static Set<String> getDockableIds(LayoutNode root) {
        return getDockableNodes(root).keySet();
    }

    private static Map<String, DockableNode> getDockableNodes(LayoutNode root) {
        Map<String, DockableNode> result = new LinkedHashMap<>();
        for (Enumeration<?> en = ((DockingNode) root).preorderEnumeration(); en.hasMoreElements();) {
            Object node = en.nextElement();
            if (node instanceof DockableNode) {
                result.put(((DockableNode) node).getDockableId(), (DockableNode) node);
            }
        }
        return result;
    }

}
