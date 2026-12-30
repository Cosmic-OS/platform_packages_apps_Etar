/*
 * Copyright (C) 2013 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.calendar.colorpicker;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import app.cosmic.hue.ColourGrid;

/**
 * The colors of a dialog, in the look of the color picker of the phone.
 */
public class ColorPickerPalette extends FrameLayout {

    private final ColourGrid mGrid;

    public ColorPickerPalette(Context context, AttributeSet attrs) {
        super(context, attrs);
        mGrid = new ColourGrid(context);
        addView(mGrid);
    }

    public ColorPickerPalette(Context context) {
        this(context, null);
    }

    public void init(OnColorSelectedListener listener) {
        mGrid.setOnPick(listener::onColorSelected);
    }

    /**
     * Shows the colors, whose descriptions are read out if there are any.
     */
    public void drawPalette(int[] colors, int selectedColor, String[] colorContentDescriptions) {
        if (colors == null) {
            return;
        }
        mGrid.show(colors, colorContentDescriptions);
        mGrid.setChosen(selectedColor);
    }
}
