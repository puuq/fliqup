package com.quupstudios.fliqup;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final int BG=0xff14131d, PANEL=0xff272633, WHITE=0xfffaf9ff,
        MUTED=0xffc0becf, MINT=0xff89f3c8, RED=0xffffa49f, LILAC=0xffc6b6ff;
    static final int ACCESS=1, TRASH=2;
    final ExecutorService loader = Executors.newFixedThreadPool(2);
    final Deck deck = new Deck();
    LinearLayout root;
    SharedPreferences prefs;
    volatile int generation;
    boolean confirming, reviewing, loading;

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        return r;
    }
    void spread(LinearLayout r, View v, int height) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,dp(height),1);
        lp.setMargins(dp(3),0,dp(3),0);
        r.addView(v,lp);
    }
    GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    TextView label(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(4),dp(6),dp(4),dp(6));
        if (size >= 20) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    TextView button(String s, int color, Runnable action) {
        TextView t = label(s,16,color==PANEL ? WHITE : BG);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setBackground(rounded(color,28));
        t.setMinHeight(dp(48));
        t.setFocusable(true);
        t.setOnClickListener(v -> action.run());
        return t;
    }
    void clear() {
        generation++;
        root.removeAllViews();
    }
    void fill(View view) {
        root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
    }
    void message(String title, String body, String action, Runnable run) {
        clear();
        LinearLayout box = row();
        box.setOrientation(LinearLayout.VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(getApplicationInfo().icon);
        box.addView(icon,dp(86),dp(86));
        box.addView(label(title,28,WHITE));
        box.addView(label(body,16,MUTED));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(box);
        fill(scroll);
        if (run!=null) root.addView(button(action,MINT,run));
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("sorting",MODE_PRIVATE);
        deck.kept.addAll(prefs.getStringSet("kept",Collections.emptySet()));
        root = row();
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v,w) -> {
            Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left+dp(16),i.top+dp(8),i.right+dp(16),i.bottom+dp(12));
            return w;
        });
        setContentView(root);
        if (allowed()) load();
        else welcome(false);
    }
    String[] permissions() {
        if (Build.VERSION.SDK_INT>=34) return new String[]{"android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"};
        return new String[]{Build.VERSION.SDK_INT>=33 ? "android.permission.READ_MEDIA_IMAGES"
                : "android.permission.READ_EXTERNAL_STORAGE"};
    }
    boolean allowed() {
        for (String p : permissions()) if (checkSelfPermission(p)==0) return true;
        return false;
    }
    void welcome(boolean denied) {
        message("Fliqup","Swipe right to keep a photo. Swipe left to set it aside for review.\n\nOnly Android can confirm the move to trash. Your photos stay on this device.",
                denied ? "Open photo permissions" : "Choose photo access", () -> {
                    if (denied) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:"+getPackageName())));
                    else requestPermissions(permissions(),ACCESS);
                });
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] results) {
        if (allowed()) load();
        else welcome(true);
    }
    @Override public void onRestart() {
        super.onRestart();
        if (confirming || loading) return;
        if (!allowed()) welcome(false);
        else if (deck.photos.isEmpty()) load();
        else if (reviewing) review();
        else show();
    }
    @Override public void onStop() {
        save();
        super.onStop();
    }
    void save() {
        prefs.edit().putStringSet("kept",new HashSet<>(deck.kept)).apply();
    }
    @Override public void onDestroy() {
        generation++;
        loader.shutdownNow();
        super.onDestroy();
    }

    // Include date added so a reused MediaStore ID is less likely to inherit a keep.
    Uri uri(String key) { return Uri.parse(key.substring(0,key.lastIndexOf('#'))); }
    void load() {
        loading=true;
        reviewing=false;
        message("Fliqup","Finding your photos…","",null);
        Set<String> skipped = new HashSet<>(deck.kept);
        loader.execute(() -> {
            List<String> found = new ArrayList<>();
            try (Cursor c = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    new String[]{"_id","volume_name","date_added"},null,null,"date_added DESC, _id DESC")) {
                if (c==null) throw new IllegalStateException();
                while (c.moveToNext()) {
                    Uri base = MediaStore.Images.Media.getContentUri(c.getString(1));
                    String key = ContentUris.withAppendedId(base,c.getLong(0))+"#"+c.getLong(2);
                    if (!skipped.contains(key)) found.add(key);
                }
            } catch (RuntimeException e) {
                runOnUiThread(() -> {
                    loading=false;
                    message("Can’t read photos","Check your photo permissions and try again.","Try again",this::load);
                });
                return;
            }
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                loading=false;
                deck.photos.clear();
                deck.photos.addAll(found);
                deck.pending.clear();
                deck.index=0;
                show();
            });
        });
    }
    void preview(ImageView image,String key,int size) {
        int token=generation;
        image.setTag(key);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        loader.execute(() -> {
            if (generation!=token) return;
            try {
                Bitmap bitmap=getContentResolver().loadThumbnail(uri(key),new Size(size,size),null);
                runOnUiThread(() -> {
                    if (generation==token && key.equals(image.getTag())) image.setImageBitmap(bitmap);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (generation==token && key.equals(image.getTag()))
                        image.setImageResource(android.R.drawable.ic_dialog_alert);
                });
            }
        });
    }
    void show() {
        reviewing=false;
        String key=deck.current();
        if (key==null) {
            if (!deck.pending.isEmpty()) { review(); return; }
            message("All caught up","No more unsorted photos in your selection.","Check for new photos",this::load);
            if (Build.VERSION.SDK_INT>=34 && checkSelfPermission(permissions()[0])!=0)
                root.addView(button("Select more photos",PANEL,() -> requestPermissions(permissions(),ACCESS)));
            if (!deck.kept.isEmpty()) root.addView(button("Sort kept photos again",PANEL,() -> {
                deck.kept.clear();
                save();
                load();
            }));
            if (deck.index>0) root.addView(button("Undo last swipe",PANEL,this::undo));
            return;
        }
        clear();
        LinearLayout header=row();
        header.addView(label("Fliqup",23,WHITE));
        header.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        header.addView(label((deck.index+1)+" / "+deck.photos.size(),15,LILAC));
        root.addView(header,-1,dp(52));
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(deck.photos.size());
        bar.setProgress(deck.index);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        root.addView(bar,-1,dp(12));
        FrameLayout card=new FrameLayout(this);
        card.setBackground(rounded(PANEL,22));
        card.setClipToOutline(true);
        ImageView image=new ImageView(this);
        image.setContentDescription("Current photo");
        card.addView(image,-1,-1);
        preview(image,key,1440);
        TextView stamp=label("",24,BG);
        stamp.setPadding(dp(20),dp(10),dp(20),dp(10));
        stamp.setAlpha(0);
        card.addView(stamp,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        fill(card);
        card.setOnTouchListener(new View.OnTouchListener() {
            float start;
            public boolean onTouch(View v,MotionEvent event) {
                float x=event.getRawX();
                if (event.getActionMasked()==MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    start=x-v.getTranslationX();
                    return true;
                }
                float dx=x-start;
                float threshold=v.getWidth()*.24f;
                if (event.getActionMasked()==MotionEvent.ACTION_MOVE) {
                    v.setTranslationX(dx);
                    v.setRotation(dx/v.getWidth()*12);
                    stamp.setText(dx>0 ? "KEEP" : "TRASH");
                    stamp.setBackground(rounded(dx>0 ? MINT : RED,12));
                    stamp.setAlpha(Math.min(1,Math.abs(dx)/threshold));
                } else if (event.getActionMasked()==MotionEvent.ACTION_UP && Math.abs(dx)>threshold) {
                    choose(dx>0);
                } else if (event.getActionMasked()!=MotionEvent.ACTION_POINTER_DOWN) {
                    stamp.setAlpha(0);
                    v.animate().translationX(0).rotation(0).setDuration(150);
                }
                return true;
            }
        });
        root.addView(label("Swipe or tap to sort",14,MUTED));
        LinearLayout actions=row();
        spread(actions,button("←  Trash",RED,() -> choose(false)),54);
        spread(actions,button("Keep  →",MINT,() -> choose(true)),54);
        root.addView(actions);
        root.addView(new Space(this),1,dp(8));
        LinearLayout footer=row();
        TextView undo=button("↶  Undo",PANEL,this::undo);
        undo.setEnabled(deck.index>0);
        undo.setAlpha(deck.index>0 ? 1 : .45f);
        spread(footer,undo,48);
        TextView review=button("Review ("+deck.pending.size()+")",PANEL,this::review);
        review.setEnabled(!deck.pending.isEmpty());
        review.setAlpha(deck.pending.isEmpty() ? .45f : 1);
        spread(footer,review,48);
        root.addView(footer);
    }
    void choose(boolean keep) {
        deck.swipe(keep);
        if (deck.pending.size()>=100) review();
        else show();
    }
    void undo() {
        deck.undo();
        show();
    }
    void review() {
        if (deck.pending.isEmpty()) { show(); return; }
        reviewing=true;
        clear();
        List<String> keys=new ArrayList<>(deck.pending);
        root.addView(label("Review trash · "+keys.size(),23,WHITE));
        root.addView(label("Tap a photo to keep it instead.",15,MUTED));
        GridView grid=new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(104));
        grid.setHorizontalSpacing(dp(5));
        grid.setVerticalSpacing(dp(5));
        grid.setAdapter(new BaseAdapter() {
            public int getCount() { return keys.size(); }
            public String getItem(int i) { return keys.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i,View old,ViewGroup parent) {
                ImageView img=old==null ? new ImageView(MainActivity.this) : (ImageView)old;
                img.setLayoutParams(new AbsListView.LayoutParams(-1,dp(132)));
                img.setBackground(rounded(PANEL,10));
                img.setImageDrawable(null);
                img.setContentDescription("Keep photo "+(i+1));
                preview(img,getItem(i),420);
                return img;
            }
        });
        grid.setOnItemClickListener((p,v,i,id) -> {
            deck.restore(keys.get(i));
            review();
        });
        fill(grid);
        root.addView(button("Move "+keys.size()+" to trash",RED,this::trash));
        root.addView(button(deck.current()==null || keys.size()>=100 ? "Undo last swipe" : "Continue sorting",
                PANEL,() -> { if (deck.current()==null || keys.size()>=100) undo(); else show(); }));
    }
    void trash() {
        if (confirming) return;
        ArrayList<Uri> photos=new ArrayList<>();
        for (String key : deck.pending) photos.add(uri(key));
        try {
            PendingIntent prompt=MediaStore.createTrashRequest(getContentResolver(),photos,true);
            confirming=true;
            startIntentSenderForResult(prompt.getIntentSender(),TRASH,null,0,0,0);
        } catch (Exception e) {
            confirming=false;
            Toast.makeText(this,"Trash unavailable. No permanent delete attempted.",Toast.LENGTH_LONG).show();
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=TRASH) return;
        confirming=false;
        if (result==RESULT_OK) {
            Toast.makeText(this,"Moved to trash",Toast.LENGTH_SHORT).show();
            save();
            load();
        } else review();
    }
}
