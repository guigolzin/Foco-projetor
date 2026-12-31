package br.foco;

import java.io.*;
import java.lang.reflect.Method;
import java.security.KeyPair;
import java.util.*;

/**
 * Motor de foco da placa Amlogic t950s_be311: escreve "2,1" ou "1,1" em motor_ctrl para girar e "0,1" para parar.
 * Cada toque e um pulso curto que sempre termina com a parada.
 */
final class Motor {
    static final String BASE = "/sys/devices/platform/motor0/";
    private static final String[][] SU = {{"su", "0", "sh", "-c"}, {"su", "-c"}, {"/system/xbin/su", "0", "sh", "-c"}, {"/system/bin/su", "0", "sh", "-c"}};
    final StringBuilder diario = new StringBuilder();
    String caminho = BASE + "motor_ctrl", via; private String[] su; private Adb adb; private boolean adbSu;
    private Object controle; private Method grava; private KeyPair chave;

    synchronized boolean preparar(int esperaAviso) {
        via = null; diario.setLength(0);
        File f = new File(caminho); boolean existe = f.exists();
        nota("motor0 visivel: " + existe);
        if (!existe) { String o = procura(); if (o != null) { caminho = o; existe = true; nota("achado em " + o); } }
        if (existe && f.canWrite()) { via = "arquivo"; return true; }
        nota("escrita direta: nao");
        for (String[] c : SU) try {
            String r = roda(c, "id -u");
            nota(c[0] + " " + c[1] + " -> " + curto(r));
            if (r.trim().equals("0") && roda(c, "test -e " + caminho + " && echo tem").contains("tem")) { su = c; via = "su"; return true; }
        } catch (Exception e) { nota(c[0] + " " + c[1] + " -> " + curto(String.valueOf(e.getMessage()))); }
        try {
            if (chave == null) chave = Adb.novaChave();
            fecha(); adb = new Adb("127.0.0.1", 5555, chave, esperaAviso);
            String r = adb.shell("id -u; test -e " + caminho + " && echo tem; test -w " + caminho + " && echo grava");
            nota("adb 5555 -> " + curto(r));
            if (r.contains("grava")) { via = "adb"; adbSu = false; return true; }
            String q = adb.shell("su 0 sh -c 'id -u; test -w " + caminho + " && echo grava'");
            nota("adb+su -> " + curto(q));
            if (q.contains("grava")) { via = "adb"; adbSu = true; return true; }
        } catch (Exception e) { nota("adb 5555 -> " + e.getClass().getSimpleName() + " " + curto(String.valueOf(e.getMessage()))); fecha(); }
        if (carregaControle()) { via = "systemcontrol"; return true; }
        return false;
    }

    /** Um pulso curto. Devolve texto de erro ou null. */
    synchronized String pulso(boolean mais, int ms) {
        String liga = mais ? "2,1" : "1,1", linha = comando(liga, ms);
        try {
            if ("arquivo".equals(via)) {
                try { escreve(liga); Thread.sleep(ms); } finally { escreve("0,1"); }
            } else if ("su".equals(via)) { String r = roda(su, linha); if (r.trim().length() > 0) return curto(r); }
            else if ("adb".equals(via)) { String r = adb.shell(adbSu ? "su 0 sh -c '" + linha + "'" : linha); if (r.length() > 0) return curto(r); }
            else if ("systemcontrol".equals(via)) {
                try { grava.invoke(controle, caminho, liga); Thread.sleep(ms); } finally { grava.invoke(controle, caminho, "0,1"); }
            } else return "sem acesso ao motor";
            return null;
        } catch (Exception e) { return e.getClass().getSimpleName() + " " + curto(String.valueOf(e.getMessage())); }
    }
    String comando(String liga, int ms) { return "echo " + liga + " > " + caminho + "; sleep " + String.format(Locale.US, "%.2f", ms / 1000.0) + "; echo 0,1 > " + caminho; }

    synchronized String privilegiado(String c) {
        try {
            if ("su".equals(via)) return roda(su, c);
            if (adb != null) return adb.shell(adbSu ? "su 0 sh -c '" + c + "'" : c);
        } catch (Exception e) { return "erro " + e.getMessage(); }
        return "";
    }
    private boolean carregaControle() {
        String[] pastas = {"/system_ext/framework", "/system/framework", "/product/framework", "/vendor/framework"};
        for (String p : pastas) { File[] l = new File(p).listFiles(); if (l == null) continue;
            for (File j : l) if (j.getName().endsWith(".jar") && j.getName().contains("droidlogic")) try {
                ClassLoader c = new dalvik.system.PathClassLoader(j.getPath(), "/system_ext/lib:/system/lib:/vendor/lib", getClass().getClassLoader());
                Class<?> k = c.loadClass("com.droidlogic.app.SystemControlManager");
                Object o = k.getMethod("getInstance").invoke(null); Method m = k.getMethod("writeSysFs", String.class, String.class);
                Object r = m.invoke(o, caminho, "0,1");
                nota("systemcontrol " + j.getName() + " -> " + r);
                if (!Boolean.FALSE.equals(r)) { controle = o; grava = m; return true; }
            } catch (Throwable t) { Throwable x = t.getCause() != null ? t.getCause() : t; nota("systemcontrol " + j.getName() + " -> " + x.getClass().getSimpleName() + " " + curto(String.valueOf(x.getMessage()))); }
        }
        return false;
    }
    private String procura() {
        File[] l = new File("/sys/devices/platform").listFiles(); if (l == null) { nota("nao listou /sys/devices/platform"); return null; }
        for (File d : l) if (d.getName().startsWith("motor") && new File(d, "motor_ctrl").exists()) return d.getPath() + "/motor_ctrl";
        return null;
    }
    private void escreve(String v) throws IOException { FileOutputStream o = new FileOutputStream(caminho); try { o.write((v + "\n").getBytes()); } finally { o.close(); } }
    static String roda(String[] pre, String c) throws Exception {
        String[] a = pre == null ? new String[]{"sh", "-c", c} : Arrays.copyOf(pre, pre.length + 1); if (pre != null) a[pre.length] = c;
        final Process p = new ProcessBuilder(a).redirectErrorStream(true).start(); p.getOutputStream().close();
        final ByteArrayOutputStream r = new ByteArrayOutputStream();
        Thread t = new Thread() { public void run() { try { byte[] b = new byte[4096]; int n; InputStream i = p.getInputStream(); while ((n = i.read(b)) > 0 && r.size() < 200000) r.write(b, 0, n); } catch (IOException e) { } } };
        t.start(); t.join(5000); p.destroy(); return r.toString("UTF-8");
    }
    void fecha() { if (adb != null) { adb.close(); adb = null; } }
    private void nota(String s) { diario.append(s).append('\n'); }
    static String curto(String s) { s = s.replace('\n', ' ').trim(); return s.length() > 110 ? s.substring(0, 110) : s; }
}
