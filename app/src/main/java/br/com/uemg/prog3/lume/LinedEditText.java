package br.com.uemg.prog3.lume;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatEditText;

// EditText com linhas de caderno pautado alinhadas ao texto
public class LinedEditText extends AppCompatEditText {

    private final Paint linePaint = new Paint();
    private final Rect bounds = new Rect();

    public LinedEditText(Context context, AttributeSet attrs) {
        super(context, attrs);
        linePaint.setColor(0x669C7B3C);
        linePaint.setStrokeWidth(getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // Baseline da primeira linha; as demais seguem o altura de linha
        int baseline = getLineBounds(0, bounds);
        int step = getLineHeight();
        int offset = Math.round(4 * getResources().getDisplayMetrics().density);
        for (int y = baseline + offset; y < getHeight(); y += step) {
            canvas.drawLine(getPaddingLeft(), y, getWidth() - getPaddingRight(), y, linePaint);
        }
        super.onDraw(canvas);
    }
}
