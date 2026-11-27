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
 static final int BG=0xff101821,CARD=0xff1c2937,INK=0xffe6edf4,MUTED=0xffa1b5c6,ACCENT=0xff45d6b3,WARN=0xffffbd66;
 static final String[] KINDS={"Numeric","LED","Text","Gauge","Bar","Trend","Array"};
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
  double min=0,max=3000; int decimals=1,index=-1;
  JSONObject json() throws JSONException{return new JSONObject().put("id",id).put("title",title).put("item",item).put("unit",unit).put("kind",kind).put("min",min).put("max",max).put("decimals",decimals).put("index",index);}
  static Widget read(JSONObject o){Widget w=new Widget();w.id=o.optString("id",w.id);w.title=o.optString("title",w.title);w.item=o.optString("item",w.item);w.unit=o.optString("unit",w.unit);w.kind=o.optString("kind",w.kind);w.min=o.optDouble("min",0);w.max=o.optDouble("max",3000);w.decimals=Math.max(0,Math.min(6,o.optInt("decimals",1)));w.index=Math.max(-1,o.optInt("index",-1));return w;}
 }
 static class SampleHistory {String id;ArrayDeque<Double> values=new ArrayDeque<>();long last=Long.MIN_VALUE;SampleHistory(String id){this.id=id;}}
 SampleHistory history(String id){for(SampleHistory h:histories)if(h.id.equals(id))return h;SampleHistory h=new SampleHistory(id);histories.add(h);return h;}
 int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
 TextView label(String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);return t;}
 GradientDrawable shape(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("dashboard_v1",MODE_PRIVATE);load();makeUi();ui.post(tick);}
 void load(){host=prefs.getString("host","");port=prefs.getInt("port",3015);columns=prefs.getInt("columns",2);
  try{JSONArray t=new JSONArray(prefs.getString("tags","[]"));for(int i=0;i<t.length()&&i<80;i++){String s=t.getString(i);if(validTag(s))tags.add(s);}}catch(JSONException ignored){}
  try{JSONArray a=new JSONArray(prefs.getString("widgets","[]"));for(int i=0;i<a.length()&&i<80;i++)widgets.add(Widget.read(a.getJSONObject(i)));}catch(JSONException ignored){}
  if(!prefs.contains("widgets")){Widget a=new Widget();a.title="Input speed";widgets.add(a);Widget b=new Widget();b.title="Input torque";b.item="MotorTorque";b.unit="Nm";b.max=1000;widgets.add(b);Widget c=new Widget();c.title="Running";c.item="Running";c.kind="LED";c.unit="";widgets.add(c);Widget d=new Widget();d.title="Speed trend";d.kind="Trend";widgets.add(d);}
 }
 void save(){try{JSONArray a=new JSONArray();for(Widget w:widgets)a.put(w.json());prefs.edit().putString("host",host).putInt("port",port).putInt("columns",columns).putString("widgets",a.toString()).putString("tags",new JSONArray(tags).toString()).apply();}catch(JSONException e){toast("Layout save failed");}}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(12);b.setOnClickListener(v->r.run());return b;}
 void makeUi(){
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);root.setPadding(dp(10),dp(8),dp(10),dp(8));setContentView(root);
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
  TextView title=label("LabVIEW  /  Front panel",18,INK);header.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));header.addView(button(edit?"Run":"Edit",()->{edit=!edit;makeUi();}));
  root.addView(header);
  status=label("Disconnected",12,MUTED);status.setPadding(dp(6),dp(4),dp(6),dp(8));root.addView(status);
  toolbar=new LinearLayout(this);toolbar.setOrientation(LinearLayout.HORIZONTAL);
  toolbar.addView(button("Connect",this::connection));toolbar.addView(button("Disconnect",()->{wanted=false;demo=false;stopSession();histories.clear();}));
  if(edit){toolbar.addView(button("+ Add",()->configure(null)));toolbar.addView(button("Tags",this::tagManager));toolbar.addView(button("Grid",()->{columns=columns==1?2:columns==2?3:1;save();render();}));}
  if(edit){HorizontalScrollView h=new HorizontalScrollView(this);h.setHorizontalScrollBarEnabled(false);h.addView(toolbar);root.addView(h);TextView hint=label("Tap to configure • Hold and drag to reorder",11,MUTED);root.addView(hint);}
  else {HorizontalScrollView h=new HorizontalScrollView(this);h.addView(toolbar);root.addView(h);}
  scroll=new ScrollView(this);rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));render();
 }
 void render(){rows.removeAllViews();panels.clear();
  if(widgets.isEmpty()){rows.addView(label("No indicators. Switch to Edit and select + Add.",14,MUTED));return;}
  int cols=Math.min(columns,Math.max(1,getResources().getConfiguration().screenWidthDp/110));
  for(int i=0;i<widgets.size();i+=cols){
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);rows.addView(row,new LinearLayout.LayoutParams(-1,-2));
   int height=155;for(int k=i;k<Math.min(i+cols,widgets.size());k++)if(widgets.get(k).kind.equals("Gauge"))height=230;
   for(int j=0;j<cols;j++){
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(height),1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
    if(i+j>=widgets.size()){row.addView(new View(this),lp);continue;}
    Widget w=widgets.get(i+j);Panel p=new Panel(w);panels.put(w.id,p);row.addView(p,lp);
    if(edit){p.setOnClickListener(v->configure(w));p.setOnLongClickListener(v->v.startDragAndDrop(ClipData.newPlainText("indicator",w.id),new View.DragShadowBuilder(v),w.id,0));
     p.setOnDragListener((v,e)->{switch(e.getAction()){case DragEvent.ACTION_DRAG_STARTED:return e.getLocalState() instanceof String;case DragEvent.ACTION_DRAG_ENTERED:v.setAlpha(.65f);return true;case DragEvent.ACTION_DRAG_EXITED:case DragEvent.ACTION_DRAG_ENDED:v.setAlpha(1);return true;case DragEvent.ACTION_DROP:v.setAlpha(1);String id=(String)e.getLocalState();int from=-1;for(int k=0;k<widgets.size();k++)if(widgets.get(k).id.equals(id))from=k;int to=widgets.indexOf(w);if(from>=0&&to>=0&&from!=to){Widget moved=widgets.remove(from);widgets.add(to,moved);save();render();}return true;default:return true;}});
    }
   }
  }
 }
 EditText field(LinearLayout box,String name,String value,int type){TextView l=label(name,12,MUTED);box.addView(l);EditText e=new EditText(this);e.setSingleLine(true);e.setText(value);e.setInputType(type);box.addView(e);return e;}
 LinearLayout form(){LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(18),dp(8),dp(18),dp(8));return box;}
 ScrollView wrap(LinearLayout box){ScrollView s=new ScrollView(this);s.addView(box);return s;}
 void connection(){LinearLayout b=form();EditText h=field(b,"Tailscale IP or MagicDNS hostname",host,1);EditText p=field(b,"TCP port",String.valueOf(port),2);
  b.addView(label("Connect Tailscale separately. Use a trusted LAN or tailnet only.",12,MUTED));
  AlertDialog d=new AlertDialog.Builder(this).setTitle("DataSocket connection").setView(wrap(b)).setNegativeButton("Cancel",null).setNeutralButton("Demo",(x,y)->{stopSession();wanted=false;demo=true;histories.clear();}).setPositiveButton("Connect",null).create();
  d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{try{String a=h.getText().toString().trim();int n=Integer.parseInt(p.getText().toString());if(a.isEmpty()||a.contains("/")||a.contains(" ")||n<1||n>65535)throw new IllegalArgumentException();host=a;port=n;save();demo=false;wanted=true;restart();d.dismiss();}catch(Exception ex){toast("Enter a valid host and port");}}));d.show();
 }
 static boolean validTag(String a){return !a.isEmpty()&&a.length()<=512&&!a.startsWith("dstp://")&&!a.contains("\n")&&!a.contains("\r")&&java.nio.charset.StandardCharsets.ISO_8859_1.newEncoder().canEncode(a);}
 Set<String> allTags(){Set<String> all=new LinkedHashSet<>(tags);for(Widget w:widgets)all.add(w.item);return all;}
 String tagSummary(String item){
  if(session==null)return "Not connected";
  Session.Sample s=session.samples.get(item);
  if(s==null)return session.ack.contains(item)?"Waiting for data":"Waiting for acknowledgement";
  if(s.error!=null)return s.error;
  if(!session.ack.contains(item))return "Waiting for acknowledgement";
  String q=System.nanoTime()/1000000-s.time>3000?"STALE • ":"LIVE • ";
  return q+Binding.describe(s.value)+" • "+Binding.preview(s.value);
 }
 void tagManager(){
  LinearLayout b=form();b.addView(label("One item name per line. Tags used by indicators are subscribed automatically, even if omitted here.",12,MUTED));
  EditText names=new EditText(this);names.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);names.setMinLines(4);names.setText(android.text.TextUtils.join("\n",tags));b.addView(names);
  b.addView(label("Subscribed tags (live snapshot)",14,INK));
  for(String item:allTags()){b.addView(label(item,13,INK));b.addView(label(tagSummary(item),11,MUTED));}
  AlertDialog d=new AlertDialog.Builder(this).setTitle("DataSocket tags").setView(wrap(b)).setNegativeButton("Cancel",null).setNeutralButton("Refresh",(x,y)->tagManager()).setPositiveButton("Save",null).create();
  d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{LinkedHashSet<String> next=new LinkedHashSet<>();for(String line:names.getText().toString().split("\\r?\\n")){String s=line.trim();if(s.isEmpty())continue;if(!validTag(s)){toast("Invalid tag: "+s);return;}next.add(s);}if(next.size()>80){toast("Maximum 80 independent tags");return;}tags.clear();tags.addAll(next);save();restart();d.dismiss();}));d.show();
 }
 void configure(Widget original){
  if(original==null&&widgets.size()>=80){toast("Maximum 80 indicators");return;}Widget w=original==null?new Widget():original;LinearLayout b=form();
  EditText name=field(b,"Label",w.title,1);
  b.addView(label("Select a saved tag or enter an item name",12,MUTED));
  AutoCompleteTextView item=new AutoCompleteTextView(this);item.setSingleLine(true);item.setThreshold(0);item.setText(w.item);item.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_dropdown_item_1line,new ArrayList<>(allTags())));b.addView(item);
  b.addView(button("Choose tag",()->{String[] available=allTags().toArray(new String[0]);if(available.length==0){toast("No saved tags");return;}new AlertDialog.Builder(this).setTitle("Select DataSocket tag").setItems(available,(x,i)->item.setText(available[i])).show();}));
  EditText index=field(b,"Array index (blank = direct / whole array)",w.index<0?"":String.valueOf(w.index),2);
  TextView preview=label("",12,MUTED);b.addView(preview);
  Runnable updatePreview=()->{String s=item.getText().toString().trim();preview.setText(tagSummary(s));};
  item.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){updatePreview.run();}public void afterTextChanged(android.text.Editable e){}});updatePreview.run();
  EditText unit=field(b,"Unit",w.unit,1);
  b.addView(label("Indicator type",12,MUTED));Spinner kind=new Spinner(this);kind.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,KINDS));kind.setSelection(Math.max(0,Arrays.asList(KINDS).indexOf(w.kind)));b.addView(kind);
  EditText min=field(b,"Minimum",String.valueOf(w.min),8194|4096),max=field(b,"Maximum",String.valueOf(w.max),8194|4096),dec=field(b,"Decimal places (0–6)",String.valueOf(w.decimals),2);
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(original==null?"Add indicator":"Configure indicator").setView(wrap(b)).setNegativeButton("Cancel",null).setPositiveButton("Save",null);
  if(original!=null)builder.setNeutralButton("Delete",(x,y)->{widgets.remove(w);histories.removeIf(k->k.id.equals(w.id));save();render();restart();});
  AlertDialog d=builder.create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{try{
   String a=item.getText().toString().trim(),n=name.getText().toString().trim();double lo=Double.parseDouble(min.getText().toString()),hi=Double.parseDouble(max.getText().toString());int digits=Integer.parseInt(dec.getText().toString());String ix=index.getText().toString().trim();int idx=ix.isEmpty()?-1:Integer.parseInt(ix);if(!ix.isEmpty()&&(idx<0||idx>65535))throw new IllegalArgumentException();
   if(a.isEmpty()||a.length()>512||a.startsWith("dstp://")||!java.nio.charset.StandardCharsets.ISO_8859_1.newEncoder().canEncode(a)||n.isEmpty()||!Double.isFinite(lo)||!Double.isFinite(hi)||!(hi>lo)||!Double.isFinite(hi-lo)||digits<0||digits>6)throw new IllegalArgumentException();
   w.index=idx;w.title=n;w.item=a;w.unit=unit.getText().toString();w.kind=kind.getSelectedItem().toString();w.min=lo;w.max=hi;w.decimals=digits;
   if(original==null)widgets.add(w);histories.removeIf(k->k.id.equals(w.id));save();render();restart();d.dismiss();
  }catch(Exception e){toast("Check item, label, range and decimals");}}));d.show();
 }
 void stopSession(){if(session!=null){session.close();session=null;}}
 void restart(){stopSession();histories.clear();if(!wanted||demo)return;Set<String> items=allTags();if(items.isEmpty())return;session=new Session();session.start(host,port,items);}
 final Runnable tick=new Runnable(){public void run(){if(status!=null){status.setText(demo?"DEMO • simulated values":session==null?"Disconnected":session.status+"  •  "+host+":"+port);status.setTextColor(demo?WARN:MUTED);}
  for(Panel p:panels.values())p.invalidate();ui.postDelayed(this,200);}};
 @Override protected void onStart(){super.onStart();if(wanted&&!demo&&session==null)restart();}
 @Override protected void onStop(){stopSession();super.onStop();}
 @Override protected void onDestroy(){ui.removeCallbacks(tick);stopSession();super.onDestroy();}
 @Override public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);render();}
 class Panel extends View {
  final Widget w;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Panel(Widget w){super(MainActivity.this);this.w=w;setBackground(shape(CARD,10));setContentDescription(w.title+" "+w.kind);}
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
   p.setStyle(Paint.Style.FILL);p.setColor(0xff111c28);c.drawCircle(cx,cy,r+dp(3),p);
   p.setColor(0xff34495d);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawCircle(cx,cy,r+dp(3),p);
   RectF arc=new RectF(cx-r+dp(6),cy-r+dp(6),cx+r-dp(6),cy+r-dp(6));
   p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(dp(5));p.setColor(0xff42566b);c.drawArc(arc,DialScale.START,DialScale.SWEEP,false,p);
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
    p.setColor(INK);c.drawCircle(cx,cy,dp(5),p);p.setColor(0xff27394b);c.drawCircle(cx,cy,dp(2),p);
   }
   String number=value==null?"—":format(value);
   centered(c,fit(number,right-left,23),cx,bottom-dp(30),value==null?MUTED:rangeOk?INK:WARN,23);
   String detail=issue!=null?issue:value!=null&&!rangeOk?"OUT OF RANGE"+(w.unit.isEmpty()?"":" · "+w.unit):w.unit;
   centered(c,fit(detail,right-left,11),cx,bottom-dp(15),issue!=null||value!=null&&!rangeOk?WARN:MUTED,11);
  }
  @Override protected void onDraw(Canvas c){super.onDraw(c);float x=dp(10),right=getWidth()-x,y=dp(24),bottom=getHeight()-dp(12);
   text(c,fit(w.title,right-x,13),x,y,INK,13);text(c,fit(w.item+(w.index>=0?"["+w.index+"]":""),right-x,10),x,y+dp(15),MUTED,10);
   long now=System.nanoTime()/1000000;Session.Sample sample=session==null?null:session.samples.get(w.item);
   Object value=sample==null?null:sample.value;String quality=sample==null?"NO DATA":sample.error!=null?"ERROR":now-sample.time>3000?"STALE":!session.ack.contains(w.item)?"AWAIT ACK":"LIVE";
   String bindingError=null;
   if(demo){double f=(Math.sin(now/2000.0+w.item.hashCode()%9+w.index)+1)/2;value=w.kind.equals("LED")?f>.5:w.kind.equals("Text")?"Test running":w.kind.equals("Array")?Arrays.asList(w.min,w.min+f*(w.max-w.min),w.max):w.min+f*(w.max-w.min);quality="DEMO";}
   else if(quality.equals("LIVE")){try{value=Binding.select(value,w.index,w.kind);}catch(IllegalArgumentException e){quality="BIND ERROR";bindingError=e.getMessage();value=null;}}
   boolean good=quality.equals("LIVE")||quality.equals("DEMO");int color=good?ACCENT:WARN;
   text(c,quality,x,bottom,color,10);
   if(w.kind.equals("Gauge")){Double v=good&&value instanceof Number&&Double.isFinite(((Number)value).doubleValue())?((Number)value).doubleValue():null;String issue=bindingError!=null?bindingError:sample!=null&&sample.error!=null?sample.error:good&&v==null?"Numeric value required":null;dial(c,v,x,right,bottom,issue);return;}
   if(value==null||!good){text(c,"—",x,dp(86),MUTED,28);if(bindingError!=null)text(c,fit(bindingError,right-x,10),x,dp(108),WARN,10);else if(sample!=null&&sample.error!=null)text(c,fit(sample.error,right-x,10),x,dp(108),WARN,10);return;}
   if(w.kind.equals("LED")){boolean valid=value instanceof Boolean||value instanceof Number;if(!valid){text(c,"TYPE MISMATCH",x,dp(82),WARN,11);return;}boolean on=value instanceof Boolean?(Boolean)value:((Number)value).doubleValue()!=0;p.setColor(on?ACCENT:0xff64748b);c.drawCircle(x+dp(14),dp(78),dp(12),p);text(c,on?"ON":"OFF",x+dp(32),dp(83),INK,16);return;}
   if(w.kind.equals("Trend")||w.kind.equals("Array")){
    List<Double> points=new ArrayList<>();if(value instanceof List){for(Object o:(List<?>)value){if(o instanceof Number&&Double.isFinite(((Number)o).doubleValue()))points.add(((Number)o).doubleValue());else points.add(Double.NaN);if(points.size()>=1024)break;}}
    else if(value instanceof Number&&w.kind.equals("Trend")){SampleHistory h=history(w.id);long stamp=demo?now:sample.time;if(stamp!=h.last){h.last=stamp;h.values.add(((Number)value).doubleValue());while(h.values.size()>120)h.values.remove();}points.addAll(h.values);}
    else {text(c,"TYPE MISMATCH",x,dp(82),WARN,11);return;}
    float top=dp(50),bt=bottom-dp(15);p.setColor(0xff42566b);p.setStrokeWidth(dp(1));c.drawLine(x,bt,right,bt,p);c.drawLine(x,top,x,bt,p);p.setColor(ACCENT);p.setStrokeWidth(dp(2));
    for(int i=1;i<points.size();i++){double a=points.get(i-1),b=points.get(i);if(Double.isFinite(a)&&Double.isFinite(b))c.drawLine(x+(right-x)*(i-1)/(points.size()-1),bt-(bt-top)*(float)fraction(a),x+(right-x)*i/(points.size()-1),bt-(bt-top)*(float)fraction(b),p);}return;
   }
   if(w.kind.equals("Text")){text(c,fit(String.valueOf(value),right-x,16),x,dp(82),INK,16);return;}
   if(!(value instanceof Number)||!Double.isFinite(((Number)value).doubleValue())){text(c,"TYPE MISMATCH",x,dp(82),WARN,11);return;}
   double n=((Number)value).doubleValue();String number=format(value);
   text(c,fit(number,right-x,24),x,dp(76),INK,24);text(c,fit(w.unit,right-x,11),x,dp(93),MUTED,11);
   if(w.kind.equals("Bar")){float top=dp(105),bt=top+dp(8);p.setColor(0xff42566b);c.drawRoundRect(x,top,right,bt,dp(4),dp(4),p);p.setColor(ACCENT);c.drawRoundRect(x,top,x+(right-x)*(float)fraction(n),bt,dp(4),dp(4),p);}
  }
 }
}
