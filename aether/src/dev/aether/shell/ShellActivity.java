// SPDX-License-Identifier: GPL-3.0-or-later
package dev.aether.shell;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public final class ShellActivity extends Activity {
    private LinearLayout root, content;
    private TextView clock;
    private Handler handler = new Handler(Looper.getMainLooper());
    private String page="Home";
    private boolean dark=true;
    private final LinkedList<String> recent=new LinkedList<>();
    private final HashMap<String,String> calculatorState=new HashMap<>();
    private String wallpaper="Ocean";
    private boolean reducedMotion;
    private float touchX,touchY;
    private boolean edgeGesture;
    private LinearLayout dock;
    private android.view.VelocityTracker velocity;
    private final android.view.animation.Interpolator ease=new android.view.animation.PathInterpolator(.2f,.8f,.2f,1f);
    private long timerEnd;
    private android.media.MediaPlayer player;
    private android.net.Uri selectedAudio;
    private String audioName="No track selected";
    private boolean audioReady, audioLoading;
    private TextView mediaStatus;
    private static final int PICK_FILE=41,PICK_AUDIO=42,PICK_IMAGE=43;
    private android.net.Uri selectedImage;
    private final java.util.concurrent.ExecutorService io=java.util.concurrent.Executors.newSingleThreadExecutor();
    private TextView timerLabel;
    private final Runnable timerTick=new Runnable(){public void run(){
        if(timerLabel==null || !page.equals("Clock"))return;
        long left=Math.max(0,timerEnd-SystemClock.elapsedRealtime());
        timerLabel.setText(String.format(Locale.ROOT,"%02d:%02d",(left+999)/60000,((left+999)/1000)%60));
        if(left>0)handler.postDelayed(this,250);
    }};
    private final Runnable timeTick=new Runnable(){public void run(){
        if(clock!=null) clock.setText(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));
        handler.postDelayed(this,15000);
    }};
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private int fg(){return dark?0xfff3f5ff:0xff172239;}
    private int panel(){return dark?0x382f456c:0xcce6edff;}
    private GradientDrawable rounded(int color,int radius){
        GradientDrawable d=new GradientDrawable(); d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(fg());t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void gap(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private void tactile(View v){
        v.setOnTouchListener((view,event)->{
            int a=event.getActionMasked();
            if(!reducedMotion && (a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)){
                float scale=a==MotionEvent.ACTION_DOWN?.95f:1f;
                view.animate().cancel();view.animate().scaleX(scale).scaleY(scale).setDuration(110).setInterpolator(ease).start();
            }
            return false;
        });
    }
    private GradientDrawable glass(int radius){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,dark?new int[]{0x705f789e,0x30313c58}:new int[]{0xeaffffff,0x90c3d4ef});
        d.setCornerRadius(dp(radius));d.setStroke(dp(1),dark?0x38ffffff:0x90ffffff);return d;
    }
    private TextView button(String label,Runnable action){
        TextView t=text(label,15); t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(12),dp(12),dp(12));t.setBackground(glass(22));t.setOnClickListener(v->action.run());tactile(t);return t;
    }
    private void tile(LinearLayout r,String symbol,String label,Runnable action){
        LinearLayout c=column();c.setGravity(Gravity.CENTER);
        TextView icon=text(symbol,30);icon.setGravity(Gravity.CENTER);
        icon.setBackground(iconBackground(label));
        c.addView(icon,new LinearLayout.LayoutParams(dp(62),dp(62)));
        TextView name=text(label,12);name.setGravity(Gravity.CENTER);c.addView(name,new LinearLayout.LayoutParams(-1,dp(28)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(104),1);r.addView(c,p);c.setOnClickListener(v->action.run());
        c.setContentDescription(label);tactile(c);
    }
    @Override public void onCreate(Bundle b){super.onCreate(b);dark=getPreferences(0).getBoolean("dark",true);wallpaper=getPreferences(0).getString("wallpaper","Ocean");reducedMotion=getPreferences(0).getBoolean("reducedMotion",false);show("Home");}
    @Override protected void onStart(){super.onStart();handler.removeCallbacks(timeTick);timeTick.run();if(page.equals("Clock"))timerTick.run();}
    @Override protected void onStop(){handler.removeCallbacks(timeTick);handler.removeCallbacks(timerTick);if(player!=null&&audioReady&&player.isPlaying())player.pause();super.onStop();}
    private void show(String next){
        handler.removeCallbacks(timerTick);timerLabel=null;mediaStatus=null;
        if(!next.equals("Home")&&!next.equals("Recent")&&!next.equals("Apps")){
            recent.remove(next);recent.addFirst(next);while(recent.size()>8)recent.removeLast();
        }
        page=next;root=column();root.setPadding(dp(20),dp(12),dp(20),dp(12));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,wallpaperColors()));
        getWindow().setStatusBarColor(dark?0xff091322:0xffeaf0ff);getWindow().setNavigationBarColor(dark?0xff172039:0xfff6e8ff);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(root);
        LinearLayout bar=row();clock=text(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()),16);bar.addView(clock,new LinearLayout.LayoutParams(0,dp(44),1));
        bar.addView(button("Recent",()->show("Recent")));bar.addView(button("Controls",()->show("Controls")));root.addView(bar);gap(root,12);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);content=column();sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        if(next.equals("Home"))home();else if(next.equals("Notes"))notes();else if(next.equals("Controls"))controls();else if(next.equals("Settings"))settings();else if(next.equals("Calculator"))calculator();
        else if(next.equals("Apps"))apps();else if(next.equals("About"))about();else if(next.equals("Recent"))recents();else if(next.equals("Clock"))clockPage();else if(next.equals("Appearance"))appearance();else if(next.equals("Device"))device();else if(next.equals("Files"))files();else if(next.equals("Music"))music();else if(next.equals("Photos"))photos();else if(next.equals("Browser"))browser();else if(next.equals("Tasks"))tasks();
        gap(root,8);dock=row();dock.setPadding(dp(6),dp(6),dp(6),dp(6));dock.setBackground(glass(28));
        for(String name:new String[]{"Home","Apps","Notes","Settings"}){TextView t=button(name,()->show(name));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(2),0,dp(2),0);dock.addView(t,p);}root.addView(dock);dock.setContentDescription("Navigation dock. Swipe upward from its bottom edge.");if(!reducedMotion){content.setAlpha(.55f);content.setTranslationY(dp(14));content.setScaleX(.985f);content.setScaleY(.985f);content.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(ease).start();}
    }
    private GradientDrawable iconBackground(String label){
        int[] colors;
        switch(label){
            case "Notes":colors=new int[]{0xffe0a82e,0xffa86b17};break;
            case "Calculator":colors=new int[]{0xff596378,0xff242b3a};break;
            case "Camera":colors=new int[]{0xff687586,0xff303946};break;
            case "Web":colors=new int[]{0xff38a8f5,0xff2351b8};break;
            case "Clock":colors=new int[]{0xff5c6172,0xff1c2030};break;
            case "Themes":colors=new int[]{0xffa46bd8,0xff5540a8};break;
            default:colors=new int[]{0xff527eaf,0xff283c66};
        }
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);d.setCornerRadius(dp(21));d.setStroke(dp(1),0x30ffffff);return d;
    }
    // A deliberately narrow in-app gesture zone avoids stealing normal scrolls,
    // keyboard input, or Android's own system navigation.
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            touchX=e.getX();touchY=e.getY();
            int[] location=new int[2];
            if(dock!=null)dock.getLocationOnScreen(location);
            edgeGesture=dock!=null && e.getRawY()>=location[1]+dock.getHeight()-dp(16)
                    && e.getRawY()<=location[1]+dock.getHeight();
            if(velocity!=null)velocity.recycle();
            velocity=edgeGesture?android.view.VelocityTracker.obtain():null;
        }
        if(velocity!=null)velocity.addMovement(e);
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            boolean home=false, switcher=false;
            if(edgeGesture&&action==MotionEvent.ACTION_UP&&velocity!=null){
                velocity.computeCurrentVelocity(1000);
                float dy=touchY-e.getY(),dx=e.getX()-touchX;
                if(dy>dp(64)&&Math.abs(dx)<dy){
                    switcher=dy>dp(150)&&Math.abs(velocity.getYVelocity())<dp(1000);
                    home=!switcher;
                }
            }
            if(velocity!=null){velocity.recycle();velocity=null;}
            edgeGesture=false;
            if(home||switcher){
                MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
                show(switcher?"Recent":"Home");return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }
    private void heading(String s){TextView t=text(s,32);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);content.addView(t);gap(content,12);}
    private void home(){
        TextView brand=text("A E T H E R",12);content.addView(brand);gap(content,8);
        heading(new SimpleDateFormat("EEEE, MMM d",Locale.getDefault()).format(new Date()));
        LinearLayout widget=column();widget.setPadding(dp(18),dp(18),dp(18),dp(18));widget.setBackground(glass(28));
        widget.addView(text("Your space",26));widget.addView(text("Lightweight  •  Native Android rendering",13));gap(widget,8);
        BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);int battery=bm==null?-1:bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);widget.addView(text(battery>=0&&battery<=100?"Battery  "+battery+"%":"Battery unavailable",17));content.addView(widget);gap(content,22);
        LinearLayout r=row();tile(r,"N","Notes",()->show("Notes"));tile(r,"+","Calculator",()->show("Calculator"));tile(r,"◈","Apps",()->show("Apps"));tile(r,"⚙","Settings",()->show("Settings"));content.addView(r);
        r=row();tile(r,"◉","Controls",()->show("Controls"));tile(r,"◎","Camera",()->launch(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)));tile(r,"↗","Web",()->show("Browser"));tile(r,"i","About",()->show("About"));content.addView(r);
        r=row();tile(r,"◷","Clock",()->show("Clock"));tile(r,"◫","Recent",()->show("Recent"));tile(r,"◐","Themes",()->show("Appearance"));tile(r,"▤","Device",()->show("Device"));content.addView(r);r=row();tile(r,"▱","Files",()->show("Files"));tile(r,"♫","Music",()->show("Music"));tile(r,"▧","Photos",()->show("Photos"));tile(r,"✓","Tasks",()->show("Tasks"));content.addView(r);
    }
    private void launch(Intent i){try{startActivity(i);}catch(Exception e){Toast.makeText(this,"No compatible Android app",Toast.LENGTH_SHORT).show();}}
    private void notes(){heading("Notes");EditText e=new EditText(this);e.setTextColor(fg());e.setGravity(Gravity.TOP);e.setMinLines(9);e.setInputType(131073);e.setText(getPreferences(0).getString("note",""));e.setHint("Write something");e.setHintTextColor(0xff8594aa);e.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int d){}public void onTextChanged(CharSequence s,int a,int b,int c){getPreferences(0).edit().putString("note",s.toString()).apply();}public void afterTextChanged(android.text.Editable x){}});content.addView(e);gap(content,10);content.addView(button("Save note",()->{getPreferences(0).edit().putString("note",e.getText().toString()).apply();Toast.makeText(this,"Saved",Toast.LENGTH_SHORT).show();}));}
    private void controls(){heading("Control centre");content.addView(button(dark?"Light appearance":"Dark appearance",()->{dark=!dark;getPreferences(0).edit().putBoolean("dark",dark).apply();show("Controls");}));gap(content,12);content.addView(button("Internet settings",()->launch(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS))));gap(content,12);content.addView(button("Bluetooth settings",()->launch(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))));gap(content,12);content.addView(button("Sound settings",()->launch(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS))));gap(content,12);content.addView(text("Window brightness",16));SeekBar s=new SeekBar(this);s.setMax(100);float b=getWindow().getAttributes().screenBrightness;s.setProgress(b<0?50:Math.round(b*100));s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar x,int p,boolean u){if(u){WindowManager.LayoutParams a=getWindow().getAttributes();a.screenBrightness=Math.max(.03f,p/100f);getWindow().setAttributes(a);}}public void onStartTrackingTouch(SeekBar x){}public void onStopTrackingTouch(SeekBar x){}});content.addView(s);}
    private void settings(){heading("Settings");content.addView(button("Appearance",()->show("Appearance")));gap(content,12);content.addView(button("Device information",()->show("Device")));gap(content,12);content.addView(button("Controls",()->show("Controls")));gap(content,12);content.addView(button("Android system settings",()->launch(new Intent(android.provider.Settings.ACTION_SETTINGS))));gap(content,12);content.addView(button("About AetherOS",()->show("About")));gap(content,12);content.addView(button("Return to HyperOS",()->finish()));}
    private void about(){heading("AetherOS");content.addView(text("1.0 hosted workspace\nAndroid-hosted workspace\nIndependent interface, no Apple firmware.\nNot a separate kernel or iOS runtime.",17));}
    private void apps(){
        heading("App library");
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(fg());search.setHint("Search apps");search.setHintTextColor(0xff8594aa);content.addView(search);
        LinearLayout results=column();content.addView(results);
        String[] labels={"Notes","Calculator","Controls","Settings","About","Clock","Appearance","Device","Recent","Files","Music","Photos","Browser","Tasks"};
        Runnable render=()->{results.removeAllViews();String q=search.getText().toString().toLowerCase(Locale.ROOT);for(String n:labels)if(n.toLowerCase(Locale.ROOT).contains(q)){results.addView(button(n,()->show(n)));gap(results,10);}};
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int d){}public void onTextChanged(CharSequence s,int a,int b,int c){render.run();}public void afterTextChanged(android.text.Editable e){}});
        render.run();
    }
    private int[] wallpaperColors(){
        if(!dark)return new int[]{0xffeaf0ff,0xffbacfea,0xfff6e8ff};
        if(wallpaper.equals("Graphite"))return new int[]{0xff111114,0xff30313a,0xff15151b};
        if(wallpaper.equals("Aurora"))return new int[]{0xff0a2225,0xff284e47,0xff2d2149};
        return new int[]{0xff091322,0xff253456,0xff172039};
    }
    private void appearance(){
        heading("Appearance");
        content.addView(button(dark?"Switch to light":"Switch to dark",()->{dark=!dark;getPreferences(0).edit().putBoolean("dark",dark).apply();show("Appearance");}));
        for(String theme:new String[]{"Ocean","Graphite","Aurora"}){gap(content,12);content.addView(button(theme+(theme.equals(wallpaper)?"  • Selected":""),()->{wallpaper=theme;dark=true;getPreferences(0).edit().putString("wallpaper",theme).putBoolean("dark",true).apply();show("Appearance");}));}
        gap(content,12);content.addView(button("Reduced motion: "+(reducedMotion?"On":"Off"),()->{reducedMotion=!reducedMotion;getPreferences(0).edit().putBoolean("reducedMotion",reducedMotion).apply();show("Appearance");}));
    }
    private void recents(){
        heading("Recent apps");
        if(recent.isEmpty())content.addView(text("No recently opened apps",16));
        for(String n:new ArrayList<>(recent)){LinearLayout r=row();TextView open=button(n,()->show(n));r.addView(open,new LinearLayout.LayoutParams(0,dp(76),1));r.addView(button("Close",()->{recent.remove(n);if(n.equals("Calculator"))calculatorState.clear();show("Recent");}));content.addView(r);gap(content,10);}
        content.addView(button("Clear recents",()->{recent.clear();calculatorState.clear();show("Recent");}));
    }
    private void clockPage(){
        heading("Clock & timer");timerLabel=text("00:00",48);timerLabel.setGravity(Gravity.CENTER);content.addView(timerLabel);
        for(int minutes:new int[]{1,5,10,25}){gap(content,10);content.addView(button(minutes+" minute timer",()->{timerEnd=SystemClock.elapsedRealtime()+minutes*60000L;handler.removeCallbacks(timerTick);timerTick.run();}));}
        gap(content,10);content.addView(button("Reset timer",()->{timerEnd=0;handler.removeCallbacks(timerTick);timerTick.run();}));timerTick.run();
    }
    private void device(){
        heading("Device information");ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();am.getMemoryInfo(mi);
        StatFs fs=new StatFs(getFilesDir().getAbsolutePath());PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
        String info=Build.MANUFACTURER+" "+Build.MODEL+"\nAndroid "+Build.VERSION.RELEASE+"\nAvailable RAM: "+(mi.availMem/1048576)+" MiB\nTotal RAM: "+(mi.totalMem/1048576)+" MiB\nFree storage: "+(fs.getAvailableBytes()/1073741824)+" GiB\nDisplay refresh: "+Math.round(getWindowManager().getDefaultDisplay().getRefreshRate())+" Hz";
        if(Build.VERSION.SDK_INT>=29&&pm!=null)info+="\nThermal status: "+pm.getCurrentThermalStatus();
        TextView t=text(info,17);t.setLineSpacing(dp(8),1);content.addView(t);
        gap(content,16);content.addView(button("Refresh measurements",()->show("Device")));
    }
    private void calculator(){heading("Calculator");EditText a=new EditText(this),b=new EditText(this);for(EditText e:new EditText[]{a,b}){e.setTextColor(fg());e.setInputType(8194|4096);content.addView(e);}a.setHint("First number");b.setHint("Second number");a.setText(calculatorState.getOrDefault("a",""));b.setText(calculatorState.getOrDefault("b",""));TextView result=text(calculatorState.getOrDefault("result","Result"),26);for(String op:new String[]{"+","−","×","÷"}){gap(content,8);content.addView(button(op,()->{try{calculatorState.put("a",a.getText().toString());calculatorState.put("b",b.getText().toString());double x=Double.parseDouble(a.getText().toString()),y=Double.parseDouble(b.getText().toString());double z=op.equals("+")?x+y:op.equals("−")?x-y:op.equals("×")?x*y:x/y;result.setText(Double.isFinite(z)?Double.toString(z):"Undefined");calculatorState.put("result",result.getText().toString());}catch(Exception e){result.setText("Enter valid numbers");}}));}gap(content,12);content.addView(result);}
    private void pick(int request,String mime){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mime);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(i,request);}catch(Exception e){Toast.makeText(this,"Document picker unavailable",Toast.LENGTH_SHORT).show();}
    }
    private String displayName(android.net.Uri u){
        try(android.database.Cursor c=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getString(0);
        }catch(Exception ignored){}
        return "Document";
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        android.net.Uri u=data.getData();
        if(request==PICK_FILE){
            String name=displayName(u);
            try{getContentResolver().takePersistableUriPermission(u,data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
            io.execute(()->importFile(u,name)); 
        }else if(request==PICK_AUDIO){
            releasePlayer();selectedAudio=u;audioName=displayName(u);show("Music");prepareAudio();
        }else if(request==PICK_IMAGE){selectedImage=u;show("Photos");}
    }
    private java.io.File vault(){java.io.File d=new java.io.File(getFilesDir(),"vault");d.mkdirs();return d;}
    private void importFile(android.net.Uri u,String name){
        String safe=name.replaceAll("[^\\p{L}\\p{N}._ -]","_");
        if(safe.isEmpty()||safe.equals(".")||safe.equals(".."))safe="Document";
        if(safe.length()>100)safe=safe.substring(0,100);
        java.io.File target=new java.io.File(vault(),UUID.randomUUID().toString().substring(0,8)+"-"+safe);
        java.io.File temp=new java.io.File(vault(),target.getName()+".partial");
        try(java.io.InputStream in=getContentResolver().openInputStream(u);java.io.OutputStream out=new java.io.FileOutputStream(temp)){
            if(in==null)throw new java.io.IOException("No input");
            byte[] buf=new byte[65536];long total=0;int n;
            while((n=in.read(buf))!=-1){total+=n;if(total>256L*1024*1024)throw new java.io.IOException("256 MB import limit");out.write(buf,0,n);}
            out.flush();if(!temp.renameTo(target))throw new java.io.IOException("Cannot save");
            runOnUiThread(()->{if(!isDestroyed()&&page.equals("Files"))show("Files");});
        }catch(Exception e){temp.delete();runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,"Import failed: "+e.getMessage(),Toast.LENGTH_LONG).show();});}
    }
    private void files(){
        heading("Files");content.addView(button("Import document",()->pick(PICK_FILE,"*/*")));gap(content,12);
        content.addView(text("Private workspace · copied files",14));
        java.io.File[] all=vault().listFiles();if(all==null)return;Arrays.sort(all,Comparator.comparing(java.io.File::getName));
        for(java.io.File f:all){if(!f.isFile()||f.getName().endsWith(".partial"))continue;
            LinearLayout r=row();String name=f.getName().length()>9?f.getName().substring(9):f.getName();
            TextView title=text(name+"\n"+(f.length()/1024)+" KiB",15);r.addView(title,new LinearLayout.LayoutParams(0,dp(66),1));
            r.addView(button("Delete",()->new AlertDialog.Builder(this).setMessage("Delete "+name+" from AetherOS?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{f.delete();show("Files");}).show()));content.addView(r);
        }
    }
    private void music(){
        heading("Music");content.addView(text(audioName,24));gap(content,12);
        mediaStatus=text(audioLoading?"Loading":audioReady?"Ready":"Choose an audio file",16);content.addView(mediaStatus);gap(content,12);
        content.addView(button("Choose local audio",()->pick(PICK_AUDIO,"audio/*")));gap(content,10);
        content.addView(button("Play / Pause",()->{if(player!=null&&audioReady){try{if(player.isPlaying()){player.pause();mediaStatus.setText("Paused");}else{player.start();mediaStatus.setText("Playing");}}catch(Exception e){releasePlayer();mediaStatus.setText("Playback failed");}}else if(selectedAudio!=null&&!audioLoading)prepareAudio();}));gap(content,10);
        content.addView(button("Stop",()->{releasePlayer();if(mediaStatus!=null)mediaStatus.setText("Stopped");}));
    }
    private void prepareAudio(){
        releasePlayer();if(selectedAudio==null)return;
        try{android.media.MediaPlayer p=new android.media.MediaPlayer();player=p;audioLoading=true;
            p.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build());
            p.setDataSource(this,selectedAudio);
            p.setOnPreparedListener(m->{if(player!=m)return;audioLoading=false;audioReady=true;if(mediaStatus!=null)mediaStatus.setText("Ready");});
            p.setOnCompletionListener(m->{if(player==m&&mediaStatus!=null)mediaStatus.setText("Finished");});
            p.setOnErrorListener((m,w,e)->{if(player==m){releasePlayer();if(mediaStatus!=null)mediaStatus.setText("Playback failed");}return true;});
            p.prepareAsync();if(mediaStatus!=null)mediaStatus.setText("Loading");
        }catch(Exception e){releasePlayer();if(mediaStatus!=null)mediaStatus.setText("Cannot open audio");}
    }
    private void releasePlayer(){audioReady=false;audioLoading=false;if(player!=null){player.release();player=null;}}
    private void photos(){
        heading("Photos");content.addView(button("Choose image",()->pick(PICK_IMAGE,"image/*")));gap(content,12);
        if(selectedImage==null)return;
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);content.addView(image,new LinearLayout.LayoutParams(-1,dp(320)));
        final android.net.Uri u=selectedImage;
        io.execute(()->{try{
            android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;
            try(java.io.InputStream in=getContentResolver().openInputStream(u)){android.graphics.BitmapFactory.decodeStream(in,null,o);}
            int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>1600)sample*=2;
            o.inJustDecodeBounds=false;o.inSampleSize=sample;
            final android.graphics.Bitmap b;try(java.io.InputStream in=getContentResolver().openInputStream(u)){b=android.graphics.BitmapFactory.decodeStream(in,null,o);}
            runOnUiThread(()->{if(!isDestroyed()&&page.equals("Photos")&&u.equals(selectedImage))image.setImageBitmap(b);});
        }catch(Exception ignored){}});
    }
    private void browser(){
        heading("Web");EditText address=new EditText(this);address.setSingleLine(true);address.setTextColor(fg());address.setHint("Search or HTTPS address");address.setHintTextColor(0xff8594aa);content.addView(address);gap(content,12);
        content.addView(button("Open in browser",()->{String q=address.getText().toString().trim();if(q.isEmpty())return;android.net.Uri u=q.startsWith("https://")?android.net.Uri.parse(q):android.net.Uri.parse("https://www.google.com/search?q="+android.net.Uri.encode(q));launch(new Intent(Intent.ACTION_VIEW,u));}));
        content.addView(text("Uses your installed Android browser for secure web access.",14));
    }
    private void tasks(){
        heading("Tasks");EditText entry=new EditText(this);entry.setSingleLine(true);entry.setTextColor(fg());entry.setHint("New task");entry.setHintTextColor(0xff8594aa);content.addView(entry);
        final org.json.JSONArray list;
        try{list=new org.json.JSONArray(getPreferences(0).getString("tasks","[]"));}catch(Exception e){return;}
        content.addView(button("Add task",()->{String value=entry.getText().toString().trim();if(value.isEmpty()||list.length()>=200)return;list.put(value);saveTasks(list);show("Tasks");}));
        for(int i=0;i<list.length();i++){final int index=i;LinearLayout r=row();TextView label=text(list.optString(i),16);r.addView(label,new LinearLayout.LayoutParams(0,dp(56),1));r.addView(button("Done",()->{list.remove(index);saveTasks(list);show("Tasks");}));content.addView(r);}
    }
    private void saveTasks(org.json.JSONArray list){getPreferences(0).edit().putString("tasks",list.toString()).apply();}
    @Override protected void onDestroy(){releasePlayer();io.shutdownNow();handler.removeCallbacksAndMessages(null);if(velocity!=null){velocity.recycle();velocity=null;}super.onDestroy();}
    @Override public void onBackPressed(){if(!page.equals("Home"))show("Home");else super.onBackPressed();}
}
