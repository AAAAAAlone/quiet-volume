package cn.quiet.volume;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int INK=0xff0e1220, PANEL=0xff1b2235, MINT=0xffa9e5dc,
        PALE=0xfff0f4fc, MUTED=0xffb1bbd1, WARM=0xffffd49e;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int[] levels={10,25,50,100};
    private final TextView[] choices=new TextView[levels.length];
    private int level;
    private boolean players;
    private SharedPreferences prefs;
    private AudioManager audio;
    private Meter meter;
    private SeekBar slider;
    private TextView primary, state, system, mode, hint;
    private int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable bg(int color,int radius) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
    private TextView label(String s, float size, int color) {
        TextView t=new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false);
        return t;
    }
    private void style(TextView t,int fill,int fg,int radius) {
        t.setTextColor(fg);
        t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x38789da2),
                                            bg(fill,radius),null));
    }
    private TextView button(String s,float size, View.OnClickListener action) {
        TextView t=label(s,size,PALE);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setSoundEffectsEnabled(false); t.setMinHeight(dp(48)); t.setOnClickListener(action); t.setFocusable(true);
        style(t,PANEL,PALE,22);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(v,info);
                info.setClassName(Button.class.getName());
            }
        });
        return t;
    }
    private LinearLayout row() {
        LinearLayout l=new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private void add(LinearLayout parent, View v, int width, int height, float weight, int gap) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width<0?width:dp(width), height<0?height:dp(height),weight);
        if(parent.getOrientation()==LinearLayout.VERTICAL) p.topMargin=dp(gap); else p.leftMargin=dp(gap);
        parent.addView(v,p);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs=getSharedPreferences(QuietService.PREFS,MODE_PRIVATE);
        level=Gain.clamp(prefs.getInt("percent",10)); players=prefs.getBoolean("players",false);
        audio=getSystemService(AudioManager.class);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        scroll.setBackgroundColor(INK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            Insets b=i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int side=Math.max(dp(24),(v.getWidth()-dp(460))/2);
            v.setPadding(side+b.left,b.top+dp(12),side+b.right,b.bottom+dp(16));
            return i;
        });
        LinearLayout page=new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        LinearLayout bar=row();
        ImageView icon=new ImageView(this); icon.setImageResource(R.drawable.moon); icon.setColorFilter(MINT);
        add(bar,icon,27,27,0,0);
        TextView title=label(getString(R.string.title),23,PALE); title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        title.setTypeface(Typeface.DEFAULT_BOLD); add(bar,title,0,-2,1,10);
        TextView help=button(getString(R.string.help),14,v->help()); style(help,INK,MUTED,24);
        add(bar,help,84,-2,0,0); add(page,bar,-1,-2,0,0);

        meter=new Meter(); add(page,meter,-1,222,1,6);
        state=label("",14,MINT); state.setMinHeight(dp(26)); state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(page,state,-1,-2,0,0);
        LinearLayout fine=row();
        TextView minus=button("−",26,v->change(level-1)); minus.setContentDescription(getString(R.string.decrease));
        TextView plus=button("+",25,v->change(level+1)); plus.setContentDescription(getString(R.string.increase));
        add(fine,minus,48,-2,0,0);
        slider=new SeekBar(this); slider.setMax(100); slider.setMin(10); slider.setProgress(level);
        slider.setContentDescription(getString(R.string.percent));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { flush(); }
            public void onProgressChanged(SeekBar s,int p,boolean user) { if(user) change(p); }
        });
        add(fine,slider,0,54,1,0); add(fine,plus,48,-2,0,0); add(page,fine,-1,-2,0,16);
        LinearLayout presets=row();
        for(int i=0;i<levels.length;i++) {
            int n=levels[i];
            choices[i]=button(n+"%",16,v->change(n));
            add(presets,choices[i],0,-2,1,i==0?0:8);
        }
        add(page,presets,-1,-2,0,12);
        LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(bg(PANEL,24)); card.setPadding(dp(18),dp(16),dp(18),dp(16));
        LinearLayout line=row();
        system=label("",16,PALE); system.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        add(line,system,0,-2,1,0);
        mode=button("",14,v->chooseMode()); style(mode,0xff29354b,MINT,18);
        add(line,mode,106,-2,0,6); add(card,line,-1,-2,0,0);
        hint=label("",14,MUTED); hint.setGravity(Gravity.START); hint.setLineSpacing(dp(3),1);
        add(card,hint,-1,-2,0,9);
        add(page,card,-1,-2,0,24);
        primary=button("",18,v->toggle()); primary.setMinHeight(dp(62));
        add(page,primary,-1,-2,0,20);
        setContentView(scroll); render();
    }
    private void help() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.guide))
            .setMessage(getString(R.string.instructions))
            .setNeutralButton(R.string.privacy,(dialog,which)-> new AlertDialog.Builder(this)
                .setTitle(R.string.privacy).setMessage(R.string.privacy_text)
                .setPositiveButton(R.string.ok,null).show())
            .setPositiveButton(R.string.ok,null).show();
    }
    private void chooseMode() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.choose))
            .setSingleChoiceItems(new String[]{getString(R.string.global_mode),getString(R.string.player_mode)},players?1:0,(dialog,index)->{
                dialog.dismiss();
                if(players==(index==1)) return;
                players=index==1;
                prefs.edit().putBoolean("players",players).apply();
                flush(); render();
            }).setNegativeButton(getString(R.string.cancel),null).show();
    }
    private void toggle() {
        QuietService s=QuietService.current;
        if(s!=null) { s.shutdown(); render(); return; }
        if(checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED
                && !prefs.getBoolean("asked",false)) {
            prefs.edit().putBoolean("asked",true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},2);
        }
        try {
            startForegroundService(new Intent(this,QuietService.class));
            handler.postDelayed(refreshOnce,120);
        } catch(RuntimeException e) { QuietService.lastError=getString(R.string.failed); render(); }
    }
    private void change(int n) {
        level=Gain.clamp(n); slider.setProgress(level);
        prefs.edit().putInt("percent",level).apply();
        if(!handler.hasCallbacks(writeGain)) handler.postDelayed(writeGain,35);
        render();
    }
    private final Runnable writeGain=()->{
        QuietService s=QuietService.current;
        if(s!=null) s.configure(level,players);
        render();
    };
    private void flush() { handler.removeCallbacks(writeGain); writeGain.run(); }
    private final Runnable refreshOnce=this::render;
    private final Runnable refresh=new Runnable(){
        public void run() { render(); handler.postDelayed(this,500); }
    };
    @Override protected void onResume() { super.onResume(); refresh.run(); }
    @Override protected void onPause() {
        handler.removeCallbacks(refresh); handler.removeCallbacks(refreshOnce);
        if(handler.hasCallbacks(writeGain)) flush();
        super.onPause();
    }
    @Override public boolean onKeyUp(int code,KeyEvent event) {
        if(code==KeyEvent.KEYCODE_VOLUME_UP || code==KeyEvent.KEYCODE_VOLUME_DOWN) render();
        return super.onKeyUp(code,event);
    }
    private int drawnLevel=-1;
    private Boolean drawnMode=null;
    private Boolean wasOn=null;
    private void render() {
        QuietService s=QuietService.current;
        boolean on=s!=null;
        if(drawnLevel!=level || wasOn==null || wasOn!=on) {
            drawnLevel=level; wasOn=on;
            primary.setText(on?getString(R.string.stop):getString(R.string.start));
            style(primary,on?0xff29354b:MINT,on?MINT:INK,32);
            for(int i=0;i<levels.length;i++){
                boolean sel=levels[i]==level;
                choices[i].setSelected(sel);
                style(choices[i],sel?MINT:PANEL,sel?INK:PALE,20);
            }
            slider.setStateDescription(level+"%");
            meter.invalidate();
        }
        String msg=on?s.status():(QuietService.lastError.isEmpty()?getString(R.string.idle):QuietService.lastError);
        if(!msg.contentEquals(state.getText())) state.setText(msg);
        state.setTextColor(on?(s.ready()?MINT:WARM):MUTED);
        int now=audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        String line=getString(R.string.media)+now+" / "+max;
        if(!line.contentEquals(system.getText())) system.setText(line);
        if(drawnMode!=null && drawnMode==players) return;
        drawnMode=players;
        mode.setText(players?getString(R.string.player):getString(R.string.global));
        hint.setText(players?getString(R.string.player_hint):getString(R.string.global_hint));
    }

    private final class Meter extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect=new RectF();
        private final Typeface thin=Typeface.create("sans-serif-light",Typeface.NORMAL);
        Meter(){ super(MainActivity.this); }
        private void line(Canvas c,float r,float deg,float length,float width,int color){
            double a=Math.toRadians(deg); float x=(float)Math.cos(a), y=(float)Math.sin(a);
            p.setStrokeWidth(width); p.setColor(color); c.drawLine(r*x,r*y,(r+length)*x,(r+length)*y,p);
        }
        private void text(Canvas c,String t,float y,float size,int color,Typeface face){
            p.setTextSize(size); p.setColor(color); p.setTypeface(face); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(t,0,y,p);
        }
        private float radius() { return Math.min(dp(151),Math.min(getWidth()*.435f,getHeight()*.495f)); }
        @Override public boolean onTouchEvent(MotionEvent ev) {
            float r=radius();
            float dx=ev.getX()-getWidth()/2f, dy=ev.getY()-getHeight()/2f-.08f*r;
            double angle=Math.toDegrees(Math.atan2(dy,dx));
            if(angle<90) angle+=360;
            if(ev.getActionMasked()==MotionEvent.ACTION_DOWN) {
                // Grab the existing knob. Touching the other end must not jump to full volume.
                if(Math.abs(Math.hypot(dx,dy)-r)>dp(28) || Math.abs(angle-140-2.6*level)>15) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
            } else if(ev.getActionMasked()==MotionEvent.ACTION_MOVE) {
                int n=Gain.clamp((int)Math.round((angle-140)/2.6));
                if(Math.abs(n-level)<40 && n!=level) change(n);
            } else if(ev.getActionMasked()==MotionEvent.ACTION_UP || ev.getActionMasked()==MotionEvent.ACTION_CANCEL) {
                getParent().requestDisallowInterceptTouchEvent(false);
                flush();
            }
            return true;
        }
        @Override protected void onDraw(Canvas c) {
            float r=radius();
            c.translate(getWidth()/2f,getHeight()/2f+.08f*r);
            p.setStrokeCap(Paint.Cap.ROUND);
            float end=140+260*level/100f;
            for(int i=0;i<=50;i++){
                float angle=140+260*i/50f;
                line(c,r*.86f,angle,i%5==0?r*.07f:r*.035f,dp(1.4f),angle<=end?MINT:0xff45506d);
            }
            rect.set(-r,-r,r,r); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(7));
            p.setColor(0xff283248); c.drawArc(rect,140,260,false,p);
            p.setColor(MINT); c.drawArc(rect,140,end-140,false,p);
            p.setStyle(Paint.Style.FILL);
            float x=(float)Math.cos(Math.toRadians(end))*r, y=(float)Math.sin(Math.toRadians(end))*r;
            p.setColor(0x33ffe2b3); c.drawCircle(x,y,dp(15),p);
            p.setColor(WARM); c.drawCircle(x,y,dp(8),p);
            text(c,getString(R.string.scale),-r*.37f,dp(15),MUTED,Typeface.DEFAULT);
            text(c,level+"%",r*.17f,r*(level==100?.52f:.61f),PALE,thin);
            text(c,String.format(Locale.ROOT,"%.1f dB",Gain.db(level)),r*.49f,dp(16),MUTED,Typeface.DEFAULT);
        }
    }
}
