import com.polemarxos.whatgoesaround.Net;
import java.util.*;
import java.util.concurrent.*;
/** Real sockets: java NetTest <mqtt host> <port>. Used on the computer, not part of the app. */
public class NetTest {
    static class Box implements Net.Out {
        final BlockingQueue<String> q = new LinkedBlockingQueue<>(); final String n; Box(String n) { this.n = n; }
        public void msg(String c, String t) { q.add(c + "|" + t); } public void state(String s) { q.add("#" + s); }
        String want(String part) throws Exception { long e = System.currentTimeMillis() + 15000; for (String s; (s = q.poll(Math.max(1, e - System.currentTimeMillis()), TimeUnit.MILLISECONDS)) != null; ) if (s.contains(part)) return s; throw new Exception(n + ": did not get " + part); }
    }
    static void ok(String s) { System.out.println("ok  " + s); }
    public static void main(String[] a) throws Exception {
        String base = "bg/whatgoes/test/" + Long.toString(System.nanoTime(), 36) + "/";
        Box A = new Box("A"), B = new Box("B"); Net x = new Net(A), y = new Net(B);
        x.online(a[0], Integer.parseInt(a[1]), base + "open/1"); x.sub(base + "r/1/u"); A.want("#up"); ok("connect");
        x.pub(base + "open/1", "δωμάτιο ☺", true); Thread.sleep(500);
        y.online(a[0], Integer.parseInt(a[1]), ""); y.sub(base + "open/+"); B.want("open/1|δωμάτιο ☺"); ok("retained room, Greek text");
        y.sub(base + "r/1/d"); Thread.sleep(500); y.pub(base + "r/1/u", "hi", false); A.want("u|hi"); ok("guest to room");
        char[] big = new char[9000]; Arrays.fill(big, 'Ω'); long t = System.nanoTime(); x.pub(base + "r/1/d", new String(big), false); B.want("ΩΩ"); ok("18 KB message, " + (System.nanoTime() - t) / 1000000 + " ms");
        for (int i = 0; i < 200; i++) x.pub(base + "r/1/d", "n" + i, false); for (int i = 0; i < 200; i++) { String s = B.want("|n"); if (!s.endsWith("|n" + i)) throw new Exception("order " + s); } ok("200 in order");
        x.pub(base + "open/1", "", true); x.close(); B.want("open/1|"); ok("room removed"); y.close();
        Net h = new Net(A), g = new Net(B), f = new Net(B); A.q.clear(); B.q.clear();
        h.lanHost("{\"n\":\"Νίκος\"}"); A.want("#up"); f.lanFind(); String s = B.want("Νίκος"); ok("lan room found: " + s); String[] p = s.split("[ |]"); f.close();
        g.lanJoin(p[1], Integer.parseInt(p[2])); B.want("#up"); Thread.sleep(200); g.lanSend("γεια"); A.want("u|γεια"); h.lanSend("κι από μένα"); B.want("d|κι από μένα"); ok("lan both ways");
        g.lanSend("bye"); g.close(); A.want("u|bye"); ok("goodbye leaves before closing"); h.close(); Thread.sleep(300); System.out.println("ALL OK"); System.exit(0);
    }
}
