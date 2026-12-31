package br.foco;

import java.io.*;
import java.util.*;

/** So leitura: junta o que ajuda a achar o foco (teclas, tabela do infravermelho e arquivos do motor). */
final class Relatorio {
    static String infra = "";
    static String gera(android.content.Context c, Motor m) {
        StringBuilder s = new StringBuilder();
        s.append("MODELO ").append(android.os.Build.MODEL).append(" | ").append(android.os.Build.DEVICE).append(" | ").append(android.os.Build.DISPLAY).append(" | ").append(android.os.Build.TYPE).append("\nVIA ").append(m.via).append('\n').append(m.diario);
        s.append("\n[motor]\n").append(sh("ls -l /sys/devices/platform/motor*/ /sys/class/motor*/ 2>&1; ls -d /sys/devices/platform/*focus* /sys/devices/platform/*motor* 2>/dev/null; getenforce; id"));
        s.append("\n[motor com privilegio]\n").append(m.privilegiado("ls -l /sys/devices/platform/motor0/; cat /sys/devices/platform/motor0/motor_limiter /sys/devices/platform/motor0/motor_limiter1"));
        s.append("\n[infravermelho]\n"); infra = mapas(); s.append(infra);
        s.append("\n[teclas]\n").append(sh("grep -iHE 'motor|focus|63[4-9]' /vendor/usr/keylayout/*.kl /system/usr/keylayout/*.kl /odm/usr/keylayout/*.kl /product/usr/keylayout/*.kl 2>/dev/null | head -60"));
        s.append("\n[tabelas]\n").append(sh("ls /vendor/etc/remote* /odm/etc/remote* /vendor/etc/*ir* /vendor/etc/rc_keymaps 2>/dev/null; grep -HiE '63[4-9]|27[a-d]' /vendor/etc/remote* /odm/etc/remote* 2>/dev/null | head -40"));
        s.append("\n[propriedades]\n").append(sh("getprop | grep -iE 'motor|focus|adb|keystone|product.model|jm\\.|board' | head -60"));
        s.append("\n[apps]\n");
        try { for (android.content.pm.PackageInfo p : c.getPackageManager().getInstalledPackages(0)) if ((p.applicationInfo.flags & 1) != 0 && !p.packageName.startsWith("com.google") && !p.packageName.startsWith("com.android")) s.append(p.packageName).append("  ").append(p.applicationInfo.sourceDir).append('\n'); } catch (Throwable t) { s.append(t).append('\n'); }
        return s.toString();
    }
    private static String sh(String c) { try { return Motor.roda(null, c); } catch (Exception e) { return e + "\n"; } }

    /** Tabelas do controle remoto no device tree Amlogic: cada item e (codigo << 16) | tecla. */
    private static String mapas() {
        StringBuilder s = new StringBuilder(); ArrayDeque<File> fila = new ArrayDeque<File>(); fila.add(new File("/proc/device-tree")); int vistos = 0;
        while (!fila.isEmpty() && vistos++ < 6000) {
            File d = fila.poll(); File k = new File(d, "keymap");
            if (k.isFile()) { byte[] b = le(k); s.append(d.getName()).append(" endereco 0x").append(hex(le(new File(d, "customcode")))).append(": ").append(itens(b)).append('\n'); }
            File[] l = d.listFiles(); if (l != null) for (File f : l) if (f.isDirectory()) fila.add(f);
        }
        if (s.length() == 0) s.append("nenhuma tabela visivel (").append(vistos).append(" pastas)\n");
        return s.toString();
    }
    static String itens(byte[] b) {
        StringBuilder s = new StringBuilder(), foco = new StringBuilder();
        for (int i = 0; i + 3 < b.length; i += 4) { int cod = (b[i] & 255) << 8 | b[i + 1] & 255, t = (b[i + 2] & 255) << 8 | b[i + 3] & 255;
            if (t == 635 || t == 636) foco.append(t == 636 ? " FOCO+=" : " FOCO-=").append(String.format("%02X", cod));
            s.append(String.format("%02X:%d ", cod, t)); }
        return (foco.length() > 0 ? "***" + foco + " *** " : "") + s;
    }
    private static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02X", x)); return s.toString(); }
    private static byte[] le(File f) { try { FileInputStream i = new FileInputStream(f); try { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n); return o.toByteArray(); } finally { i.close(); } } catch (IOException e) { return new byte[0]; } }
}
