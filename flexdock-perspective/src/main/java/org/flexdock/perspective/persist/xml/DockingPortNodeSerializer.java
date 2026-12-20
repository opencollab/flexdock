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

import org.flexdock.docking.state.LayoutNode;
import org.flexdock.docking.state.tree.DockingPortNode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Created on 2005-06-27
 *
 * @author <a href="mailto:mati@sz.home.pl">Mateusz Szczap</a>
 * @version $Id: DockingPortNodeSerializer.java,v 1.5 2005-07-06 18:10:49 winnetou25 Exp $
 */
public class DockingPortNodeSerializer extends AbstractLayoutNodeSerializer implements ISerializer {

    @Override
    public Element serialize(Document document, Object object) {
        DockingPortNode dockingPortNode = (DockingPortNode) object;
        Element dockingPortNodeElement = super.serialize(document, dockingPortNode);
        String selectedDockableId = dockingPortNode.getSelectedDockableId();
        if (selectedDockableId != null) {
            dockingPortNodeElement.setAttribute(PersistenceConstants.DOCKING_PORT_NODE_ATTRIBUTE_SELECTED_DOCKABLE_ID,
                                                selectedDockableId);
        }

        return dockingPortNodeElement;
    }

    @Override
    protected Element getElement(Document document, Object o) {
        return document.createElement(PersistenceConstants.DOCKING_PORT_NODE_ELEMENT_NAME);
    }

    @Override
    public Object deserialize(Element element) {
        DockingPortNode dockingPortNode = (DockingPortNode) super.deserialize(element);
        String selectedDockableId = element.getAttribute(
                                        PersistenceConstants.DOCKING_PORT_NODE_ATTRIBUTE_SELECTED_DOCKABLE_ID);
        if (!selectedDockableId.isEmpty()) {
            dockingPortNode.setSelectedDockableId(selectedDockableId);
        }

        return dockingPortNode;
    }

    @Override
    protected LayoutNode createLayoutNode() {
        return new DockingPortNode();
    }

}
