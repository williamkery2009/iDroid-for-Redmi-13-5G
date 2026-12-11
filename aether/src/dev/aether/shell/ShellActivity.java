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
    private TextView button(String label,Runnable action){
        TextView t=text(label,15); t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(12),dp(12),dp(12));t.setBackground(rounded(panel(),22));t.setOnClickListener(v->action.run());return t;
    }
    private void tile(LinearLayout r,String symbol,String label,Runnable action){
        LinearLayout c=column();c.setGravity(Gravity.CENTER);
        TextView icon=text(symbol,30);icon.setGravity(Gravity.CENTER);
        icon.setBackground(rounded(dark?0xff263e62:0xffd1e0ff,21));
        c.addView(icon,new LinearLayout.LayoutParams(dp(62),dp(62)));
        TextView name=text(label,12);name.setGravity(Gravity.CENTER);c.addView(name,new LinearLayout.LayoutParams(-1,dp(28)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(104),1);r.addView(c,p);c.setOnClickListener(v->action.run());
        c.setContentDescription(label);
    }
    @Override public void onCreate(Bundle b){super.onCreate(b);dark=getPreferences(0).getBoolean("dark",true);show("Home");}
    @Override protected void onStart(){super.onStart();handler.removeCallbacks(timeTick);timeTick.run();}
    @Override protected void onStop(){handler.removeCallbacks(timeTick);super.onStop();}
    private void show(String next){
        page=next;root=column();root.setPadding(dp(20),dp(12),dp(20),dp(12));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,dark?new int[]{0xff091322,0xff253456,0xff172039}:new int[]{0xffeaf0ff,0xffbacfea,0xfff6e8ff}));
        getWindow().setStatusBarColor(dark?0xff091322:0xffeaf0ff);getWindow().setNavigationBarColor(dark?0xff172039:0xfff6e8ff);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(root);
        LinearLayout bar=row();clock=text(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()),16);bar.addView(clock,new LinearLayout.LayoutParams(0,dp(44),1));
        bar.addView(button("Controls",()->show("Controls")));root.addView(bar);gap(root,12);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);content=column();sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        if(next.equals("Home"))home();else if(next.equals("Notes"))notes();else if(next.equals("Controls"))controls();else if(next.equals("Settings"))settings();else if(next.equals("Calculator"))calculator();
        else if(next.equals("Apps"))apps();else if(next.equals("About"))about();
        gap(root,8);LinearLayout dock=row();dock.setPadding(dp(6),dp(6),dp(6),dp(6));dock.setBackground(rounded(panel(),28));
        for(String name:new String[]{"Home","Apps","Notes","Settings"}){TextView t=button(name,()->show(name));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(2),0,dp(2),0);dock.addView(t,p);}root.addView(dock);
    }
    private void heading(String s){TextView t=text(s,32);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);content.addView(t);gap(content,12);}
    private void home(){
        TextView brand=text("A E T H E R",12);content.addView(brand);gap(content,8);
        heading(new SimpleDateFormat("EEEE, MMM d",Locale.getDefault()).format(new Date()));
        LinearLayout widget=column();widget.setPadding(dp(18),dp(18),dp(18),dp(18));widget.setBackground(rounded(panel(),28));
        widget.addView(text("Your space",26));widget.addView(text("Lightweight  •  Native Android rendering",13));gap(widget,8);
        BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);int battery=bm==null?-1:bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);widget.addView(text(battery>=0&&battery<=100?"Battery  "+battery+"%":"Battery unavailable",17));content.addView(widget);gap(content,22);
        LinearLayout r=row();tile(r,"N","Notes",()->show("Notes"));tile(r,"+","Calculator",()->show("Calculator"));tile(r,"◈","Apps",()->show("Apps"));tile(r,"⚙","Settings",()->show("Settings"));content.addView(r);
        r=row();tile(r,"◉","Controls",()->show("Controls"));tile(r,"◎","Camera",()->launch(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)));tile(r,"↗","Web",()->launch(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.google.com"))));tile(r,"i","About",()->show("About"));content.addView(r);
    }
    private void launch(Intent i){try{startActivity(i);}catch(Exception e){Toast.makeText(this,"No compatible Android app",Toast.LENGTH_SHORT).show();}}
    private void notes(){heading("Notes");EditText e=new EditText(this);e.setTextColor(fg());e.setGravity(Gravity.TOP);e.setMinLines(9);e.setInputType(131073);e.setText(getPreferences(0).getString("note",""));e.setHint("Write something");e.setHintTextColor(0xff8594aa);content.addView(e);gap(content,10);content.addView(button("Save note",()->{getPreferences(0).edit().putString("note",e.getText().toString()).apply();Toast.makeText(this,"Saved",Toast.LENGTH_SHORT).show();}));}
    private void controls(){heading("Control centre");content.addView(button(dark?"Light appearance":"Dark appearance",()->{dark=!dark;getPreferences(0).edit().putBoolean("dark",dark).apply();show("Controls");}));gap(content,12);content.addView(button("Internet settings",()->launch(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS))));gap(content,12);content.addView(button("Bluetooth settings",()->launch(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))));gap(content,12);content.addView(button("Sound settings",()->launch(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS))));gap(content,12);content.addView(text("Window brightness",16));SeekBar s=new SeekBar(this);s.setMax(100);float b=getWindow().getAttributes().screenBrightness;s.setProgress(b<0?50:Math.round(b*100));s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar x,int p,boolean u){if(u){WindowManager.LayoutParams a=getWindow().getAttributes();a.screenBrightness=Math.max(.03f,p/100f);getWindow().setAttributes(a);}}public void onStartTrackingTouch(SeekBar x){}public void onStopTrackingTouch(SeekBar x){}});content.addView(s);}
    private void settings(){heading("Settings");content.addView(button("Appearance & controls",()->show("Controls")));gap(content,12);content.addView(button("Android system settings",()->launch(new Intent(android.provider.Settings.ACTION_SETTINGS))));gap(content,12);content.addView(button("About AetherOS",()->show("About")));gap(content,12);content.addView(button("Return to HyperOS",()->finish()));}
    private void about(){heading("AetherOS");content.addView(text("0.1 prototype\nAndroid-hosted workspace\nIndependent interface, no Apple firmware.\nNot a separate kernel or iOS runtime.",17));}
    private void apps(){heading("App library");String[] labels={"Notes","Calculator","Controls","Settings","About"};for(String n:labels){content.addView(button(n,()->show(n)));gap(content,10);}content.addView(button("Open Android camera",()->launch(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))));}
    private void calculator(){heading("Calculator");EditText a=new EditText(this),b=new EditText(this);for(EditText e:new EditText[]{a,b}){e.setTextColor(fg());e.setInputType(8194|4096);content.addView(e);}a.setHint("First number");b.setHint("Second number");TextView result=text("Result",26);for(String op:new String[]{"+","−","×","÷"}){gap(content,8);content.addView(button(op,()->{try{double x=Double.parseDouble(a.getText().toString()),y=Double.parseDouble(b.getText().toString());double z=op.equals("+")?x+y:op.equals("−")?x-y:op.equals("×")?x*y:x/y;result.setText(Double.isFinite(z)?Double.toString(z):"Undefined");}catch(Exception e){result.setText("Enter valid numbers");}}));}gap(content,12);content.addView(result);}
    @Override public void onBackPressed(){if(!page.equals("Home"))show("Home");else super.onBackPressed();}
}
