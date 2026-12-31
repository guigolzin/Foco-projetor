package br.foco;

import java.io.*;
import java.net.*;

/** Pagina simples para o celular, na mesma rede. So existe com o app aberto. */
final class Servidor extends Thread {
    interface Acoes { String mover(boolean mais); String estado(); String relatorio(); }
    static final int PORTA = 8099;
    private final Acoes acoes; private ServerSocket s; private volatile boolean fim;
    Servidor(Acoes a) { super("pagina"); acoes = a; setDaemon(true); }
    public void run() {
        try { s = new ServerSocket(PORTA); while (!fim) { final Socket c = s.accept(); new Thread() { public void run() { atende(c); } }.start(); } } catch (IOException e) { }
    }
    private void atende(Socket c) {
        try {
            c.setSoTimeout(4000);
            if (!c.getInetAddress().isSiteLocalAddress() && !c.getInetAddress().isLoopbackAddress()) return;
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8")); String l = r.readLine(); if (l == null) return;
            String[] p = l.split(" "); String rota = p.length > 1 ? p[1] : "/"; String x; while ((x = r.readLine()) != null && x.length() > 0) { }
            String corpo, tipo = "text/plain";
            if (rota.equals("/mais")) corpo = acoes.mover(true);
            else if (rota.equals("/menos")) corpo = acoes.mover(false);
            else if (rota.equals("/relatorio")) corpo = acoes.relatorio();
            else if (rota.equals("/")) { corpo = pagina(); tipo = "text/html"; }
            else corpo = "";
            byte[] b = corpo.getBytes("UTF-8"); OutputStream o = c.getOutputStream();
            o.write(("HTTP/1.1 200 OK\r\nContent-Type: " + tipo + "; charset=utf-8\r\nContent-Length: " + b.length + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); o.write(b); o.flush();
        } catch (IOException e) { } finally { try { c.close(); } catch (IOException e) { } }
    }
    private String pagina() {
        return "<!DOCTYPE html><html lang=pt-BR><meta name=viewport content='width=device-width,initial-scale=1'><title>Foco</title><style>body{font:18px sans-serif;margin:16px;background:#111;color:#fff}button{font-size:32px;padding:26px 0;width:47%;margin:1%;border:0;border-radius:14px;background:#1e66f5;color:#fff}#c{width:98%;font-size:20px;padding:16px;background:#444}textarea{width:97%;height:40vh;background:#000;color:#ccc;font-size:12px}</style>"
            + "<h2>Foco do projetor</h2><button onclick=\"v('menos')\">F −</button><button onclick=\"v('mais')\">F +</button><p id=e>" + esc(acoes.estado()) + "</p><button id=c onclick='k()'>Copiar relatório</button><textarea id=t readonly>" + esc(acoes.relatorio()) + "</textarea>"
            + "<script>function v(a){fetch('/'+a).then(function(r){return r.text()}).then(function(t){document.getElementById('e').textContent=t})}function k(){var t=document.getElementById('t');t.focus();t.select();t.setSelectionRange(0,999999);document.getElementById('c').textContent=document.execCommand('copy')?'Copiado! Cole na conversa.':'Segure no texto e copie'}</script></html>";
    }
    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    void para() { fim = true; try { if (s != null) s.close(); } catch (IOException e) { } }
    static String ip() {
        try { for (NetworkInterface n : java.util.Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback()) for (InetAddress a : java.util.Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress(); } catch (Exception e) { }
        return null;
    }
}
