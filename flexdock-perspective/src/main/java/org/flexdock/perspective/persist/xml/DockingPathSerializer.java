/*
 * Copyright (c) 2005 FlexDock Development Team. All rights reserved.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in the
 * Software without restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the
 * to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED,
 * INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A
 * PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF
 * CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE.
 */
package org.flexdock.perspective.persist.xml;

import java.util.Iterator;
import java.util.List;

import org.flexdock.docking.state.DockingPath;
import org.flexdock.docking.state.LayoutNode;
import org.flexdock.docking.state.tree.DockableNode;
import org.flexdock.docking.state.tree.SplitNode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Created on 2005-06-23
 *
 * @author <a href="mailto:mati@sz.home.pl">Mateusz Szczap</a>
 * @version $Id: DockingPathSerializer.java,v 1.8 2005-07-06 18:10:48 winnetou25 Exp $
 */
public class DockingPathSerializer implements ISerializer {

    @Override
    public Element serialize(Document document, Object object) {
        DockingPath dockingPath = (DockingPath) object;

        Element dockingPathElement = document.createElement(PersistenceConstants.DOCKING_PATH_ELEMENT_NAME);
        dockingPathElement.setAttribute(PersistenceConstants.DOCKING_PATH_ATTRIBUTE_ROOT_PORT_ID, dockingPath.getRootPortId());

        if (dockingPath.getSiblingId() != null && dockingPath.getSiblingId().length() != 0) {
            dockingPathElement.setAttribute(PersistenceConstants.DOCKING_PATH_ATTRIBUTE_SIBLING_ID, dockingPath.getSiblingId());
        }

        if (dockingPath.isTabbed()) {
            dockingPathElement.setAttribute(PersistenceConstants.DOCKING_PATH_ATTRIBUTE_IS_TABBED, String.valueOf(dockingPath.isTabbed()));
        }

        List<SplitNode> splitNodes = dockingPath.getNodes();
        ISerializer splitNodeSerializer = SerializerRegistry.getSerializer(SplitNode.class);
        for (Iterator<SplitNode> it = splitNodes.iterator(); it.hasNext();) {
            SplitNode splitNode = it.next();
            Element splitNodeElement = splitNodeSerializer.serialize(document, splitNode);
            dockingPathElement.appendChild(splitNodeElement);
        }

        ISerializer dockableNodeSerializer = SerializerRegistry.getSerializer(DockableNode.class);
        for (String tabId : dockingPath.getTabIds()) {
            dockingPathElement.appendChild(dockableNodeSerializer.serialize(document, new DockableNode(tabId)));
        }

        return dockingPathElement;
    }

    @Override
    public Object deserialize(Element element) {
        //DockingState dockingState = (DockingState) deserializationStack.popObject();
        DockingPath dockingPath = new DockingPath();

        String dockingPathRootPortId = element.getAttribute(PersistenceConstants.DOCKING_PATH_ATTRIBUTE_ROOT_PORT_ID);
        String siblingId = element.getAttribute(PersistenceConstants.DOCKING_PATH_ATTRIBUTE_SIBLING_ID);
        String isTabbed = element.getAttribute(PersistenceConstants.DOCKING_PATH_ATTRIBUTE_IS_TABBED);

        dockingPath.setRootPortId(dockingPathRootPortId);
        if (siblingId != null && !"".equals(siblingId)) {
            dockingPath.setSiblingId(siblingId);
        }
        if (isTabbed != null && !"".equals(isTabbed)) {
            dockingPath.setTabbed(Boolean.valueOf(isTabbed).booleanValue());
        } else {
            dockingPath.setTabbed(false);
        }

        ISerializer layoutNodeSerializer = SerializerRegistry.getSerializer(LayoutNode.class);
        NodeList splitNodeList = element.getElementsByTagName(PersistenceConstants.SPLIT_NODE_ELEMENT_NAME);
        // the path consists of all the split nodes, not just the first one
        for (int i = 0; i < splitNodeList.getLength(); i++) {
            if (splitNodeList.item(i) instanceof Element) {
                Element splitNodeElement = (Element) splitNodeList.item(i);
                SplitNode splitNode = (SplitNode) layoutNodeSerializer.deserialize(splitNodeElement);
                dockingPath.getNodes().add(splitNode);
            }
        }

        // only direct children, as split nodes have dockable nodes too
        ISerializer dockableNodeSerializer = SerializerRegistry.getSerializer(DockableNode.class);
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (PersistenceConstants.DOCKABLE_NODE_ELEMENT_NAME.equals(node.getNodeName())) {
                DockableNode dockableNode = (DockableNode) dockableNodeSerializer.deserialize((Element) node);
                dockingPath.getTabIds().add(dockableNode.getDockableId());
            }
        }

        return dockingPath;
    }

}
