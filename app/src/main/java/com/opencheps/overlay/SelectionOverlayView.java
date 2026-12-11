package com.opencheps.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;

public class SelectionOverlayView extends View {
    public interface Listener {
        void onApply(Rect screenBounds);
        void onCancel();
    }

    private final Listener listener;
    private final Paint dim = new Paint();
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint button = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buttonText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect selection = new Rect();
    private final Rect applyButton = new Rect();
    private final Rect cancelButton = new Rect();
    private int mode;
    private float downX, downY;
    private int startLeft, startTop, startRight, startBottom;
    private int screenWidth, screenHeight;
    private final int buttonHeight;
    private final int buttonGap;
    private final int minSide;

    public SelectionOverlayView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        float density = getResources().getDisplayMetrics().density;
        buttonHeight = Math.round(52 * density);
        buttonGap = Math.round(14 * density);
        minSide = Math.round(96 * density);

        dim.setColor(0x99000000);
        border.setColor(Color.GREEN);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(3.5f * density);
        handle.setColor(Color.WHITE);
        handle.setStyle(Paint.Style.FILL);
        text.setColor(Color.WHITE);
        text.setTextSize(16f * density);
        text.setShadowLayer(4f * density, 0, 1, Color.BLACK);
        button.setColor(0xFF176B3A);
        buttonText.setColor(Color.WHITE);
        buttonText.setTextSize(15f * density);
        buttonText.setFakeBoldText(true);
        buttonText.setTextAlign(Paint.Align.CENTER);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        screenWidth = w;
        screenHeight = h;
        if (selection.isEmpty()) {
            int side = Math.min(w, h) * 3 / 5;
            int left = (w - side) / 2;
            int top = (h - side) / 2;
            selection.set(left, top, left + side, top + side);
        }
        int totalWidth = Math.min(w - 32, Math.round(300 * getResources().getDisplayMetrics().density));
        int each = (totalWidth - buttonGap) / 2;
        int y = h - buttonHeight - Math.round(36 * getResources().getDisplayMetrics().density);
        int x = (w - totalWidth) / 2;
        applyButton.set(x, y, x + each, y + buttonHeight);
        cancelButton.set(x + each + buttonGap, y, x + totalWidth, y + buttonHeight);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(dim.getColor());
        dim.setColor(0x99000000);
        canvas.drawRect(0, 0, screenWidth, selection.top, dim);
        canvas.drawRect(0, selection.bottom, screenWidth, screenHeight, dim);
        canvas.drawRect(0, selection.top, selection.left, selection.bottom, dim);
        canvas.drawRect(selection.right, selection.top, screenWidth, selection.bottom, dim);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(0x1800FF55);
        canvas.drawRect(selection, fill);
        canvas.drawRect(selection, border);
        float radius = 10f * getResources().getDisplayMetrics().density;
        canvas.drawCircle(selection.right, selection.bottom, radius, handle);

        canvas.drawText("Подгони рамку под шахматную доску", 18,
                34 * getResources().getDisplayMetrics().density, text);
        canvas.drawText("Перетаскивай внутри · меняй размер за угол",
                18, 58 * getResources().getDisplayMetrics().density, text);

        canvas.drawRoundRect(applyButton.left, applyButton.top, applyButton.right,
                applyButton.bottom, 12, 12, button);
        canvas.drawRoundRect(cancelButton.left, cancelButton.top, cancelButton.right,
                cancelButton.bottom, 12, 12, button);
        canvas.drawText("ПРИМЕНИТЬ", applyButton.exactCenterX(),
                applyButton.centerY() + buttonText.getTextSize() * 0.35f, buttonText);
        canvas.drawText("ОТМЕНА", cancelButton.exactCenterX(),
                cancelButton.centerY() + buttonText.getTextSize() * 0.35f, buttonText);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (applyButton.contains((int) x, (int) y)) {
                    mode = 4;
                    return true;
                }
                if (cancelButton.contains((int) x, (int) y)) {
                    mode = 5;
                    return true;
                }
                downX = x;
                downY = y;
                startLeft = selection.left;
                startTop = selection.top;
                startRight = selection.right;
                startBottom = selection.bottom;
                float handleRadius = 28f * getResources().getDisplayMetrics().density;
                if (Math.hypot(x - selection.right, y - selection.bottom) <= handleRadius) {
                    mode = 3;
                } else if (selection.contains((int) x, (int) y)) {
                    mode = 2;
                } else {
                    mode = 1;
                    updateDrawnRect(x, y);
                }
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (mode == 1) {
                    updateDrawnRect(x, y);
                } else if (mode == 2) {
                    int dx = Math.round(x - downX);
                    int dy = Math.round(y - downY);
                    int width = startRight - startLeft;
                    int height = startBottom - startTop;
                    int left = clamp(startLeft + dx, 0, screenWidth - width);
                    int top = clamp(startTop + dy, 0, screenHeight - height);
                    selection.set(left, top, left + width, top + height);
                } else if (mode == 3) {
                    int side = Math.max(minSide,
                            Math.max(Math.round(x - startLeft), Math.round(y - startTop)));
                    side = Math.min(side, Math.min(screenWidth - startLeft, screenHeight - startTop));
                    selection.set(startLeft, startTop, startLeft + side, startTop + side);
                }
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
                if (mode == 4) {
                    if (listener != null && selection.width() >= minSide) {
                        listener.onApply(new Rect(selection));
                    }
                } else if (mode == 5) {
                    if (listener != null) listener.onCancel();
                }
                mode = 0;
                invalidate();
                return true;

            case MotionEvent.ACTION_CANCEL:
                mode = 0;
                return true;
        }
        return true;
    }

    private void updateDrawnRect(float x, float y) {
        int side = Math.max(minSide, Math.max(Math.abs(Math.round(x - downX)),
                Math.abs(Math.round(y - downY))));
        int left = x >= downX ? Math.round(downX) : Math.round(downX - side);
        int top = y >= downY ? Math.round(downY) : Math.round(downY - side);
        left = clamp(left, 0, Math.max(0, screenWidth - side));
        top = clamp(top, 0, Math.max(0, screenHeight - side));
        side = Math.min(side, Math.min(screenWidth - left, screenHeight - top));
        selection.set(left, top, left + side, top + side);
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
