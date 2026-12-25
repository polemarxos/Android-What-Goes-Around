package com.polemarxos.whatgoesaround;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Carries text messages between phones. Knows nothing about the game and nothing about Android.
 * Online: a small MQTT 3.1.1 client (QoS 0). Same Wi-Fi: the phone that opens the room listens on TCP and announces itself with UDP broadcasts.
 */
public final class Net {
    public interface Out { void msg(String channel, String text); void state(String s); }

    static final int LAN_PORT = 47810, MAX = 60000, MAX_GUESTS = 8;
    private static final String TAG = "whatgoes1 ";
    private final Out out;
    private volatile Session now;

    public Net(Out out) { this.out = out; }

    /** everything that belongs to one connection dies with it, so an old thread can never speak for a new one */
    private abstract class Session {
        volatile boolean dead;
        final ExecutorService tx = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "net-tx"); t.setDaemon(true); return t; });
        final List<AutoCloseable> open = Collections.synchronizedList(new ArrayList<>());
        void send(Job j) { if (!dead) try { tx.execute(() -> { try { j.run(); } catch (Exception ignored) { } }); } catch (RuntimeException ignored) { } }
        void msg(String c, String t) { if (!dead) out.msg(c, t); }
        void state(String s) { if (!dead) out.state(s); }
        <T extends AutoCloseable> T keep(T c) { open.add(c); if (dead) shut(c); return c; }
        void end() {
            dead = true;
            tx.shutdown();
            new Thread(() -> {   // what was already queued (a goodbye) gets a moment to leave
                try { tx.awaitTermination(700, java.util.concurrent.TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) { }
                for (AutoCloseable c : new ArrayList<>(open)) shut(c);
            }, "net-end").start();
        }
    }
    private interface Job { void run() throws Exception; }
    static void shut(AutoCloseable c) { try { c.close(); } catch (Exception ignored) { } }
    static void nap(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) { } }
    static Thread go(String name, Runnable r) { Thread t = new Thread(r, name); t.setDaemon(true); t.start(); return t; }

    public synchronized void close() { Session s = now; now = null; if (s != null) s.end(); }
    private synchronized void swap(Session s) { close(); now = s; }

    /* ---------- online ---------- */

    public void online(String host, int port, String will) { Mqtt m = new Mqtt(host, port, will); swap(m); go("mqtt", m::loop); }
    public void sub(String topic) { Session s = now; if (s instanceof Mqtt) ((Mqtt) s).sub(topic, true); }
    public void unsub(String topic) { Session s = now; if (s instanceof Mqtt) ((Mqtt) s).sub(topic, false); }
    public void pub(String topic, String text, boolean retain) { Session s = now; if (s instanceof Mqtt) ((Mqtt) s).pub(topic, text, retain); }

    private final class Mqtt extends Session {
        final String host, will, id = "wga" + Long.toString(new Random().nextLong() & Long.MAX_VALUE, 36);
        final int port;
        final List<String> subs = Collections.synchronizedList(new ArrayList<>());
        volatile OutputStream os;
        int packet;

        Mqtt(String host, int port, String will) { this.host = host; this.port = port; this.will = will == null ? "" : will; }

        void loop() {
            int fails = 0;
            while (!dead) {
                Socket s = new Socket();
                keep(s);
                try {
                    s.connect(new InetSocketAddress(host, port), 8000);
                    s.setTcpNoDelay(true);
                    s.setSoTimeout(25000);
                    ByteArrayOutputStream b = new ByteArrayOutputStream();
                    str(b, "MQTT"); b.write(4);
                    b.write(will.isEmpty() ? 0x02 : 0x02 | 0x04 | 0x20);   // clean session; the will empties the retained room
                    b.write(0); b.write(20);
                    str(b, id);
                    if (!will.isEmpty()) { str(b, will); str(b, ""); }
                    OutputStream o = s.getOutputStream();
                    put(o, 0x10, b.toByteArray());
                    DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
                    if (in.readUnsignedByte() != 0x20 || len(in) != 2 || (in.readUnsignedByte() & 0xFE) != 0 || in.readUnsignedByte() != 0) throw new IOException("refused");
                    fails = 0;
                    os = o;
                    synchronized (subs) { for (String t : subs) sendSub(t, true); }
                    state("up");
                    Thread ping = go("mqtt-ping", () -> { while (!dead && os == o) { nap(8000); if (os == o) send(() -> put(o, 0xC0, new byte[0])); } });
                    try { read(in); } finally { ping.interrupt(); }
                } catch (IOException e) {
                    // falls through to the next try
                } finally { os = null; shut(s); open.remove(s); }
                if (dead) return;
                state("down");
                nap(Math.min(8000, 800L << Math.min(4, fails++)));
            }
        }

        void read(DataInputStream in) throws IOException {
            while (!dead) {
                int h = in.readUnsignedByte(), n = len(in);
                if (n > MAX * 2) throw new IOException("too long");
                byte[] b = new byte[n];
                in.readFully(b);
                if ((h & 0xF0) != 0x30 || n < 2) continue;
                int tl = (b[0] & 255) << 8 | b[1] & 255, at = 2 + tl + ((h & 6) != 0 ? 2 : 0);
                if (at > n) throw new IOException("bad packet");
                msg(new String(b, 2, tl, StandardCharsets.UTF_8), new String(b, at, n - at, StandardCharsets.UTF_8));
            }
        }

        void sub(String t, boolean on) { if (on) { if (!subs.contains(t)) subs.add(t); } else subs.remove(t); sendSub(t, on); }
        void sendSub(String t, boolean on) {
            send(() -> {
                OutputStream o = os; if (o == null) return;
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                packet = packet % 65535 + 1; b.write(packet >> 8); b.write(packet & 255);
                str(b, t); if (on) b.write(0);
                put(o, on ? 0x82 : 0xA2, b.toByteArray());
            });
        }
        void pub(String t, String text, boolean retain) {
            send(() -> {
                OutputStream o = os; if (o == null) return;
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                str(b, t); b.write(text.getBytes(StandardCharsets.UTF_8));
                if (b.size() <= MAX) put(o, retain ? 0x31 : 0x30, b.toByteArray());
            });
        }
    }

    static void str(ByteArrayOutputStream b, String s) throws IOException { byte[] x = s.getBytes(StandardCharsets.UTF_8); b.write(x.length >> 8); b.write(x.length & 255); b.write(x); }
    static void put(OutputStream o, int head, byte[] body) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(body.length + 5);
        b.write(head);
        int n = body.length;
        do { int d = n % 128; n /= 128; b.write(n > 0 ? d | 128 : d); } while (n > 0);
        b.write(body);
        synchronized (o) { o.write(b.toByteArray()); o.flush(); }
    }
    static int len(InputStream in) throws IOException {
        int n = 0;
        for (int k = 0; k < 4; k++) { int d = in.read(); if (d < 0) throw new IOException("closed"); n |= (d & 127) << 7 * k; if (d < 128) return n; }
        throw new IOException("bad length");
    }

    /* ---------- same Wi-Fi ---------- */

    public void lanHost(String info) { LanHost h = new LanHost(info); swap(h); go("lan-host", h::run); }
    public void lanInfo(String info) { Session s = now; if (s instanceof LanHost) ((LanHost) s).info = info; }
    public void lanFind() { LanFind f = new LanFind(); swap(f); go("lan-find", f::run); }
    public void lanJoin(String ip, int port) { LanGuest g = new LanGuest(ip, port); swap(g); go("lan-guest", g::run); }
    /** the room's phone speaks to every guest, a guest only to the room's phone */
    public void lanSend(String text) {
        if (text.length() > MAX || text.indexOf('\n') >= 0) return;
        Session s = now;
        if (s instanceof LanHost) ((LanHost) s).all(text); else if (s instanceof LanGuest) ((LanGuest) s).up(text);
    }

    static String line(BufferedReader r) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = r.read()) >= 0; ) { if (c == '\n') return b.toString(); if (b.length() >= MAX) throw new IOException("too long"); b.append((char) c); }
        return null;
    }
    static byte[] bytes(String t) { return (t + "\n").getBytes(StandardCharsets.UTF_8); }

    private final class LanHost extends Session {
        volatile String info;
        final Map<Socket, ExecutorService> guests = Collections.synchronizedMap(new LinkedHashMap<>());
        LanHost(String info) { this.info = info; }

        void run() {
            try {
                ServerSocket ss = keep(new ServerSocket(0));
                go("lan-call", () -> call(ss.getLocalPort()));
                state("up");
                while (!dead) {
                    Socket s = ss.accept();
                    if (guests.size() >= MAX_GUESTS) { shut(s); continue; }
                    s.setTcpNoDelay(true);
                    keep(s);
                    // each guest has its own queue: a phone that stopped reading must not hold back the others
                    guests.put(s, Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "lan-tx"); t.setDaemon(true); return t; }));
                    go("lan-rx", () -> {
                        try { BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8)); for (String l; (l = line(r)) != null; ) msg("u", l); }
                        catch (IOException ignored) { } finally { drop(s); }
                    });
                }
            } catch (IOException e) { if (!dead) state("err"); }
        }
        void drop(Socket s) { ExecutorService x = guests.remove(s); if (x != null) x.shutdown(); open.remove(s); shut(s); }
        void all(String t) {
            byte[] b = bytes(t);
            List<Map.Entry<Socket, ExecutorService>> l;
            synchronized (guests) { l = new ArrayList<>(guests.entrySet()); }
            for (Map.Entry<Socket, ExecutorService> g : l) try { g.getValue().execute(() -> { try { OutputStream o = g.getKey().getOutputStream(); o.write(b); o.flush(); } catch (IOException e) { drop(g.getKey()); } }); } catch (RuntimeException ignored) { }
        }
        void call(int port) {
            try {
                DatagramSocket u = keep(new DatagramSocket());
                u.setBroadcast(true);
                while (!dead) {
                    byte[] b = (TAG + port + " " + info).getBytes(StandardCharsets.UTF_8);
                    for (InetAddress a : casts()) try { u.send(new DatagramPacket(b, b.length, a, LAN_PORT)); } catch (IOException ignored) { }
                    nap(900);
                }
            } catch (IOException e) { if (!dead) state("err"); }
        }
        @Override void end() { super.end(); synchronized (guests) { for (ExecutorService x : guests.values()) x.shutdown(); } }
    }

    static List<InetAddress> casts() {
        List<InetAddress> l = new ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getBroadcast() != null) l.add(a.getBroadcast());
            }
            l.add(InetAddress.getByName("255.255.255.255"));
        } catch (IOException ignored) { }
        return l;
    }

    private final class LanFind extends Session {
        void run() {
            try {
                DatagramSocket u = keep(new DatagramSocket(null));
                u.setReuseAddress(true);
                u.bind(new InetSocketAddress(LAN_PORT));
                state("up");
                byte[] b = new byte[1500];
                while (!dead) {
                    DatagramPacket p = new DatagramPacket(b, b.length);
                    u.receive(p);
                    String t = new String(b, 0, p.getLength(), StandardCharsets.UTF_8);
                    if (!t.startsWith(TAG)) continue;
                    int sp = t.indexOf(' ', TAG.length());
                    if (sp < 0) continue;
                    try { int port = Integer.parseInt(t.substring(TAG.length(), sp)); msg("lan " + p.getAddress().getHostAddress() + " " + port, t.substring(sp + 1)); } catch (NumberFormatException ignored) { }
                }
            } catch (IOException e) { if (!dead) state("err"); }
        }
    }

    private final class LanGuest extends Session {
        final String ip; final int port; volatile Socket s;
        LanGuest(String ip, int port) { this.ip = ip; this.port = port; }
        void run() {
            int fails = 0;
            while (!dead) {
                Socket c = keep(new Socket());
                try {
                    c.connect(new InetSocketAddress(ip, port), 4000);
                    c.setTcpNoDelay(true);
                    c.setSoTimeout(15000);
                    s = c; fails = 0;
                    state("up");
                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
                    for (String l; (l = line(r)) != null; ) msg("d", l);
                } catch (IOException ignored) { } finally { s = null; shut(c); open.remove(c); }
                if (dead) return;
                state("down");
                nap(Math.min(4000, 600L << Math.min(3, fails++)));
            }
        }
        void up(String t) { send(() -> { Socket c = s; if (c != null) { OutputStream o = c.getOutputStream(); o.write(bytes(t)); o.flush(); } }); }
    }
}
