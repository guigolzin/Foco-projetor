package br.foco;
import java.io.*; import java.net.*; import java.nio.file.*;
public class T { public static void main(String[] a) throws Exception {
  final Motor m=new Motor(); m.caminho="/tmp/foco-teste/motor0/motor_ctrl";
  System.out.println("preparar="+m.preparar(3000)+" via="+m.via); 
  long t=System.nanoTime(); System.out.println("pulso="+m.pulso(true,100)+" "+(System.nanoTime()-t)/1000000+"ms fica="+new String(Files.readAllBytes(Paths.get(m.caminho))).trim());
  java.lang.reflect.Field f=Motor.class.getDeclaredField("adb"); f.setAccessible(true); f.set(m,new Adb("127.0.0.1",5555,Adb.novaChave(),3000)); m.via="adb";
  t=System.nanoTime(); System.out.println("pulso adb="+m.pulso(false,100)+" "+(System.nanoTime()-t)/1000000+"ms fica="+new String(Files.readAllBytes(Paths.get(m.caminho))).trim());
  System.out.println(m.pulso(true,100)); System.out.println("privilegiado: "+m.privilegiado("id -u"));
  System.out.println(Relatorio.itens(new byte[]{0,0x14,0,116,0,(byte)0x98,2,124,0,0x4a,2,123}));
  Servidor s=new Servidor(new Servidor.Acoes(){public String mover(boolean x){return x?"mais ok":"menos ok";}public String estado(){return "pronto";}public String relatorio(){return "a<b & linha";}}); s.start(); Thread.sleep(300);
  for(String r:new String[]{"/mais","/menos","/relatorio","/"}){BufferedReader b=new BufferedReader(new InputStreamReader(new URL("http://127.0.0.1:8099"+r).openStream(),"UTF-8"));String l=b.readLine();System.out.println(r+" -> "+l.substring(0,Math.min(60,l.length())));}
  System.out.println("ip "+Servidor.ip()); System.exit(0);
}}
