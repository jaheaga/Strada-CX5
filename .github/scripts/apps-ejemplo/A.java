package com.ejemplo.app;
import android.app.Activity; import android.graphics.*; import android.os.Bundle; import android.view.View; import android.widget.ImageView;
/** App inventada para las imágenes de promoción: muestra un dibujo a toda la ventana (así no se usa ninguna app ni marca real). */
public class A extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            ImageView v = new ImageView(this); v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap m = BitmapFactory.decodeStream(getAssets().open("v.png")); v.setImageBitmap(m);
            int c = m.getPixel(2, 2); getWindow().setStatusBarColor(c); getWindow().setNavigationBarColor(c);
            setTaskDescription(new android.app.ActivityManager.TaskDescription(null, null, c | 0xFF000000));
            setContentView(v);
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}
