package com.mobilerpgpack.phone.engine.activity;

import android.content.Context;

import org.libsdl3.app.SDLSurface;

/**
 * SDL's surface keeps the aspect of a custom resolution and leaves bars around the picture. With
 * [stretch] it fills the whole area instead, whatever the resolution.
 */
public class GameSurface extends SDLSurface {
    public static boolean stretch = false;

    public GameSurface(Context context) {
        super(context);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (!stretch) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        mWidth = MeasureSpec.getSize(widthMeasureSpec);
        mHeight = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension((int) mWidth, (int) mHeight);
    }
}
