package com.studyworkspace.view.components;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;

public class WrapLayout extends FlowLayout {
    public WrapLayout(int hgap, int vgap) {
        super(FlowLayout.LEFT, hgap, vgap);
    }

    @Override
    public Dimension preferredLayoutSize(Container target) {
        return layoutSize(target, true);
    }

    @Override
    public Dimension minimumLayoutSize(Container target) {
        return layoutSize(target, false);
    }

    private Dimension layoutSize(Container target, boolean preferred) {
        synchronized (target.getTreeLock()) {
            int maxWidth = target.getWidth();
            if (maxWidth == 0) {
                maxWidth = target.getParent() == null ? 0 : target.getParent().getWidth();
            }
            if (maxWidth == 0) {
                maxWidth = Integer.MAX_VALUE;
            }
            Insets insets = target.getInsets();
            maxWidth -= insets.left + insets.right;
            int width = 0;
            int height = 0;
            int rowWidth = 0;
            int rowHeight = 0;
            for (Component component : target.getComponents()) {
                if (!component.isVisible()) {
                    continue;
                }
                Dimension size = preferred ? component.getPreferredSize() : component.getMinimumSize();
                int needed = rowWidth == 0 ? size.width : getHgap() + size.width;
                if (rowWidth > 0 && rowWidth + needed > maxWidth) {
                    width = Math.max(width, rowWidth);
                    height += rowHeight + getVgap();
                    rowWidth = 0;
                    rowHeight = 0;
                    needed = size.width;
                }
                rowWidth += needed;
                rowHeight = Math.max(rowHeight, size.height);
            }
            width = Math.max(width, rowWidth);
            height += rowHeight;
            return new Dimension(width + insets.left + insets.right, height + insets.top + insets.bottom);
        }
    }
}
