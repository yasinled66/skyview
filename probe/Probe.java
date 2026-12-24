import android.content.*; import android.graphics.*; import android.hardware.display.*; import android.media.*; import android.os.*; import android.view.*;
import java.io.*; import java.lang.reflect.*;
/** Runs as the adb shell user: can Android 9 host a real app on a display whose picture goes to our own surface? */
public class Probe {
  static ImageReader r;
  static String sh(String c) throws Exception { java.lang.Process p=new ProcessBuilder("sh","-c",c).redirectErrorStream(true).start(); ByteArrayOutputStream o=new ByteArrayOutputStream(); byte[] b=new byte[4096]; int n; while((n=p.getInputStream().read(b))>0)o.write(b,0,n); return o.toString(); }
  static void save(String f) throws Exception { Image i=r.acquireLatestImage(); if(i==null){System.out.println(f+" no image");return;} Image.Plane p=i.getPlanes()[0]; Bitmap b=Bitmap.createBitmap(p.getRowStride()/p.getPixelStride(),i.getHeight(),Bitmap.Config.ARGB_8888); b.copyPixelsFromBuffer(p.getBuffer()); i.close(); FileOutputStream o=new FileOutputStream("/data/local/tmp/"+f+".png"); b.compress(Bitmap.CompressFormat.PNG,100,o); o.close(); System.out.println(f+" saved"); }
  static void tap(Object fwd, float x, float y) throws Exception { Method m=fwd.getClass().getMethod("forwardEvent",InputEvent.class); long t=SystemClock.uptimeMillis(); for(int a=0;a<2;a++){ MotionEvent e=MotionEvent.obtain(t,t+a*60,a,x,y,0); e.setSource(InputDevice.SOURCE_TOUCHSCREEN); System.out.println("forward "+m.invoke(fwd,e)); Thread.sleep(60);} }
  public static void main(String[] a) throws Exception {
    Looper.prepareMainLooper();
    Class<?> at=Class.forName("android.app.ActivityThread"); Object t=at.getMethod("systemMain").invoke(null); Context sys=(Context)at.getMethod("getSystemContext").invoke(t);
    Context c=new ContextWrapper(sys){ public String getPackageName(){return "com.android.shell";} public String getOpPackageName(){return "com.android.shell";} };
    Constructor<?> k=DisplayManager.class.getDeclaredConstructor(Context.class); k.setAccessible(true); DisplayManager dm=(DisplayManager)k.newInstance(c);
    r=ImageReader.newInstance(1000,700,PixelFormat.RGBA_8888,3);
    int id=-1;
    for(int f : new int[]{1|2|8|64, 2|8|64, 8|64, 8, 0}){ try { VirtualDisplay v=dm.createVirtualDisplay("skyview",1000,700,160,r.getSurface(),f); System.out.println("flags "+f+" display "+(v==null?null:v.getDisplay())); if(v!=null){ id=v.getDisplay().getDisplayId(); String s=sh("am start --display "+id+" -n "+a[0]); System.out.println(s); Thread.sleep(5000); if(sh("am stack list").contains("displayId="+id)) break; v.release(); id=-1; } } catch(Throwable e){ Throwable q=e.getCause()!=null?e.getCause():e; System.out.println("flags "+f+" "+q); } }
    if(id<0){System.out.println("NO DISPLAY");System.exit(1);}
    save("vd1");
    try { Class<?> im=Class.forName("android.hardware.input.InputManager"); Object o=im.getMethod("getInstance").invoke(null); Object fwd=im.getMethod("createInputForwarder",int.class).invoke(o,id); System.out.println("forwarder "+fwd); tap(fwd,300,350); Thread.sleep(4000); save("vd2"); } catch(Throwable e){ e.printStackTrace(System.out); }
    System.out.println(sh("dumpsys activity activities | grep -E 'Display #|ResumedActivity|mFocusedStack'")); System.out.println(sh("am stack list | grep -E 'Stack id|taskId'"));
    sh("screencap -p /data/local/tmp/main.png"); System.exit(0);
  }
}
