package org.localcampus.desk;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/** A scalable, locally drawn lakeside; no remote images, device data or animation. */
final class Scenery extends View {
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private LinearGradient sky;

    Scenery(Context context) { super(context); }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        if (h > 0) sky = new LinearGradient(0, 0, 0, h,
                new int[]{0xffc7e8eb, 0xfff6f5df, 0xfff7deaa, 0xff89c8bd, 0xff247372},
                new float[]{0, .42f, .61f, .64f, 1}, Shader.TileMode.CLAMP);
    }

    private void fill(Canvas c, int color) {
        brush.setColor(color);
        c.drawPath(path, brush);
        path.reset();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float u = Math.min(w, h) / 500f;
        brush.setShader(sky);
        c.drawRect(0, 0, w, h, brush);
        brush.setShader(null);
        brush.setColor(0x44fffbe0);
        c.drawCircle(w * .77f, h * .48f, 53 * u, brush);
        brush.setColor(0xffffc37d);
        c.drawCircle(w * .77f, h * .48f, 37 * u, brush);
        for (int n = 0; n < 3; n++) {
            float x = w * .68f + u * n * 19, y = h * .34f + u * (n == 1 ? -9 : n * 4);
            path.moveTo(x - 6*u, y); path.quadTo(x - 2*u,y, x,y + 2*u);
            path.quadTo(x + 2*u,y - 2*u, x + 8*u,y - 2*u);
            path.quadTo(x + 3*u,y, x,y + 4*u); path.close(); fill(c, 0xff426865);
        }
        c.save();
        c.scale(w / 1000f, h / 600f);
        path.moveTo(0, 282); path.cubicTo(135, 259, 159, 350, 285, 319);
        path.cubicTo(459, 265, 510, 366, 661, 329); path.cubicTo(825, 300, 911, 281, 1000, 263);
        path.lineTo(1000, 372); path.lineTo(0, 372); path.close(); fill(c, 0xffadd3bf);
        path.moveTo(0, 252); path.cubicTo(119, 264, 250, 359, 370, 339);
        path.cubicTo(525, 322, 582, 385, 800, 341); path.lineTo(1000, 301);
        path.lineTo(1000, 376); path.lineTo(0, 376); path.close(); fill(c, 0xff6cae9e);
        path.moveTo(1000, 295); path.cubicTo(908, 273, 790, 377, 576, 377);
        path.lineTo(1000, 390); path.close(); fill(c, 0xff408b80);
        path.moveTo(0, 323); path.cubicTo(172, 313, 261, 397, 432, 399);
        path.lineTo(0, 410); path.close(); fill(c, 0xff317a73);
        c.restore();
        for (int n = 0; n < 24; n++) {
            float x = (.77f + .08f * (float)Math.sin(n * 1.6)) * w;
            float y = (.656f + .009f * n) * h;
            brush.setColor(0x70ffecbe);
            c.drawRoundRect(x - u * (24 + n%5), y, x + u * (24 + n%5), y + 1.6f*u, u, u, brush);
        }
        c.save(); c.translate(.16f*w, .626f*h); c.scale(u, u);
        for (int i = -4; i <= 4; i++) {
            float x = i * 16, y = -26 - (i*i % 5)*5;
            brush.setColor(0xff326d61); c.drawRoundRect(x - 8, y, x + 8, 0, 8, 8, brush);
        }
        brush.setColor(0xffffeed0); c.drawRect(-47, -32, 47, 0, brush);
        brush.setColor(0xffe5895e); c.drawRect(-49,-36,49,-30,brush);
        for (int i = -4; i<=4; i++) {
            brush.setColor(0xff539790); c.drawRect(i*10 - 2, -24, i*10 + 2, -15, brush);
        }
        brush.setColor(0xfffff8e1); c.drawRect(-12,-54,12,0,brush);
        path.moveTo(-17,-53); path.lineTo(0,-67); path.lineTo(17,-53); path.close(); fill(c,0xffbf6649);
        brush.setColor(0xff32776e); c.drawCircle(0,-41,6,brush); c.drawRect(-5,-17,5,0,brush);
        brush.setColor(0xfffffbdf); brush.setStrokeWidth(1.5f); c.drawLine(0,-41,0,-45,brush); c.drawLine(0,-41,3,-40,brush);
        brush.setColor(0xff317a73); c.drawRoundRect(-83, -7, 85, 7, 7, 7, brush);
        c.restore();
        c.save(); c.scale(w/1000f, h/600f);
        path.moveTo(0,450); path.cubicTo(210, 449, 410, 605, 1000, 450);
        path.lineTo(1000,600); path.lineTo(0,600); path.close(); fill(c,0xff246662);
        path.moveTo(0,493); path.cubicTo(230,553,680,586,1000,493);
        path.lineTo(1000,600); path.lineTo(0,600); path.close(); fill(c,0xff174e50);
        c.restore();
    }
}
