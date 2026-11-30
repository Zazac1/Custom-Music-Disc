package fr.zazac1.mp3musicdiscs;
/** Java 17 numeric compatibility. */
public final class Maths {
 public static int clamp(int value,int min,int max) {return Math.max(min,Math.min(max,value));}
 public static long clamp(long value,long min,long max) {return Math.max(min,Math.min(max,value));}
 public static float clamp(float value,float min,float max) {return Math.max(min,Math.min(max,value));}
 public static double clamp(double value,double min,double max) {return Math.max(min,Math.min(max,value));}
 private Maths() {}
}
