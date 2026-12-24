package com.mmhy.metrocalc;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/**
 * Strict orthogonal grid. Cells stretch to fill the available width and height
 * independently, so the mosaic adapts to any screen aspect ratio without
 * leftover blank space. No rounded corners, shadows, gradients or borders.
 */
public class MetroGridLayout extends ViewGroup {

    private int numColumns = 4;
    private int numRows = 6;
    private int cellGap;
    private boolean squareCells;
    /** Caps cell height at usableHeight * ratio in square mode (0 = no cap). */
    private float maxCellHeightRatio = 0f;
    /** Overrides cell height with a fixed dimension when set (0 = auto). */
    private int cellFixedHeight = 0;
    private int cellWidth;
    private int cellHeight;
    private int offsetX;
    private int offsetY;

    public MetroGridLayout(Context context) {
        this(context, null);
    }

    public MetroGridLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MetroGridLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MetroGridLayout);
        numColumns = a.getInt(R.styleable.MetroGridLayout_numColumns, 4);
        numRows = a.getInt(R.styleable.MetroGridLayout_numRows, 6);
        cellGap = a.getDimensionPixelSize(R.styleable.MetroGridLayout_cellGap, 0);
        squareCells = a.getBoolean(R.styleable.MetroGridLayout_squareCells, false);
        maxCellHeightRatio = a.getFloat(R.styleable.MetroGridLayout_maxCellHeightRatio, 0f);
        cellFixedHeight = a.getDimensionPixelSize(R.styleable.MetroGridLayout_cellFixedHeight, 0);
        a.recycle();
        setWillNotDraw(true);
    }

    public static class LayoutParams extends ViewGroup.LayoutParams {
        public int col;
        public int row;
        public int colSpan = 1;
        public int rowSpan = 1;

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = c.obtainStyledAttributes(attrs, R.styleable.MetroGridLayout_Layout);
            col = a.getInt(R.styleable.MetroGridLayout_Layout_layout_col, 0);
            row = a.getInt(R.styleable.MetroGridLayout_Layout_layout_row, 0);
            colSpan = Math.max(1, a.getInt(R.styleable.MetroGridLayout_Layout_layout_colSpan, 1));
            rowSpan = Math.max(1, a.getInt(R.styleable.MetroGridLayout_Layout_layout_rowSpan, 1));
            a.recycle();
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source);
            if (source instanceof LayoutParams) {
                LayoutParams lp = (LayoutParams) source;
                col = lp.col;
                row = lp.row;
                colSpan = lp.colSpan;
                rowSpan = lp.rowSpan;
            }
        }

        public LayoutParams(int width, int height) {
            super(width, height);
        }
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        return new LayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof LayoutParams;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);
        int usableWidth = Math.max(0, widthSize - getPaddingLeft() - getPaddingRight());
        int usableHeight = Math.max(0, heightSize - getPaddingTop() - getPaddingBottom());

        cellWidth = Math.max(1, (usableWidth - (numColumns - 1) * cellGap) / numColumns);
        // Fixed height wins: landscape uses an explicit key height so the grid
        // can never crowd out the display area on short screens.
        if (cellFixedHeight > 0) {
            cellHeight = cellFixedHeight;
        } else if (squareCells) {
            // Otherwise square mode derives height from width so every tile is
            // a square regardless of how tall the screen is; the parent gives
            // leftover vertical space to the display area.
            cellHeight = cellWidth;
            if (maxCellHeightRatio > 0f) {
                int capped = Math.round(usableHeight * maxCellHeightRatio);
                cellHeight = Math.min(cellHeight, Math.max(1, capped));
            }
        } else {
            cellHeight = Math.max(1, (usableHeight - (numRows - 1) * cellGap) / numRows);
        }

        int gridWidth = numColumns * cellWidth + (numColumns - 1) * cellGap;
        int gridHeight = numRows * cellHeight + (numRows - 1) * cellGap;
        offsetX = getPaddingLeft() + Math.max(0, (usableWidth - gridWidth) / 2);
        // In square mode the view's measured height equals the grid height, so
        // there is no spare vertical room to center within; align to the top.
        offsetY = getPaddingTop() + (squareCells ? 0 : Math.max(0, (usableHeight - gridHeight) / 2));

        int finalHeight;
        if (squareCells || cellFixedHeight > 0) {
            // Auto-sized grids must report their actual content height, or the
            // weighted display sibling above them in the page gets zero space.
            finalHeight = gridHeight + getPaddingTop() + getPaddingBottom();
        } else {
            finalHeight = heightSize;
        }
        setMeasuredDimension(resolveSize(widthSize, widthMeasureSpec),
                resolveSize(finalHeight, heightMeasureSpec));

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int childWidth = lp.colSpan * cellWidth + (lp.colSpan - 1) * cellGap;
            int childHeight = lp.rowSpan * cellHeight + (lp.rowSpan - 1) * cellGap;
            child.measure(MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(childHeight, MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int left = offsetX + lp.col * (cellWidth + cellGap);
            int top = offsetY + lp.row * (cellHeight + cellGap);
            int width = lp.colSpan * cellWidth + (lp.colSpan - 1) * cellGap;
            int height = lp.rowSpan * cellHeight + (lp.rowSpan - 1) * cellGap;
            child.layout(left, top, left + width, top + height);
        }
    }
}
