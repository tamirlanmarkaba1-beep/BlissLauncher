package net.kdt.pojavlaunch.mug;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import net.kdt.pojavlaunch.mug.core.Http;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Фоновые задачи и картинки. */
public final class Bg {
    public interface Task<T> {
        T run() throws Exception;
    }

    public interface Done<T> {
        void done(T result, Exception error);
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    /** Установки идут по одной, чтобы не портить mug.json. */
    private static final ExecutorService SERIAL = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> IMAGES = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };

    private Bg() {}

    public static <T> void call(Task<T> task, Done<T> done) {
        submit(POOL, task, done);
    }

    public static <T> void install(Task<T> task, Done<T> done) {
        submit(SERIAL, task, done);
    }

    private static <T> void submit(ExecutorService where, Task<T> task, Done<T> done) {
        where.execute(() -> {
            T result = null;
            Exception error = null;
            try {
                result = task.run();
            } catch (Exception e) {
                error = e;
            } catch (OutOfMemoryError e) {
                error = new Exception("Не хватило памяти", e);
            }
            final T r = result;
            final Exception x = error;
            MAIN.post(() -> done.done(r, x));
        });
    }

    public static void image(String url, ImageView view) {
        view.setTag(url);
        if (url == null || url.isEmpty()) return;
        Bitmap cached = IMAGES.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        call(() -> {
            byte[] data = new Http().getBytes(url, 4 * 1024 * 1024);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            o.inSampleSize = 1;
            while (o.outWidth / (o.inSampleSize * 2) >= 128) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o);
        }, (bitmap, error) -> {
            if (bitmap == null) return;
            IMAGES.put(url, bitmap);
            if (url.equals(view.getTag())) view.setImageBitmap(bitmap);
        });
    }
}
