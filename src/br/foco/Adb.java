package br.foco;

import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.*;
import java.security.*;
import java.security.interfaces.*;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;

/** Cliente ADB minimo, usado so para falar com o proprio projetor (127.0.0.1). */
final class Adb implements Closeable {
    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43;
    private final Socket s; private final DataInputStream in; private final OutputStream out; private int id = 1;
    private int cmd, a0, a1; private byte[] dados;

    Adb(String host, int porta, KeyPair chave, int esperaAviso) throws Exception {
        s = new Socket(); s.connect(new InetSocketAddress(host, porta), 1500); s.setSoTimeout(6000); s.setTcpNoDelay(true);
        in = new DataInputStream(new BufferedInputStream(s.getInputStream())); out = s.getOutputStream();
        try {
            envia(CNXN, 0x01000000, 4096, "host::foco\0".getBytes("UTF-8"));
            boolean assinou = false, publicou = false;
            while (true) {
                recebe();
                if (cmd == CNXN) break;
                if (cmd != AUTH || a0 != 1) throw new IOException("resposta inesperada do ADB");
                if (!assinou) { assinou = true; envia(AUTH, 2, 0, assina(chave, dados)); }
                else if (!publicou) { publicou = true; s.setSoTimeout(esperaAviso); envia(AUTH, 3, 0, publica((RSAPublicKey) chave.getPublic())); }
                else throw new IOException("ADB recusou a conexao");
            }
            s.setSoTimeout(8000);
        } catch (Exception e) { close(); throw e; }
    }

    synchronized String shell(String comando) throws Exception {
        int meu = id++, dele = 0; envia(OPEN, meu, 0, ("shell:" + comando + "\0").getBytes("UTF-8"));
        ByteArrayOutputStream r = new ByteArrayOutputStream();
        while (true) {
            recebe();
            if (a1 != meu) continue;
            if (cmd == OKAY) dele = a0;
            else if (cmd == WRTE) { dele = a0; r.write(dados); envia(OKAY, meu, dele, new byte[0]); }
            else if (cmd == CLSE) { if (dele != 0) envia(CLSE, meu, dele, new byte[0]); return r.toString("UTF-8").replace("\r", "").trim(); }
        }
    }

    private void envia(int c, int x, int y, byte[] d) throws IOException {
        int soma = 0; for (byte b : d) soma += b & 0xff;
        ByteBuffer m = ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN);
        m.putInt(c).putInt(x).putInt(y).putInt(d.length).putInt(soma).putInt(~c).put(d);
        out.write(m.array()); out.flush();
    }
    private void recebe() throws IOException {
        byte[] h = new byte[24]; in.readFully(h); ByteBuffer m = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
        cmd = m.getInt(); a0 = m.getInt(); a1 = m.getInt(); int n = m.getInt();
        if (n < 0 || n > 1 << 20) throw new IOException("mensagem ADB invalida");
        dados = new byte[n]; in.readFully(dados);
    }
    static KeyPair novaChave() throws Exception { KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); return g.generateKeyPair(); }
    private static byte[] assina(KeyPair k, byte[] token) throws Exception {
        byte[] pre = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};
        byte[] t = Arrays.copyOf(pre, pre.length + token.length); System.arraycopy(token, 0, t, pre.length, token.length);
        Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding"); c.init(Cipher.ENCRYPT_MODE, k.getPrivate()); return c.doFinal(t);
    }
    private static byte[] publica(RSAPublicKey k) throws Exception {
        BigInteger n = k.getModulus(), r32 = BigInteger.ONE.shiftLeft(32), rr = BigInteger.ONE.shiftLeft(4096).mod(n);
        ByteBuffer b = ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64).putInt(r32.subtract(n.mod(r32).modInverse(r32)).intValue());
        for (int i = 0; i < 64; i++) b.putInt(n.shiftRight(32 * i).intValue());
        for (int i = 0; i < 64; i++) b.putInt(rr.shiftRight(32 * i).intValue());
        b.putInt(k.getPublicExponent().intValue());
        return (Base64.getEncoder().encodeToString(b.array()) + " foco@projetor\0").getBytes("UTF-8");
    }
    public void close() { try { s.close(); } catch (IOException e) { } }
}
