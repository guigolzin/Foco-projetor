package br.foco;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;

/** Move a lente do projetor (placa t950s_be311) com pulsos curtos no motor de foco. */
public class MainActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private HandlerThread fio;
    private Handler motor;
    private final Motor lente = new Motor();
    private volatile boolean pronto;
    private volatile String relatorio = "Preparando...", ultimo = "Procurando o motor de foco...";
    private Servidor pagina;
    private volatile boolean ocupado, segurando;
    private TextView estado;
    private Button menos, mais;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        fio = new HandlerThread("motor"); fio.start(); motor = new Handler(fio.getLooper());

        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL); p.setGravity(Gravity.CENTER);
        p.setBackgroundColor(Color.BLACK); p.setPadding(dp(24), dp(16), dp(24), dp(16));
        p.addView(texto("FOCO DO PROJETOR", 34, true));
        p.addView(texto("Olhe estas letras e pare quando ficarem nítidas", 20, false));
        p.addView(texto("ABCDEFG abcdefg 0123456789", 14, false));
        p.addView(texto("O rato roeu a roupa do rei de Roma", 11, false));
        LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER);
        menos = botao("F −", false); mais = botao("F +", true);
        l.addView(menos, medida()); l.addView(mais, medida());
        p.addView(l);
        estado = texto("Procurando o motor de foco...", 18, false);
        p.addView(estado);
        p.addView(texto("Setas ◀ ▶ do controle também movem o foco. Segure para repetir.", 14, false));
        setContentView(p);
        menos.requestFocus();
    }

    @Override protected void onStart() {
        super.onStart();
        if (!pronto) { diz("Procurando o motor de foco...\nSe aparecer um aviso de depuração, aceite."); motor.post(new Runnable() { public void run() { if (!pronto) procurar(); } }); }
        pagina = new Servidor(new Servidor.Acoes() {
            public String mover(boolean mais) { String r = girar(mais); diz(r); return r; }
            public String estado() { return ultimo; }
            public String relatorio() { return relatorio; }
        });
        pagina.start();
    }

    private void procurar() {
        pronto = lente.preparar(25000);
        String ip = Servidor.ip(), site = ip == null ? "" : "http://" + ip + ":" + Servidor.PORTA;
        try { relatorio = Relatorio.gera(this, lente); } catch (Throwable t) { relatorio = lente.diario + "\n" + t; }
        if (pronto) diz("Motor encontrado (" + lente.via + "). Aperte F − ou F +.\nPelo celular: " + site);
        else {
            int i = Relatorio.infra.indexOf("***");
            diz("Ainda sem acesso ao motor.\nNo celular, abra " + site + " e copie o relatório." + (i >= 0 ? "\nInfravermelho: " + Relatorio.infra.substring(i + 3, Relatorio.infra.indexOf("***", i + 3)).trim() : ""));
        }
    }

    private String girar(boolean paraMais) {
        if (!pronto) return "Ainda sem acesso ao motor.";
        String erro = lente.pulso(paraMais, 100);
        return erro == null ? (paraMais ? "F + enviado ao motor" : "F − enviado ao motor") : "Não funcionou: " + erro;
    }

    private void mover(final boolean paraMais) {
        if (ocupado || !pronto) return;
        ocupado = true;
        motor.post(new Runnable() { public void run() { try { diz(girar(paraMais)); } finally { ocupado = false; } } });
    }

    private void repetir(final boolean paraMais) {
        segurando = true; mover(paraMais);
        ui.postDelayed(new Runnable() { public void run() { if (segurando) { mover(paraMais); ui.postDelayed(this, 150); } } }, 450);
    }

    private void soltar() { segurando = false; ui.removeCallbacksAndMessages(null); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean esq = k == KeyEvent.KEYCODE_DPAD_LEFT, dir = k == KeyEvent.KEYCODE_DPAD_RIGHT;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (!esq && !dir && !ok) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            if (esq) menos.requestFocus(); else if (dir) mais.requestFocus();
            if (!segurando) repetir(esq ? false : dir || mais.isFocused());
        } else if (e.getAction() == KeyEvent.ACTION_UP) soltar();
        return true;
    }

    @Override protected void onPause() { soltar(); super.onPause(); }
    @Override protected void onStop() { if (pagina != null) { pagina.para(); pagina = null; } super.onStop(); }
    @Override protected void onDestroy() {
        motor.post(new Runnable() { public void run() { lente.fecha(); } });
        fio.quitSafely(); super.onDestroy();
    }

    private void diz(final String s) { ultimo = s; runOnUiThread(new Runnable() { public void run() { estado.setText(s); } }); }

    private Button botao(String s, final boolean paraMais) {
        Button b = new Button(this); b.setText(s); b.setTextSize(40); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        b.setFocusable(true); b.setFocusableInTouchMode(true);
        StateListDrawable f = new StateListDrawable();
        f.addState(new int[]{android.R.attr.state_focused}, forma(0xFF1E66F5)); f.addState(new int[]{}, forma(0xFF333333));
        b.setBackground(f);
        b.setOnTouchListener(new View.OnTouchListener() { public boolean onTouch(View v, MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { v.requestFocus(); repetir(paraMais); }
            else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) soltar();
            return true;
        } });
        return b;
    }
    private GradientDrawable forma(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(14)); g.setStroke(dp(2), Color.WHITE); return g; }
    private LinearLayout.LayoutParams medida() { LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(dp(200), dp(100)); m.setMargins(dp(20), dp(16), dp(20), dp(16)); return m; }
    private TextView texto(String s, int t, boolean forte) {
        TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(Color.WHITE); v.setGravity(Gravity.CENTER);
        if (forte) v.setTypeface(Typeface.DEFAULT_BOLD); v.setPadding(0, dp(4), 0, dp(4)); return v;
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
