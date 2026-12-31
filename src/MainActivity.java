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
    static final int BG=0xff101116, PANEL=0xff24252e, WHITE=0xfffaf9ff,
        MUTED=0xffc0becf, MINT=0xff86f5cb, RED=0xffffa4ad;
    static final int ACCESS=1, TRASH=2;
    final ExecutorService loader = Executors.newFixedThreadPool(2);
    // Serialize large decodes so the two visible cards never compete for decode memory.
    final ExecutorService originals = Executors.newSingleThreadExecutor();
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
        t.setPadding(dp(12),dp(6),dp(12),dp(6));
        t.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x30000000),rounded(color,28),null));
        t.setMinHeight(dp(48));
        t.setFocusable(true);
        t.setOnClickListener(v -> action.run());
        return t;
    }
    void clear() {
        generation++;
        moving=false;
        front=next=null;
        stage=null;
        root.removeAllViews();
    }
    void addAction(TextView button) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(9);
        button.setMinHeight(dp(54));
        root.addView(button,lp);
    }
    void fill(View view) {
        root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
    }
    void message(String title, String body, String action, Runnable run) {
        clear();
        LinearLayout box = row();
        box.setOrientation(LinearLayout.VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.mark);
        box.addView(icon,dp(86),dp(86));
        box.addView(label(title,28,WHITE));
        TextView description=label(body,16,MUTED);
        description.setLineSpacing(dp(3),1);
        description.setMaxWidth(dp(320));
        box.addView(description);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(box);
        fill(scroll);
        if (run!=null) addAction(button(action,MINT,run));
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("sorting",MODE_PRIVATE);
        deck.kept.addAll(prefs.getStringSet("kept",Collections.emptySet()));
        root = row();
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        root.setOnApplyWindowInsetsListener((v,w) -> {
            Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left+dp(16),i.top+dp(4),i.right+dp(16),i.bottom+dp(14));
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
        message("Fliqup","Swipe right to keep. Swipe left to review.\n\nYour photos stay on this device. Android asks before moving anything to trash.",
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
        cache.evictAll();
        super.onStop();
    }
    void save() {
        prefs.edit().putStringSet("kept",new HashSet<>(deck.kept)).apply();
    }
    @Override public void onDestroy() {
        generation++;
        loader.shutdownNow();
        originals.shutdownNow();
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
    final android.util.LruCache<String,Bitmap> cache=new android.util.LruCache<String,Bitmap>(16*1024*1024) {
        protected int sizeOf(String key,Bitmap value) { return value.getAllocationByteCount(); }
    };
    // Each card owns its requests. Ignore late results after rotation, undo or a swipe.
    final class CardPhoto extends ImageView {
        final String key;
        Future<?> thumbnail, original;
        int request;
        boolean sharp;

        CardPhoto(String key) {
            super(MainActivity.this);
            this.key=key;
            setScaleType(ScaleType.FIT_CENTER);
            setContentDescription("Current photo");
        }

        void cancelLoads() {
            request++;
            if (thumbnail!=null) thumbnail.cancel(false);
            if (original!=null) original.cancel(false);
        }

        @Override protected void onDetachedFromWindow() {
            cancelLoads();
            super.onDetachedFromWindow();
        }

        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            super.onSizeChanged(w,h,oldW,oldH);
            cancelLoads();
            if (w<=0 || h<=0 || originals.isShutdown()) return;
            int ticket=request;
            int token=generation;
            String id=w+"x"+h+":"+key;
            Bitmap cached=cache.get(id);
            if (cached!=null) {
                sharp=true;
                setImageBitmap(cached);
                return;
            }
            if (!sharp) {
                thumbnail=loader.submit(() -> {
                    try {
                        Bitmap quick=getContentResolver().loadThumbnail(uri(key),new Size(512,512),null);
                        runOnUiThread(() -> {
                            if (ticket==request && token==generation && !sharp) setImageBitmap(quick);
                        });
                    } catch (Exception ignored) {
                        // A missing system thumbnail does not imply the original is unreadable.
                    }
                });
            }
            original=originals.submit(() -> {
                try {
                    ImageDecoder.Source source=ImageDecoder.createSource(getContentResolver(),uri(key));
                    Bitmap full=ImageDecoder.decodeBitmap(source,(decoder,info,src) -> {
                        Size size=info.getSize();
                        PreviewSize target=new PreviewSize(size.getWidth(),size.getHeight(),w,h);
                        decoder.setTargetSize(target.width,target.height);
                    });
                    full.prepareToDraw();
                    runOnUiThread(() -> {
                        if (ticket!=request || token!=generation) return;
                        sharp=true;
                        cache.put(id,full);
                        setImageBitmap(full);
                    });
                } catch (Exception unavailable) {
                    // Keep a usable thumbnail if the original is unavailable or unsupported.
                    runOnUiThread(() -> {
                        if (ticket==request && token==generation && getDrawable()==null)
                            setImageResource(android.R.drawable.ic_dialog_alert);
                    });
                }
            });
        }
    }

    void reviewThumbnail(ImageView image,String key) {
        int size=420;
        int token=generation;
        image.setTag(key);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        String id=size+":"+key;
        Bitmap cached=cache.get(id);
        if (cached!=null) { image.setImageBitmap(cached); return; }
        loader.execute(() -> {
            if (generation!=token) return;
            try {
                Bitmap bitmap=getContentResolver().loadThumbnail(uri(key),new Size(size,size),null);
                if (generation==token) cache.put(id,bitmap);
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
                addAction(button("Select more photos",PANEL,() -> requestPermissions(permissions(),ACCESS)));
            if (!deck.kept.isEmpty()) addAction(button("Sort kept photos again",PANEL,() -> {
                deck.kept.clear();
                save();
                load();
            }));
            if (deck.index>0) addAction(button("Undo last swipe",PANEL,this::undo));
            return;
        }
        clear();
        LinearLayout header=row();
        ImageView mark=new ImageView(this);
        mark.setImageResource(R.drawable.mark);
        header.addView(mark,dp(31),dp(31));
        TextView title=label("Fliqup",25,WHITE);
        title.setLetterSpacing(-.04f);
        header.addView(title);
        header.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        reviewButton=button("",PANEL,() -> { if (!moving) review(); });
        icon(reviewButton,R.drawable.review,WHITE);
        header.addView(reviewButton);
        root.addView(header,-1,dp(70));

        stage=new FrameLayout(this);
        stage.setClipChildren(false);
        fill(stage);
        LinearLayout status=row();
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(deck.photos.size());
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        spread(status,progress,12);
        count=label("",14,MUTED);
        count.setPadding(dp(12),0,dp(4),0);
        status.addView(count);
        root.addView(status,-1,dp(38));

        LinearLayout actions=row();
        undoButton=button("",PANEL,() -> { if (!moving) undo(); });
        undoButton.setContentDescription("Undo last swipe");
        undoButton.setPadding(dp(17),0,dp(17),0);
        icon(undoButton,R.drawable.undo,WHITE);
        actions.addView(undoButton,dp(56),dp(56));
        actions.addView(new Space(this),dp(6),1);
        TextView trash=button("Trash",0xff42252e,() -> choose(false));
        trash.setTextColor(RED);
        icon(trash,R.drawable.trash,RED);
        centerAction(trash);
        spread(actions,trash,56);
        TextView keep=button("Keep",MINT,() -> choose(true));
        icon(keep,R.drawable.keep,BG);
        centerAction(keep);
        spread(actions,keep,56);
        root.addView(actions);

        front=new Card(key);
        stage.addView(front);
        prepareNext();
    }

    FrameLayout stage;
    Card front, next;
    TextView count, reviewButton, undoButton;
    ProgressBar progress;
    boolean moving;

    void icon(TextView button,int resource,int tint) {
        android.graphics.drawable.Drawable glyph=getDrawable(resource).mutate();
        glyph.setTint(tint);
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(glyph,null,null,null);
        button.setCompoundDrawablePadding(button==undoButton ? 0 : dp(6));
    }
    void centerAction(TextView button) {
        button.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int width=button.getCompoundDrawablesRelative()[0].getIntrinsicWidth()
                    +button.getCompoundDrawablePadding()
                    +Math.round(button.getPaint().measureText(button.getText().toString()));
            int padding=Math.max(0,(r-l-width)/2);
            button.setPaddingRelative(padding,0,padding,0);
        });
    }
    void updateStatus() {
        int i=deck.index;
        count.setText((i+1)+" / "+deck.photos.size());
        progress.setProgress(i,true);
        reviewButton.setText("Review  "+deck.pending.size());
        reviewButton.setEnabled(!deck.pending.isEmpty());
        reviewButton.setAlpha(reviewButton.isEnabled() ? 1f : .64f);
        undoButton.setEnabled(i>0);
        undoButton.setAlpha(i>0 ? 1f : .5f);
    }
    void prepareNext() {
        updateStatus();
        int i=deck.index;
        next=null;
        if (i+1<deck.photos.size()) {
            next=new Card(deck.photos.get(i+1));
            next.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            next.reveal(0);
            stage.addView(next,0);
        }
    }

    class Card extends FrameLayout {
        final TextView keepBadge, trashBadge;
        float start;
        boolean dragging;

        Card(String key) {
            super(MainActivity.this);
            setBackground(rounded(0xff191a20,22));
            setClipToOutline(true);
            addView(new CardPhoto(key),-1,-1);
            keepBadge=badge("Keep",MINT,Gravity.LEFT,R.drawable.keep);
            trashBadge=badge("Trash",RED,Gravity.RIGHT,R.drawable.trash);
        }
        TextView badge(String text,int color,int edge,int glyph) {
            TextView badge=label(text,20,BG);
            badge.setBackground(rounded(color,24));
            icon(badge,glyph,BG);
            badge.setPadding(dp(16),dp(9),dp(18),dp(9));
            badge.setAlpha(0);
            LayoutParams lp=new LayoutParams(-2,-2,Gravity.TOP|edge);
            lp.setMargins(dp(18),dp(22),dp(18),0);
            addView(badge,lp);
            return badge;
        }
        void reveal(float amount) {
            setScaleX(.95f+.05f*amount);
            setScaleY(getScaleX());
            setAlpha(.5f+.5f*amount);
        }
        void settle() {
            dragging=false;
            animate().translationX(0).rotation(0).setDuration(185)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            keepBadge.animate().alpha(0).setDuration(100);
            trashBadge.animate().alpha(0).setDuration(100);
            if (next!=null) next.animate().scaleX(.95f).scaleY(.95f).alpha(.5f).setDuration(185);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (moving || this!=front) return false;
            float x=event.getRawX();
            float threshold=getWidth()*.24f;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    animate().cancel();
                    keepBadge.animate().cancel();
                    trashBadge.animate().cancel();
                    if (next!=null) next.animate().cancel();
                    start=x-getTranslationX();
                    dragging=true;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging) break;
                    float dx=x-start;
                    setTranslationX(dx);
                    setRotation(dx/getWidth()*10);
                    float amount=Math.min(1,Math.abs(dx)/threshold);
                    keepBadge.setAlpha(dx>0 ? amount : 0);
                    trashBadge.setAlpha(dx<0 ? amount : 0);
                    if (next!=null) next.reveal(amount);
                    break;
                case MotionEvent.ACTION_UP:
                    if (dragging && Math.abs(x-start)>threshold) choose(x>start);
                    else settle();
                    break;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    settle();
                    break;
            }
            return true;
        }
    }
    void choose(boolean keep) {
        if (moving || front==null) return;
        moving=true;
        Card outgoing=front;
        outgoing.animate().cancel();
        TextView badge=keep ? outgoing.keepBadge : outgoing.trashBadge;
        badge.animate().alpha(1).setDuration(70);
        if (next!=null) next.animate().alpha(1).scaleX(1).scaleY(1).setDuration(165);
        int sign=keep ? 1 : -1;
        int token=generation;
        outgoing.animate().translationX(sign*stage.getWidth()*1.22f).rotation(sign*13)
                .setInterpolator(new android.view.animation.AccelerateInterpolator(.8f))
                .setDuration(outgoing.dragging ? 165 : 215).withEndAction(() -> {
                    if (generation!=token) return;
                    moving=false;
                    deck.swipe(keep);
                    if (deck.pending.size()>=100) { review(); return; }
                    if (next==null) { show(); return; }
                    stage.removeView(outgoing);
                    front=next;
                    front.animate().cancel();
                    front.reveal(1);
                    front.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                    prepareNext();
                }).start();
    }
    void undo() {
        if (deck.index==0 || moving) return;
        boolean fromRight=deck.kept.contains(deck.photos.get(deck.index-1));
        deck.undo();
        if (front==null) { show(); return; }
        if (next!=null) stage.removeView(next);
        next=front;
        front=new Card(deck.current());
        stage.addView(front);
        int direction=fromRight ? 1 : -1;
        front.setTranslationX(stage.getWidth()*direction);
        front.setRotation(10*direction);
        next.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        next.animate().scaleX(.95f).scaleY(.95f).alpha(.5f).setDuration(180);
        moving=true;
        int token=generation;
        front.animate().translationX(0).rotation(0).setDuration(210)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .withEndAction(() -> { if (token==generation) moving=false; }).start();
        updateStatus();

    }
    class ReviewTile extends LinearLayout {
        final ImageView photo;

        ReviewTile() {
            super(MainActivity.this);
            setOrientation(VERTICAL);
            setBackground(rounded(PANEL,14));
            setClipToOutline(true);
            photo=new ImageView(MainActivity.this);
            addView(photo,-1,dp(116));

            LinearLayout action=row();
            action.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            ImageView arrow=new ImageView(MainActivity.this);
            arrow.setImageResource(R.drawable.undo);
            arrow.setColorFilter(MINT);
            action.addView(arrow,dp(18),dp(18));
            TextView restore=label("Restore",14,MINT);
            restore.setTypeface(Typeface.DEFAULT_BOLD);
            restore.setMinHeight(dp(38));
            action.addView(restore);
            addView(action,-1,-2);
        }
    }

    void review() {
        if (deck.pending.isEmpty()) { show(); return; }
        reviewing=true;
        clear();
        List<String> keys=new ArrayList<>(deck.pending);
        TextView title=label("Review trash · "+keys.size(),23,WHITE);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(title);
        root.addView(label("Tap Restore to keep a photo.",15,MUTED));
        GridView grid=new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(Math.max(104,92*getResources().getConfiguration().fontScale)));
        grid.setPadding(0,dp(10),0,dp(10));
        grid.setHorizontalSpacing(dp(8));
        grid.setVerticalSpacing(dp(8));
        grid.setAdapter(new BaseAdapter() {
            public int getCount() { return keys.size(); }
            public String getItem(int i) { return keys.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i,View old,ViewGroup parent) {
                ReviewTile tile=old==null ? new ReviewTile() : (ReviewTile)old;
                tile.setContentDescription("Restore photo "+(i+1)+" of "+keys.size());
                tile.photo.setImageDrawable(null);
                reviewThumbnail(tile.photo,getItem(i));
                return tile;
            }
        });
        fill(grid);
        TextView move=button("Move "+keys.size()+" to trash",RED,this::trash);
        addAction(move);
        TextView back=button("",PANEL,() -> {
            if (deck.current()==null || deck.pending.size()>=100) undo();
            else show();
        });
        back.setText(deck.current()==null || keys.size()>=100 ? "Undo last swipe" : "Continue sorting");
        addAction(back);
        grid.setOnItemClickListener((p,v,i,id) -> {
            deck.restore(keys.remove(i));
            if (keys.isEmpty()) {
                show();
                return;
            }
            ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
            title.setText("Review trash · "+keys.size());
            move.setText("Move "+keys.size()+" to trash");
            if (deck.current()!=null) back.setText("Continue sorting");
        });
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
