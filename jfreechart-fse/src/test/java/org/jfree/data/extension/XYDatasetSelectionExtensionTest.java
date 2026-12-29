/* ===========================================================
 * JFreeChart : a free chart library for the Java(tm) platform
 * ===========================================================
 *
 * (C) Copyright 2000-2013, by Object Refinery Limited and Contributors.
 *
 * Project Info:  http://www.jfree.org/jfreechart/index.html
 *
 * This library is free software; you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation; either version 2.1 of the License, or
 * (at your option) any later version.
 *
 * This library is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this library; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301,
 * USA.
 *
 * [Oracle and Java are registered trademarks of Oracle and/or its affiliates. 
 * Other names may be trademarks of their respective owners.]
 *
 * ------------------------------------
 * XYDatasetSelectionExtensionTest.java
 * ------------------------------------
 * (C) Copyright 2013, by Object Refinery Limited and Contributors.
 *
 * Original Author:  David Gilbert (for Object Refinery Limited);
 * Contributor(s):   -;
 *
 * Changes
 * -------
 * 18-Sep-2013 : Version 1 (DG);
 *
 */

package org.jfree.data.extension;

import org.jfree.data.extension.DatasetIterator;
import org.jfree.data.extension.impl.XYCursor;
import org.jfree.data.extension.impl.XYDatasetSelectionExtension;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Some tests for the {@link XYDatasetSelectionExtension} class.
 */
public class XYDatasetSelectionExtensionTest {

    @Test
    public void testGeneral() {
        XYSeriesCollection dataset = new XYSeriesCollection();
        XYSeries s1 = new XYSeries("S1");
        s1.add(1.0, 21.0);
        s1.add(2.0, 22.0);
        s1.add(3.0, 23.0);
        dataset.addSeries(s1);
        XYDatasetSelectionExtension ext = new XYDatasetSelectionExtension(
                dataset);
        XYCursor cursor = new XYCursor(0, 2);
        assertFalse(ext.isSelected(cursor));
        ext.setSelected(cursor, true);
        assertTrue(ext.isSelected(cursor));
        cursor.setPosition(0, 0);
        assertFalse(ext.isSelected(cursor));
        s1.remove(0);
        assertFalse(ext.isSelected(cursor));
        
        cursor.setPosition(1, 99);
        // fetching the value for a key that does not exist
        assertFalse(ext.isSelected(cursor));
    }

    @Test
    public void testSeriesCountGrowthBeyondInitialCapacity() {
        XYSeriesCollection dataset = new XYSeriesCollection();
        for (int i = 0; i < 55; i++) {
            XYSeries s = new XYSeries("S" + i);
            s.add(1.0, 1.0);
            dataset.addSeries(s);
        }
        XYDatasetSelectionExtension ext = new XYDatasetSelectionExtension(dataset);

        // dataset change that adds a new series (simulated via datasetChanged)
        XYSeries sNew = new XYSeries("S55");
        sNew.add(1.0, 1.0);
        dataset.addSeries(sNew);

        // accessing the selection of the new series must not throw
        XYCursor cursor = new XYCursor(55, 0);
        assertFalse(ext.isSelected(cursor));
        ext.setSelected(cursor, true);
        assertTrue(ext.isSelected(cursor));

        // all series remain accessible
        for (int i = 0; i < 56; i++) {
            XYCursor c = new XYCursor(i, 0);
            if (i == 55) {
                assertTrue(ext.isSelected(c));
            } else {
                assertFalse(ext.isSelected(c));
            }
        }
    }

    @Test
    public void testSeriesRemovalShrinksSelectionData() {
        XYSeriesCollection dataset = new XYSeriesCollection();
        for (int i = 0; i < 10; i++) {
            XYSeries s = new XYSeries("S" + i);
            s.add(1.0, 1.0);
            dataset.addSeries(s);
        }
        XYDatasetSelectionExtension ext = new XYDatasetSelectionExtension(dataset);

        // mark the last series as selected
        ext.setSelected(new XYCursor(9, 0), true);
        assertTrue(ext.isSelected(new XYCursor(9, 0)));

        // remove the last series from the dataset
        dataset.removeSeries(9);

        // selection of the removed series must now be false
        assertFalse(ext.isSelected(new XYCursor(9, 0)));

        // iterator must not yield cursors for the removed series
        int count = 0;
        for (DatasetIterator<XYCursor> it = ext.getIterator(); it.hasNext(); ) {
            int series = it.next().series;
            if (series == 9) {
                fail("Iterator yielded cursor for removed series 9");
            }
            count++;
        }
        assertEquals(9, count);
    }

    @Test
    public void testConstructorWithListener() {
        XYSeriesCollection dataset = new XYSeriesCollection();
        XYSeries s1 = new XYSeries("S1");
        s1.add(1.0, 1.0);
        dataset.addSeries(s1);

        XYDatasetSelectionExtension ext = new XYDatasetSelectionExtension(dataset, null);

        // selection must be initialized (all false)
        assertFalse(ext.isSelected(new XYCursor(0, 0)));
        ext.setSelected(new XYCursor(0, 0), true);
        assertTrue(ext.isSelected(new XYCursor(0, 0)));
    }

    @Test
    public void testIteratorAfterGrowthBeyondInitialCapacity() {
        XYSeriesCollection dataset = new XYSeriesCollection();
        for (int i = 0; i < 55; i++) {
            XYSeries s = new XYSeries("S" + i);
            s.add(1.0, 1.0);
            dataset.addSeries(s);
        }
        XYDatasetSelectionExtension ext = new XYDatasetSelectionExtension(dataset);

        XYSeries sNew = new XYSeries("S55");
        sNew.add(1.0, 1.0);
        dataset.addSeries(sNew);

        // mark one item in the new series
        ext.setSelected(new XYCursor(55, 0), true);

        // iterator must yield exactly 56 cursors, including the new series
        int count = 0;
        boolean sawNewSeries = false;
        for (DatasetIterator<XYCursor> it = ext.getIterator(); it.hasNext(); ) {
            int series = it.next().series;
            if (series == 55) {
                sawNewSeries = true;
            }
            count++;
        }
        assertEquals(56, count);
        assertTrue(sawNewSeries);
    }
}