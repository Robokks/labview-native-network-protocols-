package io.robokks.dstpdashboard;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class MainActivity extends Activity {
 int BG,CARD,INK,MUTED,ACCENT,WARN,TRACK,FACE,BORDER; boolean dark=true,glass=true,kiosk=false,paused=false,groupMove=false; String heartbeat=""; int trendWindow=120,trendOffset=0; String theme="System",screen="Dashboard",page="Main"; int refresh=200,stale=3000; final ArrayList<String> pages=new ArrayList<>(); final Map<String,TextView> tagViews=new LinkedHashMap<>(); TextView alarmText; final Monitor monitor=new Monitor(); FrameLayout canvas; int cell=1;
 static final String[] KINDS={"Numeric","LED","Text","Gauge","Bar","Trend","Array","Thermometer","Tank","Ring","Digital","Status","Table","Boolean matrix","XY","Donut","Waveform","Section"};
 final ArrayList<Widget> widgets=new ArrayList<>();
 final LinkedHashSet<String> tags=new LinkedHashSet<>();
 final Map<String,Panel> panels=new LinkedHashMap<>();
 final Handler ui=new Handler(Looper.getMainLooper());
 final ArrayList<SampleHistory> histories=new ArrayList<>();
 LinearLayout root,toolbar,rows; TextView status; ScrollView scroll;
 Session session; boolean edit=true,wanted=false,demo=false; String host=""; int port=3015; int columns=2;
 android.content.SharedPreferences prefs;
 static class Widget {
  String id=UUID.randomUUID().toString(),title="Indicator",item="MotorSpeed",unit="rpm",kind="Numeric";
  double min=0,max=3000; int decimals=1,index=-1,x=-1,y=-1,cols=6,height=5; String page="Main",group=""; boolean locked=false,alarm=false;
  JSONObject json() throws JSONException{return new JSONObject().put("id",id).put("title",title).put("item",item).put("unit",unit).put("kind",kind).put("min",min).put("max",max).put("decimals",decimals).put("index",index).put("page",page).put("x",x).put("y",y).put("cols",cols).put("height",height).put("locked",locked).put("alarm",alarm).put("group",group);}
  static Widget read(JSONObject o){Widget w=new Widget();w.id=o.optString("id",w.id);w.title=o.optString("title",w.title);w.item=o.optString("item",w.item);w.unit=o.optString("unit",w.unit);w.kind=o.optString("kind",w.kind);w.min=o.optDouble("min",0);w.max=o.optDouble("max",3000);w.decimals=Math.max(0,Math.min(6,o.optInt("decimals",1)));w.index=Math.max(-1,Math.min(65535,o.optInt("index",-1)));w.page=o.optString("page","Main");w.cols=Math.max(3,Math.min(12,o.optInt("cols",6)));w.height=Math.max(3,Math.min(16,o.optInt("height",w.kind.equals("Gauge")?7:5)));w.x=o.optInt("x",-1);w.y=o.optInt("y",-1);w.locked=o.optBoolean("locked");w.alarm=o.optBoolean("alarm");w.group=o.optString("group","");return w;}
 }
 static class SampleHistory {String id;ArrayDeque<Double> values=new ArrayDeque<>();long last=Long.MIN_VALUE;SampleHistory(String id){this.id=id;}}
 SampleHistory history(String id){for(SampleHistory h:histories)if(h.id.equals(id))return h;SampleHistory h=new SampleHistory(id);histories.add(h);return h;}
 int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
 TextView label(String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);return t;}
 GradientDrawable shape(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 @Override public void onCreate(Bundle b){prefs=getSharedPreferences("dashboard_v1",MODE_PRIVATE);theme=prefs.getString("theme","System");applyTheme();super.onCreate(b);load();if(b!=null){wanted=b.getBoolean("wanted");demo=b.getBoolean("demo");edit=b.getBoolean("edit",true);screen=b.getString("screen","Dashboard");}makeUi();ui.post(tick);}
 @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("wanted",wanted);b.putBoolean("demo",demo);b.putBoolean("edit",edit);b.putString("screen",screen);super.onSaveInstanceState(b);}
 void applyTheme(){dark=theme.equals("Dark")||(theme.equals("System")&&(getResources().getConfiguration().uiMode&48)==32);setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);BG=dark?0xff101923:0xffedf4f9;CARD=dark?0xff223443:0xfff9fcff;INK=dark?0xfff1f5f9:0xff172b3b;MUTED=dark?0xff9fb4c5:0xff536879;ACCENT=dark?0xff54dfc1:0xff007d78;WARN=dark?0xffffbd66:0xffa14d00;TRACK=dark?0xff43566b:0xffc6d7e3;FACE=dark?0xff111c28:0xffe7f0f6;BORDER=dark?0xff50677c:0xffb9cddc;}
 GradientDrawable glassCard(){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,glass?new int[]{dark?0xdb2c4355:0xeaffffff,dark?0xc0182734:0xcce0edf6}:new int[]{CARD,CARD});g.setCornerRadius(dp(15));g.setStroke(dp(1),BORDER);return g;}
 AlertDialog.Builder dialog(){return new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
 void windowMode(){getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(kiosk&&!edit&&screen.equals("Dashboard")?5894:dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}

 void load(){host=prefs.getString("host","");port=prefs.getInt("port",3015);columns=prefs.getInt("columns",2);glass=prefs.getBoolean("glass",true);heartbeat=prefs.getString("heartbeat","");kiosk=prefs.getBoolean("kiosk",false);refresh=Math.max(100,Math.min(2000,prefs.getInt("refresh",200)));stale=Math.max(500,Math.min(60000,prefs.getInt("stale",3000)));page=prefs.getString("page","Main");try{JSONArray p=new JSONArray(prefs.getString("pages","[\"Main\"]"));for(int i=0;i<p.length()&&i<20;i++)pages.add(p.getString(i));}catch(JSONException ignored){}if(pages.isEmpty())pages.add("Main");if(!pages.contains(page))page=pages.get(0);
  try{JSONArray t=new JSONArray(prefs.getString("tags","[]"));for(int i=0;i<t.length()&&i<80;i++){String s=t.getString(i);if(validTag(s))tags.add(s);}}catch(JSONException ignored){}
  try{JSONArray a=new JSONArray(prefs.getString("widgets","[]"));for(int i=0;i<a.length()&&i<300;i++)widgets.add(Widget.read(a.getJSONObject(i)));}catch(JSONException ignored){}
  if(!prefs.contains("widgets")){Widget a=new Widget();a.title="Input speed";a.kind="Gauge";a.height=7;widgets.add(a);Widget b=new Widget();b.title="Input torque";b.kind="Gauge";b.height=7;b.item="MotorTorque";b.unit="Nm";b.max=1000;widgets.add(b);Widget c=new Widget();c.title="Running";c.item="Running";c.kind="LED";c.unit="";widgets.add(c);Widget d=new Widget();d.title="Speed trend";d.kind="Trend";widgets.add(d);}for(Widget w:widgets)if(!pages.contains(w.page))w.page=pages.get(0);
 }
 void save(){try{JSONArray a=new JSONArray();for(Widget w:widgets)a.put(w.json());prefs.edit().putString("host",host).putInt("port",port).putInt("columns",columns).putString("widgets",a.toString()).putString("tags",new JSONArray(tags).toString()).putString("pages",new JSONArray(pages).toString()).putString("page",page).putString("theme",theme).putString("heartbeat",heartbeat).putBoolean("glass",glass).putBoolean("kiosk",kiosk).putInt("refresh",refresh).putInt("stale",stale).apply();}catch(JSONException e){toast("Layout save failed");}}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(12);b.setTextColor(INK);b.setBackground(glassCard());b.setMinHeight(dp(42));b.setPadding(dp(10),dp(4),dp(10),dp(4));b.setOnClickListener(v->r.run());return b;}
 ArrayList<Widget> pageWidgets(){ArrayList<Widget> out=new ArrayList<>();for(Widget w:widgets)if(w.page.equals(page))out.add(w);return out;}
 void navigate(String s){screen=s;makeUi();}
 void action(LinearLayout row,String name,Runnable run){Button b=button(name,run);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(42));p.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(b,p);}
 void actions(LinearLayout into,LinearLayout line){HorizontalScrollView h=new HorizontalScrollView(this);h.setHorizontalScrollBarEnabled(false);h.addView(line);into.addView(h);}
 void makeUi(){
  applyTheme();windowMode();panels.clear();tagViews.clear();alarmText=null;canvas=null;
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{BG,dark?0xff132f38:0xffd6e9ef,BG}));root.setPadding(dp(10),dp(8),dp(10),dp(8));setContentView(root);
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
  TextView title=label(screen.equals("Dashboard")?"Front panel":screen,22,INK);title.setTypeface(null,android.graphics.Typeface.BOLD);title.setGravity(Gravity.CENTER_VERTICAL);header.addView(title,new LinearLayout.LayoutParams(0,dp(50),1));
  if(screen.equals("Dashboard"))action(header,edit?"Run":"Edit",()->{edit=!edit;makeUi();});root.addView(header);
  status=label("Disconnected",12,MUTED);status.setPadding(dp(8),dp(6),dp(8),dp(10));root.addView(status);
  if(screen.equals("Dashboard")){
   LinearLayout tabs=new LinearLayout(this);for(String pg:pages)action(tabs,(pg.equals(page)?"● ":"")+pg,()->{page=pg;save();makeUi();});if(edit)action(tabs,"＋ Pages",this::pageManager);actions(root,tabs);
   if(edit){toolbar=new LinearLayout(this);action(toolbar,"＋ Indicator",()->configure(null));action(toolbar,"Pages",this::pageManager);action(toolbar,"Templates",this::templates);action(toolbar,groupMove?"Group move ON":"Group move OFF",()->{groupMove=!groupMove;makeUi();});action(toolbar,"Arrange",()->{for(Widget w:pageWidgets()){if(!w.locked){w.x=-1;w.y=-1;}}normalize();save();render();});actions(root,toolbar);root.addView(label("Tap to configure · drag top-right to move · bottom-right to resize",11,MUTED));}
  }
  scroll=new ScrollView(this);scroll.setFillViewport(false);rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  if(!(kiosk&&!edit&&screen.equals("Dashboard"))){LinearLayout nav=new LinearLayout(this);for(String s:new String[]{"Dashboard","Tags","Trends","Alarms","Settings"}){Button b=button(s,()->navigate(s));b.setTextSize(10);b.setTextColor(s.equals(screen)?ACCENT:MUTED);b.setPadding(0,0,0,0);nav.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));}root.addView(nav);}
  render();
 }
 void templates(){String[] names={"Motor monitoring","Hydraulic monitoring","Test status"};dialog().setTitle("Add indicator template").setItems(names,(d,i)->{if(widgets.size()+4>300){toast("Maximum 300 widgets");return;}if(i==0){template("Motor speed","MotorData",0,"rpm","Gauge",0,3000);template("Motor torque","MotorData",1,"Nm","Gauge",0,1000);template("Motor current","MotorData",2,"A","Bar",0,200);template("Motor running","StatusData",0,"","LED",0,1);}else if(i==1){template("Pressure","HydraulicData",0,"bar","Gauge",0,250);template("Flow","HydraulicData",1,"L/min","Bar",0,100);template("Temperature","HydraulicData",2,"°C","Thermometer",0,120);template("Oil level","HydraulicData",3,"%","Tank",0,100);}else{template("Test name","TestInfo",0,"","Text",0,1);template("Test status","TestInfo",1,"","Text",0,1);template("Running","StatusData",0,"","LED",0,1);template("Fault","StatusData",1,"","Status",0,1);}normalize();save();render();restart();toast("Template added. Edit item names and indices to match LabVIEW.");}).show();}
 void template(String name,String item,int index,String unit,String kind,double min,double max){Widget w=new Widget();w.title=name;w.item=item;w.index=index;w.unit=unit;w.kind=kind;w.min=min;w.max=max;w.page=page;w.height=LayoutRules.minHeight(kind);widgets.add(w);}
 void normalize(){for(String pg:pages){int bottom=0;for(Widget w:widgets)if(w.page.equals(pg)&&w.y>=0)bottom=Math.max(bottom,Math.min(5000,w.y)+w.height);int col=0,row=bottom,rowH=0;for(Widget w:widgets)if(w.page.equals(pg)){w.cols=Math.max(3,Math.min(12,w.cols));w.height=Math.max(LayoutRules.minHeight(w.kind),Math.min(16,w.height));if(w.x<0||w.y<0){if(col+w.cols>12){col=0;row+=rowH;rowH=0;}w.x=col;w.y=row;col+=w.cols;rowH=Math.max(rowH,w.height);}w.x=Math.max(0,Math.min(12-w.cols,w.x));w.y=Math.max(0,Math.min(5000-w.height,w.y));}}}
 void render(){rows.removeAllViews();panels.clear();tagViews.clear();alarmText=null;canvas=null;
  switch(screen){case "Tags":renderTags();return;case "Trends":renderTrends();return;case "Alarms":renderAlarms();return;case "Settings":renderSettings();return;}
  normalize();ArrayList<Widget> visible=pageWidgets();if(visible.isEmpty()){rows.addView(label("No indicators. Switch to Edit and add an indicator.",14,MUTED));return;}
  final FrameLayout area=new FrameLayout(this){final Paint gridPaint=new Paint();@Override protected void dispatchDraw(Canvas c){if(edit){gridPaint.setColor(dark?0x2245d6b3:0x22007d78);gridPaint.setStrokeWidth(1);for(int x=0;x<=getWidth();x+=Math.max(1,cell))c.drawLine(x,0,x,getHeight(),gridPaint);int top=c.getClipBounds().top,bottom=c.getClipBounds().bottom,step=dp(42);for(int y=(top/step)*step;y<bottom;y+=step)c.drawLine(0,y,getWidth(),y,gridPaint);}super.dispatchDraw(c);}};canvas=area;rows.addView(area,new LinearLayout.LayoutParams(-1,dp(200)));
  area.post(()->{if(canvas!=area||!screen.equals("Dashboard"))return;cell=Math.max(1,area.getWidth()/12);area.removeAllViews();int bottom=1;for(Widget w:pageWidgets()){Panel p=new Panel(w);panels.put(w.id,p);area.addView(p,position(w));bottom=Math.max(bottom,w.y+w.height);}area.getLayoutParams().height=dp(42*(bottom+(edit?4:0))+12);area.requestLayout();});
 }
 FrameLayout.LayoutParams position(Widget w){FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.max(dp(32),w.cols*cell-dp(8)),dp(w.height*42-8));lp.leftMargin=w.x*cell+dp(4);lp.topMargin=dp(w.y*42+4);return lp;}
 void pageManager(){String[] options={"Create","Rename current","Duplicate current","Delete current","Move left","Move right"};dialog().setTitle("Dashboard pages").setItems(options,(d,i)->{if(i<3){if(i!=1&&pages.size()>=20){toast("Maximum 20 pages");return;}if(i==2&&widgets.size()+pageWidgets().size()>300){toast("Maximum 300 widgets");return;}LinearLayout f=form();EditText e=field(f,"Page name",i==1?page:i==2?page+" copy":"",1);AlertDialog q=dialog().setTitle(options[i]).setView(f).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();q.setOnShowListener(z->q.getButton(-1).setOnClickListener(v->{String name=e.getText().toString().trim();if(name.isEmpty()||name.length()>40||(pages.contains(name)&&!(i==1&&name.equals(page)))){toast("Choose a unique page name");return;}String old=page;if(i==1){pages.set(pages.indexOf(old),name);for(Widget w:widgets)if(w.page.equals(old))w.page=name;}else{pages.add(name);if(i==2){for(Widget w:pageWidgets())try{Widget copy=Widget.read(w.json());copy.id=UUID.randomUUID().toString();copy.page=name;widgets.add(copy);}catch(JSONException ignored){}}}page=name;save();makeUi();q.dismiss();}));q.show();}
  else if(i==3){if(pages.size()==1){toast("Keep at least one page");return;}dialog().setTitle("Delete "+page+"?").setMessage("All indicators on this page will be removed.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->{String old=page;widgets.removeIf(w->w.page.equals(old));pages.remove(old);page=pages.get(0);save();makeUi();restart();}).show();}
  else{int from=pages.indexOf(page),to=from+(i==4?-1:1);if(to>=0&&to<pages.size()){Collections.swap(pages,from,to);save();makeUi();}}}).show();}
 void renderTags(){LinearLayout line=new LinearLayout(this);action(line,"Manage tags",this::tagManager);action(line,"Connect",this::connection);actions(rows,line);EditText search=field(rows,"Search tags","",1);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);rows.addView(list);Runnable populate=()->{list.removeAllViews();tagViews.clear();String q=search.getText().toString().toLowerCase(Locale.ROOT);for(String item:allTags())if(item.toLowerCase(Locale.ROOT).contains(q)){LinearLayout card=form();card.setBackground(glassCard());card.addView(label(item,16,INK));TextView tv=label(tagSummary(item),12,MUTED);card.addView(tv);tagViews.put(item,tv);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(5),0,dp(5));list.addView(card,lp);card.setOnClickListener(v->showTag(item));}};search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){populate.run();}public void afterTextChanged(android.text.Editable e){}});populate.run();}
 void showTag(String item){Session.Sample s=session==null?null:session.samples.get(item);LinearLayout f=form();f.addView(label(tagSummary(item),12,MUTED));if(s!=null&&s.value instanceof List){List<?> list=(List<?>)s.value;for(int i=0;i<Math.min(list.size(),256);i++)f.addView(label("["+i+"]   "+Binding.shortValue(list.get(i)),14,INK));if(list.size()>256)f.addView(label("Showing first 256 elements",12,MUTED));}dialog().setTitle(item).setView(wrap(f)).setPositiveButton("Close",null).show();}
 void renderBackup(){rows.addView(label("Layout backup",18,INK));LinearLayout io=new LinearLayout(this);action(io,"Export JSON",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"front-panel.json");startActivityForResult(i,41);});action(io,"Import JSON",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,42);});actions(rows,io);}
 JSONObject exportLayout()throws JSONException{JSONArray a=new JSONArray();for(Widget w:widgets)a.put(w.json());return new JSONObject().put("schema",1).put("pages",new JSONArray(pages)).put("tags",new JSONArray(tags)).put("widgets",a);}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;try{if(req==41){try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new java.io.IOException();out.write(exportLayout().toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}toast("Layout exported");}else if(req==42){java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){if(in==null)throw new java.io.IOException();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(b.size()+n>1024*1024)throw new java.io.IOException("File too large");b.write(buf,0,n);}}JSONObject o=new JSONObject(b.toString("UTF-8"));dialog().setTitle("Replace dashboard layout?").setMessage("The imported file replaces pages, widgets and tag names. Connection settings stay unchanged.").setNegativeButton("Cancel",null).setPositiveButton("Import",(d,w)->{try{importLayout(o);toast("Layout imported");}catch(Exception e){toast("Invalid layout: "+e.getMessage());}}).show();}}catch(Exception e){toast("File operation failed: "+e.getMessage());}}
 void importLayout(JSONObject o)throws JSONException{if(o.getInt("schema")!=1)throw new IllegalArgumentException("Schema");JSONArray p=o.getJSONArray("pages"),a=o.getJSONArray("widgets"),t=o.getJSONArray("tags");if(p.length()<1||p.length()>20||a.length()>300||t.length()>80)throw new IllegalArgumentException("Layout limits");ArrayList<String> np=new ArrayList<>();ArrayList<Widget> nw=new ArrayList<>();LinkedHashSet<String> nt=new LinkedHashSet<>(),ids=new LinkedHashSet<>();for(int i=0;i<p.length();i++){String s=p.getString(i);if(s.trim().isEmpty()||s.length()>40||np.contains(s))throw new IllegalArgumentException("Page name");np.add(s);}for(int i=0;i<t.length();i++){String s=t.getString(i);if(!validTag(s))throw new IllegalArgumentException("Tag");nt.add(s);}for(int i=0;i<a.length();i++){Widget w=Widget.read(a.getJSONObject(i));if(!ids.add(w.id)||!np.contains(w.page)||!Arrays.asList(KINDS).contains(w.kind)||!validTag(w.item)||!Double.isFinite(w.min)||!Double.isFinite(w.max)||w.max<=w.min||!Double.isFinite(w.max-w.min)||w.title.length()>160)throw new IllegalArgumentException("Widget");nw.add(w);}pages.clear();pages.addAll(np);widgets.clear();widgets.addAll(nw);tags.clear();tags.addAll(nt);page=pages.get(0);histories.clear();normalize();save();restart();makeUi();}
 void renderTrends(){LinearLayout line=new LinearLayout(this);action(line,paused?"Resume":"Pause",()->{paused=!paused;render();});action(line,"Clear history",()->{histories.clear();trendOffset=0;render();});action(line,"Zoom +",()->{trendWindow=Math.max(15,trendWindow/2);render();});action(line,"Zoom −",()->{trendWindow=Math.min(300,trendWindow*2);render();});action(line,"Older",()->{trendOffset=Math.min(299,trendOffset+Math.max(1,trendWindow/2));render();});action(line,"Newer",()->{trendOffset=Math.max(0,trendOffset-Math.max(1,trendWindow/2));render();});actions(rows,line);rows.addView(label("Rolling foreground trends · 300 latest sampled values per indicator",12,MUTED));for(Widget w:widgets){if(!Binding.numericKind(w.kind)||w.kind.equals("Array")||w.kind.equals("XY")||w.kind.equals("Waveform")||w.kind.equals("Donut"))continue;try{Widget t=Widget.read(w.json());t.kind="Trend";Panel p=new Panel(t);panels.put(t.id,p);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(240));lp.setMargins(0,dp(5),0,dp(5));rows.addView(p,lp);}catch(JSONException ignored){}}}
 void renderAlarms(){LinearLayout line=new LinearLayout(this);action(line,"Acknowledge all",()->{monitor.ackAll();updateAlarmText();});action(line,"Clear history",()->{monitor.events.clear();updateAlarmText();});actions(rows,line);rows.addView(label("Enable alarms in indicator settings. Numeric out of range or Boolean true. Monitoring only, not a safety system.",12,MUTED));alarmText=label("",14,INK);alarmText.setPadding(dp(12),dp(12),dp(12),dp(12));alarmText.setBackground(glassCard());rows.addView(alarmText);updateAlarmText();}
 void updateAlarmText(){if(alarmText==null)return;StringBuilder b=new StringBuilder("ACTIVE · "+monitor.active.size()+"\n");for(Monitor.Event e:monitor.active.values())b.append(e.ack?"ACK  ":"NEW  ").append(e.title).append(" — ").append(e.state).append("\n");b.append("\nHISTORY\n");for(int i=monitor.events.size()-1;i>=Math.max(0,monitor.events.size()-100);i--){Monitor.Event e=monitor.events.get(i);b.append(new java.text.SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date(e.time))).append("  ").append(e.title).append(" · ").append(e.state).append("\n");}String next=b.toString();if(!next.contentEquals(alarmText.getText()))alarmText.setText(next);}
 Object liveValue(Widget w,long now){if(w.kind.equals("Section"))return null;if(demo){double f=(Math.sin(now/2000.0+w.item.hashCode()%9+w.index)+1)/2;return Binding.demo(w.kind,w.min,w.max,f);}Session.Sample s=session==null?null:session.samples.get(w.item);if(s==null||s.error!=null||!session.ack.contains(w.item)||now-s.time>stale)return null;try{return Binding.select(s.value,w.index,w.kind);}catch(IllegalArgumentException e){return null;}}
 void capture(){long now=System.nanoTime()/1000000;Set<String> known=new HashSet<>();for(Widget w:widgets){Object v=liveValue(w,now);if(!paused&&v instanceof Number){SampleHistory h=history(w.id);Session.Sample sample=session==null?null:session.samples.get(w.item);long stamp=demo?now:sample==null?Long.MIN_VALUE:sample.time;if(stamp!=h.last){h.last=stamp;h.values.add(((Number)v).doubleValue());while(h.values.size()>300)h.values.remove();}}
 if(w.alarm&&!w.kind.equals("Section")){known.add(w.id);monitor.evaluate(w.id,w.title,v,w.min,w.max);}}monitor.retain(known);histories.removeIf(h->{for(Widget w:widgets)if(w.id.equals(h.id))return false;return true;});updateAlarmText();}
 void renderSettings(){rows.addView(label("Connection",18,INK));LinearLayout c=new LinearLayout(this);action(c,"Connect / Demo",this::connection);action(c,"Disconnect",()->{wanted=false;demo=false;stopSession();histories.clear();});actions(rows,c);EditText hb=field(rows,"Heartbeat tag (optional; publish regularly)",heartbeat,1);rows.addView(button("Apply heartbeat",()->{String h=hb.getText().toString().trim();if(!h.isEmpty()&&!validTag(h)){toast("Invalid heartbeat tag");return;}heartbeat=h;save();restart();toast("Heartbeat saved");}));rows.addView(label("Appearance",18,INK));LinearLayout themes=new LinearLayout(this);for(String t:new String[]{"System","Dark","Light"})action(themes,(theme.equals(t)?"● ":"")+t,()->{if(!theme.equals(t)){theme=t;save();recreate();}});actions(rows,themes);
  CheckBox gl=new CheckBox(this);gl.setTextColor(INK);gl.setText("Glass-style cards");gl.setChecked(glass);gl.setOnCheckedChangeListener((v,on)->{glass=on;save();makeUi();});rows.addView(gl);
  CheckBox k=new CheckBox(this);k.setTextColor(INK);k.setText("Immersive dashboard in Run mode");k.setChecked(kiosk);k.setOnCheckedChangeListener((v,on)->{kiosk=on;save();});rows.addView(k);
  EditText rate=field(rows,"Refresh interval (ms)",String.valueOf(refresh),2),timeout=field(rows,"Stale timeout (ms)",String.valueOf(stale),2);rows.addView(button("Apply timing",()->{try{int r=Integer.parseInt(rate.getText().toString()),t=Integer.parseInt(timeout.getText().toString());if(r<100||r>2000||t<500||t>60000)throw new IllegalArgumentException();refresh=r;stale=t;save();toast("Timing saved");}catch(Exception e){toast("Refresh 100–2000; stale 500–60000 ms");}}));
  renderBackup();rows.addView(label("Read-only DSTP · one server · no control writes",12,MUTED));
 }
 EditText field(LinearLayout box,String name,String value,int type){TextView l=label(name,12,MUTED);box.addView(l);EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setText(value);e.setInputType(type);box.addView(e);return e;}
 LinearLayout form(){LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(18),dp(8),dp(18),dp(8));return box;}
 ScrollView wrap(LinearLayout box){ScrollView s=new ScrollView(this);s.addView(box);return s;}
 void connection(){LinearLayout b=form();EditText h=field(b,"Tailscale IP or MagicDNS hostname",host,1);EditText p=field(b,"TCP port",String.valueOf(port),2);
  b.addView(label("Connect Tailscale separately. Use a trusted LAN or tailnet only.",12,MUTED));
  AlertDialog d=dialog().setTitle("DataSocket connection").setView(wrap(b)).setNegativeButton("Cancel",null).setNeutralButton("Demo",(x,y)->{stopSession();wanted=false;demo=true;histories.clear();}).setPositiveButton("Connect",null).create();
  d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{try{String a=h.getText().toString().trim();int n=Integer.parseInt(p.getText().toString());if(a.isEmpty()||a.contains("/")||a.contains(" ")||n<1||n>65535)throw new IllegalArgumentException();host=a;port=n;save();demo=false;wanted=true;restart();d.dismiss();}catch(Exception ex){toast("Enter a valid host and port");}}));d.show();
 }
 static boolean validTag(String a){return !a.isEmpty()&&a.length()<=512&&!a.startsWith("dstp://")&&!a.contains("\n")&&!a.contains("\r")&&java.nio.charset.StandardCharsets.ISO_8859_1.newEncoder().canEncode(a);}
 Set<String> allTags(){Set<String> all=new LinkedHashSet<>(tags);if(!heartbeat.isEmpty())all.add(heartbeat);for(Widget w:widgets)if(!w.kind.equals("Section"))all.add(w.item);return all;}
 String tagSummary(String item){
  if(session==null)return "Not connected";
  Session.Sample s=session.samples.get(item);
  if(s==null)return session.ack.contains(item)?"Waiting for data":"Waiting for acknowledgement";
  if(s.error!=null)return s.error;
  if(!session.ack.contains(item))return "Waiting for acknowledgement";
  String q=System.nanoTime()/1000000-s.time>stale?"STALE • ":"LIVE • ";
  return q+Binding.describe(s.value)+" • "+Binding.preview(s.value)+" • "+Math.max(0,System.nanoTime()/1000000-s.time)+" ms ago";
 }
 void tagManager(){
  LinearLayout b=form();b.addView(label("One item name per line. Tags used by indicators are subscribed automatically, even if omitted here.",12,MUTED));
  EditText names=new EditText(this);names.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);names.setMinLines(4);names.setText(android.text.TextUtils.join("\n",tags));b.addView(names);
  b.addView(label("Subscribed tags (live snapshot)",14,INK));
  for(String item:allTags()){b.addView(label(item,13,INK));b.addView(label(tagSummary(item),11,MUTED));}
  AlertDialog d=dialog().setTitle("DataSocket tags").setView(wrap(b)).setNegativeButton("Cancel",null).setNeutralButton("Refresh",(x,y)->tagManager()).setPositiveButton("Save",null).create();
  d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{LinkedHashSet<String> next=new LinkedHashSet<>();for(String line:names.getText().toString().split("\\r?\\n")){String s=line.trim();if(s.isEmpty())continue;if(!validTag(s)){toast("Invalid tag: "+s);return;}next.add(s);}if(next.size()>80){toast("Maximum 80 independent tags");return;}tags.clear();tags.addAll(next);save();restart();d.dismiss();}));d.show();
 }
 void configure(Widget original){
  if(original==null&&widgets.size()>=300){toast("Maximum 300 indicators");return;}Widget w=original==null?new Widget():original;if(original==null)w.page=page;LinearLayout b=form();
  EditText name=field(b,"Label",w.title,1);
  b.addView(label("Select a saved tag or enter an item name",12,MUTED));
  AutoCompleteTextView item=new AutoCompleteTextView(this);item.setSingleLine(true);item.setThreshold(0);item.setText(w.item);item.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_dropdown_item_1line,new ArrayList<>(allTags())));b.addView(item);
  b.addView(button("Choose tag",()->{String[] available=allTags().toArray(new String[0]);if(available.length==0){toast("No saved tags");return;}dialog().setTitle("Select DataSocket tag").setItems(available,(x,i)->item.setText(available[i])).show();}));
  EditText index=field(b,"Array index (blank = direct / whole array)",w.index<0?"":String.valueOf(w.index),2);
  TextView preview=label("",12,MUTED);b.addView(preview);
  Runnable updatePreview=()->{String s=item.getText().toString().trim();preview.setText(tagSummary(s));};
  item.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){updatePreview.run();}public void afterTextChanged(android.text.Editable e){}});updatePreview.run();
  EditText unit=field(b,"Unit",w.unit,1);
  b.addView(label("Indicator type",12,MUTED));Spinner kind=new Spinner(this);kind.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,KINDS));kind.setSelection(Math.max(0,Arrays.asList(KINDS).indexOf(w.kind)));b.addView(kind);
  EditText min=field(b,"Minimum",String.valueOf(w.min),8194|4096),max=field(b,"Maximum",String.valueOf(w.max),8194|4096),dec=field(b,"Decimal places (0–6)",String.valueOf(w.decimals),2);
  EditText width=field(b,"Width (3–12 columns)",String.valueOf(w.cols),2),height=field(b,"Height (3–16 rows)",String.valueOf(w.height),2),group=field(b,"Group name",w.group,1);
  CheckBox lock=new CheckBox(this);lock.setTextColor(INK);lock.setText("Lock position and size");lock.setChecked(w.locked);b.addView(lock);
  CheckBox alarm=new CheckBox(this);alarm.setTextColor(INK);alarm.setText("Alarm on out of range / Boolean true");alarm.setChecked(w.alarm);b.addView(alarm);
  if(original!=null){LinearLayout line=new LinearLayout(this);action(line,"Duplicate",()->{try{if(widgets.size()>=300){toast("Maximum 300 widgets");return;}Widget copy=Widget.read(w.json());copy.id=UUID.randomUUID().toString();copy.x=-1;copy.y=-1;copy.locked=false;widgets.add(copy);normalize();save();render();toast("Duplicated");}catch(JSONException ignored){}});action(line,"Bring front",()->{widgets.remove(w);widgets.add(w);save();render();});action(line,"Send back",()->{widgets.remove(w);widgets.add(0,w);save();render();});actions(b,line);}
  AlertDialog.Builder builder=dialog().setTitle(original==null?"Add indicator":"Configure indicator").setView(wrap(b)).setNegativeButton("Cancel",null).setPositiveButton("Save",null);
  if(original!=null)builder.setNeutralButton("Delete",(x,y)->{widgets.remove(w);histories.removeIf(k->k.id.equals(w.id));save();render();restart();});
  AlertDialog d=builder.create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{try{
   String a=item.getText().toString().trim(),n=name.getText().toString().trim();double lo=Double.parseDouble(min.getText().toString()),hi=Double.parseDouble(max.getText().toString());int digits=Integer.parseInt(dec.getText().toString());String ix=index.getText().toString().trim();int idx=ix.isEmpty()?-1:Integer.parseInt(ix);if(!ix.isEmpty()&&(idx<0||idx>65535))throw new IllegalArgumentException();
   if(a.isEmpty()||a.length()>512||a.startsWith("dstp://")||!java.nio.charset.StandardCharsets.ISO_8859_1.newEncoder().canEncode(a)||n.isEmpty()||!Double.isFinite(lo)||!Double.isFinite(hi)||!(hi>lo)||!Double.isFinite(hi-lo)||digits<0||digits>6)throw new IllegalArgumentException();
   int wc=Integer.parseInt(width.getText().toString()),hc=Integer.parseInt(height.getText().toString());if(wc<3||wc>12||hc<3||hc>16)throw new IllegalArgumentException();w.cols=wc;w.height=hc;w.group=group.getText().toString().trim();w.locked=lock.isChecked();w.alarm=alarm.isChecked();w.index=idx;w.title=n;w.item=a;w.unit=unit.getText().toString();w.kind=kind.getSelectedItem().toString();w.min=lo;w.max=hi;w.decimals=digits;
   if(original==null)widgets.add(w);normalize();histories.removeIf(k->k.id.equals(w.id));save();render();restart();d.dismiss();
  }catch(Exception e){toast("Check item, label, range and decimals");}}));d.show();
 }
 void stopSession(){if(session!=null){session.close();session=null;}}
 void restart(){stopSession();histories.clear();if(!wanted||demo)return;Set<String> items=allTags();if(items.isEmpty())return;session=new Session();session.start(host,port,items);}
 final Runnable tick=new Runnable(){public void run(){if(status!=null){status.setText(demo?"DEMO • simulated values":session==null?"Disconnected":session.status+"  •  "+host+":"+port+(heartbeat.isEmpty()?"":"\nHeartbeat: "+tagSummary(heartbeat)));status.setTextColor(demo?WARN:session!=null&&!heartbeat.isEmpty()&&!tagSummary(heartbeat).startsWith("LIVE")?WARN:MUTED);}
  capture();for(Panel p:panels.values())p.invalidate();for(Map.Entry<String,TextView> e:tagViews.entrySet())e.getValue().setText(tagSummary(e.getKey()));ui.postDelayed(this,refresh);}};
 @Override protected void onStart(){super.onStart();if(wanted&&!demo&&session==null)restart();}
 @Override protected void onStop(){stopSession();super.onStop();}
 @Override protected void onDestroy(){ui.removeCallbacks(tick);stopSession();super.onDestroy();}
 @Override public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);makeUi();}
 class Panel extends View {
  final Widget w;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Panel(Widget w){super(MainActivity.this);this.w=w;setBackground(glassCard());setContentDescription(w.title+" "+w.kind);if(edit&&screen.equals("Dashboard")){setClickable(true);setOnClickListener(v->configure(w));}}
  int dragMode=0,ox,oy,ow,oh;float sx,sy;final Map<Widget,int[]> groupStart=new LinkedHashMap<>();
  @Override public boolean onTouchEvent(MotionEvent e){
   if(!edit||!screen.equals("Dashboard"))return super.onTouchEvent(e);
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:dragMode=0;if(!w.locked&&e.getX()>getWidth()-dp(30)){if(e.getY()<dp(35))dragMode=1;else if(e.getY()>getHeight()-dp(35))dragMode=2;}sx=e.getRawX();sy=e.getRawY();ox=w.x;oy=w.y;ow=w.cols;oh=w.height;groupStart.clear();if(dragMode==1&&groupMove&&!w.group.isEmpty())for(Widget member:pageWidgets())if(!member.locked&&member.group.equals(w.group))groupStart.put(member,new int[]{member.x,member.y});if(dragMode!=0)getParent().requestDisallowInterceptTouchEvent(true);return true;
    case MotionEvent.ACTION_MOVE:if(dragMode==0)return true;int dx=Math.round((e.getRawX()-sx)/Math.max(1,cell)),dy=Math.round((e.getRawY()-sy)/dp(42));if(dragMode==1){if(groupStart.isEmpty()){w.x=LayoutRules.clamp(ox+dx,0,12-w.cols);w.y=LayoutRules.clamp(oy+dy,0,5000-w.height);}else{int loX=-12,hiX=12,loY=-5000,hiY=5000;for(Map.Entry<Widget,int[]> entry:groupStart.entrySet()){Widget m=entry.getKey();int[] pos=entry.getValue();loX=Math.max(loX,-pos[0]);hiX=Math.min(hiX,12-m.cols-pos[0]);loY=Math.max(loY,-pos[1]);hiY=Math.min(hiY,5000-m.height-pos[1]);}dx=LayoutRules.clamp(dx,loX,hiX);dy=LayoutRules.clamp(dy,loY,hiY);for(Map.Entry<Widget,int[]> entry:groupStart.entrySet()){Widget m=entry.getKey();m.x=entry.getValue()[0]+dx;m.y=entry.getValue()[1]+dy;Panel panel=panels.get(m.id);if(panel!=null)panel.setLayoutParams(position(m));}}}else{w.cols=LayoutRules.clamp(ow+dx,3,12-w.x);w.height=LayoutRules.clamp(oh+dy,LayoutRules.minHeight(w.kind),16);}setLayoutParams(position(w));int endY=w.y+w.height;for(Widget m:groupStart.keySet())endY=Math.max(endY,m.y+m.height);if(canvas!=null&&canvas.getLayoutParams().height<dp((endY+2)*42)){canvas.getLayoutParams().height=dp((endY+2)*42);canvas.requestLayout();}return true;
    case MotionEvent.ACTION_UP:if(dragMode==0){if(Math.abs(e.getRawX()-sx)<dp(12)&&Math.abs(e.getRawY()-sy)<dp(12))performClick();}else{dragMode=0;getParent().requestDisallowInterceptTouchEvent(false);save();}return true;
    case MotionEvent.ACTION_CANCEL:if(dragMode!=0){w.x=ox;w.y=oy;w.cols=ow;w.height=oh;for(Map.Entry<Widget,int[]> entry:groupStart.entrySet()){Widget m=entry.getKey();m.x=entry.getValue()[0];m.y=entry.getValue()[1];Panel panel=panels.get(m.id);if(panel!=null)panel.setLayoutParams(position(m));}setLayoutParams(position(w));getParent().requestDisallowInterceptTouchEvent(false);}dragMode=0;return true;
   }return true;
  }
  @Override public boolean performClick(){super.performClick();return true;}
  @Override public void draw(Canvas c){super.draw(c);if(edit&&screen.equals("Dashboard")){p.setStyle(Paint.Style.FILL);if(w.locked){text(c,"L",getWidth()-dp(20),dp(20),MUTED,11);}else{p.setColor(ACCENT);float x=getWidth()-dp(17),y=dp(17);c.drawCircle(x,y,dp(3),p);c.drawCircle(x-dp(7),y,dp(2),p);c.drawCircle(x+dp(7),y,dp(2),p);p.setStrokeWidth(dp(2));c.drawLine(getWidth()-dp(22),getHeight()-dp(6),getWidth()-dp(6),getHeight()-dp(22),p);c.drawLine(getWidth()-dp(14),getHeight()-dp(6),getWidth()-dp(6),getHeight()-dp(14),p);}}}
  void text(Canvas c,String s,float x,float y,int color,float size){p.setColor(color);p.setTextSize(dp(size));p.setStyle(Paint.Style.FILL);c.drawText(s,x,y,p);}
  String fit(String s,float max,float size){p.setTextSize(dp(size));if(p.measureText(s)<=max)return s;int n=p.breakText(s,true,Math.max(0,max-p.measureText("…")),null);return s.substring(0,Math.max(0,n))+"…";}
  double fraction(double n){return Math.max(0,Math.min(1,(n-w.min)/(w.max-w.min)));}
  String format(Object v){if(v instanceof Number){double n=((Number)v).doubleValue();return Double.isFinite(n)?String.format(Locale.US,"%."+w.decimals+"f",n):"Invalid";}return String.valueOf(v);}
  void centered(Canvas c,String s,float x,float y,int color,float size){
   p.setTextAlign(Paint.Align.CENTER);text(c,s,x,y,color,size);p.setTextAlign(Paint.Align.LEFT);
  }
  String scaleText(double v){double a=Math.abs(v);if(a>=100000||(a>0&&a<0.01))return String.format(Locale.US,"%.2g",v);java.text.DecimalFormat f=new java.text.DecimalFormat("0.##",java.text.DecimalFormatSymbols.getInstance(Locale.US));return f.format(v);}
  void dial(Canvas c,Double value,float left,float right,float bottom,String issue){
   float cx=getWidth()/2f,top=dp(46),r=Math.min((right-left)/2-dp(5),(bottom-top-dp(49))/2),cy=top+r;
   if(r<dp(23)){centered(c,value==null?"—":format(value),cx,dp(90),INK,20);return;}
   p.setStyle(Paint.Style.FILL);p.setColor(FACE);c.drawCircle(cx,cy,r+dp(3),p);
   p.setColor(BORDER);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawCircle(cx,cy,r+dp(3),p);
   RectF arc=new RectF(cx-r+dp(6),cy-r+dp(6),cx+r-dp(6),cy+r-dp(6));
   p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(dp(5));p.setColor(TRACK);c.drawArc(arc,DialScale.START,DialScale.SWEEP,false,p);
   boolean rangeOk=value!=null&&!DialScale.outside(value,w.min,w.max);
   if(value!=null){p.setColor(rangeOk?ACCENT:WARN);c.drawArc(arc,DialScale.START,(float)(DialScale.SWEEP*DialScale.fraction(value,w.min,w.max)),false,p);}
   p.setStrokeCap(Paint.Cap.BUTT);
   int ticks=20;for(int i=0;i<=ticks;i++){
    double angle=Math.toRadians(DialScale.START+DialScale.SWEEP*i/(double)ticks);
    boolean major=i%5==0;float outer=r-dp(12),inner=outer-dp(major?7:3);
    p.setColor(major?INK:MUTED);p.setStrokeWidth(dp(major?1.5f:0.8f));c.drawLine(cx+outer*(float)Math.cos(angle),cy+outer*(float)Math.sin(angle),cx+inner*(float)Math.cos(angle),cy+inner*(float)Math.sin(angle),p);
    if(major&&(r>=dp(60)||i==0||i==10||i==20)){
     float rr=r-dp(24),xx=cx+rr*(float)Math.cos(angle),yy=cy+rr*(float)Math.sin(angle)+dp(3);
     centered(c,scaleText(w.min+(w.max-w.min)*i/(double)ticks),xx,yy,MUTED,r>=dp(60)?9:7);
    }
   }
   if(value!=null){
    double angle=Math.toRadians(DialScale.angle(value,w.min,w.max));float dx=(float)Math.cos(angle),dy=(float)Math.sin(angle),length=r-dp(17);
    Path needle=new Path();needle.moveTo(cx+length*dx,cy+length*dy);needle.lineTo(cx-dy*dp(3)-dx*dp(7),cy+dx*dp(3)-dy*dp(7));needle.lineTo(cx+dy*dp(3)-dx*dp(7),cy-dx*dp(3)-dy*dp(7));needle.close();
    p.setStyle(Paint.Style.FILL);p.setColor(rangeOk?0xffff735c:WARN);c.drawPath(needle,p);
    p.setColor(INK);c.drawCircle(cx,cy,dp(5),p);p.setColor(FACE);c.drawCircle(cx,cy,dp(2),p);
   }
   String number=value==null?"—":format(value);
   centered(c,fit(number,right-left,23),cx,bottom-dp(30),value==null?MUTED:rangeOk?INK:WARN,23);
   String detail=issue!=null?issue:value!=null&&!rangeOk?"OUT OF RANGE"+(w.unit.isEmpty()?"":" · "+w.unit):w.unit;
   centered(c,fit(detail,right-left,11),cx,bottom-dp(15),issue!=null||value!=null&&!rangeOk?WARN:MUTED,11);
  }
  void instrument(Canvas c,double v,String number,float x,float right,float bottom){
   float cx=getWidth()/2f,top=dp(48),bt=bottom-dp(46),f=(float)fraction(v);if(bt-top<dp(10)){centered(c,number,cx,dp(80),INK,18);return;}
   p.setStyle(Paint.Style.FILL);p.setColor(TRACK);
   if(w.kind.equals("Ring")){float r=Math.min((right-x)/2-dp(9),(bt-top)/2-dp(5)),cy=top+(bt-top)/2;if(r>0){RectF rect=new RectF(cx-r,cy-r,cx+r,cy+r);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(8));c.drawCircle(cx,cy,r,p);p.setColor(ACCENT);c.drawArc(rect,-90,f*360,false,p);p.setStyle(Paint.Style.FILL);centered(c,Math.round(f*100)+"%",cx,cy+dp(5),INK,14);}}
   else{float half=Math.min(dp(w.kind.equals("Tank")?27:9),(right-x)/4);RectF rect=new RectF(cx-half,top,cx+half,bt);c.drawRoundRect(rect,dp(5),dp(5),p);p.setColor(ACCENT);c.save();c.clipRect(rect);c.drawRect(cx-half,bt-(bt-top)*f,cx+half,bt,p);c.restore();if(w.kind.equals("Thermometer"))c.drawCircle(cx,bt,dp(13),p);p.setColor(MUTED);p.setStrokeWidth(dp(1));for(int i=0;i<=4;i++){float y=bt-(bt-top)*i/4;c.drawLine(cx+half+dp(3),y,cx+half+dp(7),y,p);} }
   centered(c,fit(number,right-x,20),cx,bottom-dp(25),DialScale.outside(v,w.min,w.max)?WARN:INK,20);centered(c,fit(w.unit,right-x,11),cx,bottom-dp(10),MUTED,11);
  }
  @Override protected void onDraw(Canvas c){super.onDraw(c);float x=dp(10),right=getWidth()-x,y=dp(24),bottom=getHeight()-dp(12);
   text(c,fit(w.title,right-x-(edit&&screen.equals("Dashboard")?dp(23):0),13),x,y,INK,13);if(w.kind.equals("Section")){text(c,fit(w.group,right-x,12),x,y+dp(23),MUTED,12);return;}text(c,fit((w.group.isEmpty()?"":w.group+" · ")+w.item+(w.index>=0?"["+w.index+"]":""),right-x,10),x,y+dp(15),MUTED,10);
   long now=System.nanoTime()/1000000;Session.Sample sample=session==null?null:session.samples.get(w.item);
   Object value=sample==null?null:sample.value;String quality=sample==null?"NO DATA":sample.error!=null?"ERROR":now-sample.time>stale?"STALE":!session.ack.contains(w.item)?"AWAIT ACK":"LIVE";
   String bindingError=null;
   if(demo){double f=(Math.sin(now/2000.0+w.item.hashCode()%9+w.index)+1)/2;value=Binding.demo(w.kind,w.min,w.max,f);quality="DEMO";}
   else if(quality.equals("LIVE")){try{value=Binding.select(value,w.index,w.kind);}catch(IllegalArgumentException e){quality="BIND ERROR";bindingError=e.getMessage();value=null;}}
   boolean good=quality.equals("LIVE")||quality.equals("DEMO");int color=good?ACCENT:WARN;
   text(c,quality,x,bottom,color,10);
   if(w.kind.equals("Gauge")){Double v=good&&value instanceof Number&&Double.isFinite(((Number)value).doubleValue())?((Number)value).doubleValue():null;String issue=bindingError!=null?bindingError:sample!=null&&sample.error!=null?sample.error:good&&v==null?"Numeric value required":null;dial(c,v,x,right,bottom,issue);return;}
   if(value==null||!good){text(c,"—",x,dp(86),MUTED,28);if(bindingError!=null)text(c,fit(bindingError,right-x,10),x,dp(108),WARN,10);else if(sample!=null&&sample.error!=null)text(c,fit(sample.error,right-x,10),x,dp(108),WARN,10);return;}
   if(w.kind.equals("LED")||w.kind.equals("Status")){boolean valid=value instanceof Boolean||value instanceof Number;if(!valid){text(c,"TYPE MISMATCH",x,dp(82),WARN,11);return;}boolean on=value instanceof Boolean?(Boolean)value:((Number)value).doubleValue()!=0;p.setColor(on?ACCENT:0xff64748b);float cy=Math.min(bottom-dp(20),dp(82));p.setShader(new RadialGradient(x+dp(14),cy,dp(16),new int[]{on?0xffb3fff0:0xffb0bac1,on?ACCENT:0xff64748b,FACE},null,Shader.TileMode.CLAMP));c.drawCircle(x+dp(14),cy,dp(15),p);p.setShader(null);text(c,on?"ON":"OFF",x+dp(35),cy+dp(5),INK,16);return;}
   if(w.kind.equals("Table")||w.kind.equals("Boolean matrix")){List<?> list=(List<?>)value;float yy=dp(55);if(list.isEmpty())text(c,"Empty array",x,yy,MUTED,11);for(int i=0;i<list.size()&&i<64&&yy<bottom-dp(6);i++,yy+=dp(21)){Object o=list.get(i);text(c,"["+i+"]",x,yy,MUTED,10);if(o instanceof Boolean){p.setColor((Boolean)o?ACCENT:TRACK);c.drawCircle(x+dp(35),yy-dp(4),dp(5),p);}text(c,fit(Binding.shortValue(o),Math.max(dp(10),right-x-dp(46)),12),x+dp(46),yy,INK,12);}return;}
   if(w.kind.equals("Donut")){List<?> list=(List<?>)value;if(list.size()>128){text(c,"Maximum 128 slices",x,dp(76),MUTED,11);return;}double sum=0;for(Object v:list)sum+=Math.max(0,((Number)v).doubleValue());if(!Double.isFinite(sum)||sum<=0){text(c,"No positive values",x,dp(76),MUTED,11);return;}float radius=Math.min((right-x)/2-dp(6),(bottom-dp(48))/2-dp(4)),cx=getWidth()/2f,cy=dp(46)+radius;if(radius>dp(10)){RectF box=new RectF(cx-radius,cy-radius,cx+radius,cy+radius);int[] palette={ACCENT,0xff648df0,0xffe5a751,0xffb681e8,0xffdb7385};float start=-90;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(12));for(int i=0;i<list.size();i++){float sweep=(float)(360*Math.max(0,((Number)list.get(i)).doubleValue())/sum);p.setColor(palette[i%palette.length]);c.drawArc(box,start,sweep,false,p);start+=sweep;}p.setStyle(Paint.Style.FILL);}return;}
   if(w.kind.equals("XY")){List<?> list=(List<?>)value;float top=dp(50),bt=bottom-dp(15);p.setColor(TRACK);c.drawLine(x,bt,right,bt,p);c.drawLine(x,top,x,bt,p);p.setColor(ACCENT);for(int i=2;i+1<list.size()&&i<2048;i+=2){double ax=((Number)list.get(i-2)).doubleValue(),ay=((Number)list.get(i-1)).doubleValue(),bx=((Number)list.get(i)).doubleValue(),by=((Number)list.get(i+1)).doubleValue();if(Double.isFinite(ax)&&Double.isFinite(ay)&&Double.isFinite(bx)&&Double.isFinite(by))c.drawLine(x+(right-x)*(float)fraction(ax),bt-(bt-top)*(float)fraction(ay),x+(right-x)*(float)fraction(bx),bt-(bt-top)*(float)fraction(by),p);}return;}
   if(w.kind.equals("Trend")||w.kind.equals("Array")||w.kind.equals("Waveform")){
    List<Double> points=new ArrayList<>();if(value instanceof List){for(Object o:(List<?>)value){if(o instanceof Number&&Double.isFinite(((Number)o).doubleValue()))points.add(((Number)o).doubleValue());else points.add(Double.NaN);if(points.size()>=1024)break;}}
    else if(value instanceof Number&&w.kind.equals("Trend")){points.addAll(history(w.id).values);if(screen.equals("Trends")&&!points.isEmpty()){int end=Math.max(1,points.size()-Math.min(trendOffset,points.size()-1));int start=Math.max(0,end-trendWindow);points=new ArrayList<>(points.subList(start,end));}}
    else {text(c,"TYPE MISMATCH",x,dp(82),WARN,11);return;}
    float top=dp(50),bt=bottom-dp(15);p.setColor(TRACK);p.setStrokeWidth(dp(1));c.drawLine(x,bt,right,bt,p);c.drawLine(x,top,x,bt,p);p.setColor(ACCENT);p.setStrokeWidth(dp(2));
    for(int i=1;i<points.size();i++){double a=points.get(i-1),b=points.get(i);if(Double.isFinite(a)&&Double.isFinite(b))c.drawLine(x+(right-x)*(i-1)/(points.size()-1),bt-(bt-top)*(float)fraction(a),x+(right-x)*i/(points.size()-1),bt-(bt-top)*(float)fraction(b),p);}return;
   }
   if(w.kind.equals("Text")){text(c,fit(String.valueOf(value),right-x,16),x,dp(82),INK,16);return;}
   if(!(value instanceof Number)||!Double.isFinite(((Number)value).doubleValue())){text(c,"TYPE MISMATCH",x,dp(82),WARN,11);return;}
   double n=((Number)value).doubleValue();String number=format(value);if(w.kind.equals("Thermometer")||w.kind.equals("Tank")||w.kind.equals("Ring")){instrument(c,n,number,x,right,bottom);return;}
   if(w.kind.equals("Digital"))p.setTypeface(Typeface.MONOSPACE);text(c,fit(number,right-x,24),x,dp(76),INK,24);p.setTypeface(Typeface.DEFAULT);text(c,fit(w.unit,right-x,11),x,dp(93),MUTED,11);
   if(w.kind.equals("Bar")){float top=dp(105),bt=top+dp(8);p.setColor(TRACK);c.drawRoundRect(x,top,right,bt,dp(4),dp(4),p);p.setColor(ACCENT);c.drawRoundRect(x,top,x+(right-x)*(float)fraction(n),bt,dp(4),dp(4),p);}
  }
 }
}
