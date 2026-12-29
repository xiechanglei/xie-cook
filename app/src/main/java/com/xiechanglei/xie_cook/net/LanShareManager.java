package com.xiechanglei.xie_cook.net;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.xiechanglei.xie_cook.ReceiveShareActivity;
import com.xiechanglei.xie_cook.model.Recipe;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 局域网分享核心：
 * - UDP 广播仅用于发现设备（拿到 IP 与端口）：PING / PONG，带厨师名号
 * - TCP 固定端口点对点可靠传输菜谱：OFFER -> 对方选择接收/拒绝 -> RESULT 回执
 */
public class LanShareManager {
    public static final int UDP_PORT = 44788;
    /** 菜谱数据传输固定 TCP 端口；被占用时自动回退到系统分配端口，并在 PONG 中告知对端 */
    public static final int TCP_PORT = 44789;

    private static LanShareManager instance;

    public static synchronized LanShareManager get(Context ctx) {
        if (instance == null) instance = new LanShareManager(ctx.getApplicationContext());
        return instance;
    }

    public static class Device {
        public String id = "";
        public String name = "";
        public String ip = "";
        public int port;
        public long lastSeen;
    }

    public static class Offer {
        public String id = "";
        public String fromName = "";
        public String fromId = "";
        public List<Recipe> recipes = new ArrayList<>();
        public Socket socket;
        public BufferedWriter writer;
        public boolean answered;
    }

    public interface ScanListener {
        void onDevices(List<Device> devices);
    }

    public interface SendCallback {
        /** acceptedCount: >0 对方接收数量；0 对方拒绝；-1 失败，error 为原因 */
        void onResult(int acceptedCount, String error);
    }

    private final Context app;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());

    private ServerSocket serverSocket;
    private volatile int tcpPort = -1;
    private DatagramSocket udpSocket;

    private final Map<String, Device> devices = new ConcurrentHashMap<>();
    private final List<ScanListener> scanListeners = new CopyOnWriteArrayList<>();
    private final Map<String, Offer> offers = new ConcurrentHashMap<>();
    private final java.util.Set<String> claimedOffers = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private volatile boolean scanRunning = false;
    private Thread scanThread;

    private LanShareManager(Context app) {
        this.app = app;
        this.prefs = app.getSharedPreferences("xiecook_prefs", Context.MODE_PRIVATE);
    }

    // ---------------- 厨师名号 / 设备标识 ----------------

    public boolean hasChefName() {
        return !getChefName().isEmpty();
    }

    public String getChefName() {
        String n = prefs.getString("chef_name", "");
        return n == null ? "" : n.trim();
    }

    public String displayName() {
        String n = getChefName();
        return n.isEmpty() ? "神秘大厨" : n;
    }

    public void setChefName(String name) {
        prefs.edit().putString("chef_name", name == null ? "" : name.trim()).apply();
    }

    public String getDeviceId() {
        String id = prefs.getString("device_id", "");
        if (id == null || id.isEmpty()) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString("device_id", id).apply();
        }
        return id;
    }

    // ---------------- 启动监听 ----------------

    /** 可重复调用：权限授予后再次调用会补起失败的监听线程 */
    public synchronized void start() {
        if (serverSocket == null) {
            try {
                // 优先绑定固定端口，失败（被占用）时回退到随机端口，PONG 里携带实际端口
                ServerSocket ss;
                try {
                    ServerSocket fixed = new ServerSocket();
                    fixed.setReuseAddress(true);
                    fixed.bind(new InetSocketAddress(TCP_PORT));
                    ss = fixed;
                } catch (Exception busy) {
                    ss = new ServerSocket(0);
                }
                final ServerSocket listening = ss;
                serverSocket = listening;
                tcpPort = listening.getLocalPort();
                Thread t = new Thread(() -> acceptLoop(listening), "xie-tcp");
                t.setDaemon(true);
                t.start();
            } catch (Exception e) {
                serverSocket = null;
                tcpPort = -1;
            }
        }
        if (udpSocket == null) {
            try {
                DatagramSocket ds = new DatagramSocket(null);
                ds.setReuseAddress(true);
                ds.bind(new InetSocketAddress(UDP_PORT));
                try {
                    ds.setBroadcast(true);
                } catch (Exception ignored) {
                }
                udpSocket = ds;
                Thread t = new Thread(() -> udpLoop(ds), "xie-udp");
                t.setDaemon(true);
                t.start();
            } catch (Exception e) {
                udpSocket = null;
            }
        }
    }

    private void acceptLoop(ServerSocket ss) {
        while (ss != null && !ss.isClosed()) {
            try {
                Socket s = ss.accept();
                Thread t = new Thread(() -> handleClient(s), "xie-client");
                t.setDaemon(true);
                t.start();
            } catch (Exception e) {
                break;
            }
        }
    }

    private void handleClient(Socket s) {
        try {
            // 带图片的菜谱包可能较大，给读取留足时间
            s.setSoTimeout(60000);
            BufferedReader rd = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            String line = rd.readLine();
            if (line == null || line.trim().isEmpty()) {
                close(s);
                return;
            }
            JSONObject o = new JSONObject(line);
            if (!"OFFER".equals(o.optString("type"))) {
                close(s);
                return;
            }
            Offer offer = new Offer();
            offer.id = o.optString("offerId", UUID.randomUUID().toString());
            offer.fromName = o.optString("from", "");
            offer.fromId = o.optString("fromId", "");
            JSONArray arr = o.optJSONArray("recipes");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    Recipe r = RecipeCodec.fromJson(app, arr.optJSONObject(i));
                    if (r != null) offer.recipes.add(r);
                }
            }
            if (offer.recipes.isEmpty()) {
                close(s);
                return;
            }
            offer.socket = s;
            offer.writer = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
            offers.put(offer.id, offer);
            s.setSoTimeout(0);

            Intent i = new Intent(app, ReceiveShareActivity.class);
            i.putExtra(ReceiveShareActivity.EXTRA_OFFER_ID, offer.id);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                app.startActivity(i);
            } catch (Exception ignored) {
            }
        } catch (Exception e) {
            close(s);
        }
    }

    private void udpLoop(DatagramSocket ds) {
        byte[] buf = new byte[4096];
        while (!ds.isClosed()) {
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                ds.receive(p);
                String txt = new String(p.getData(), p.getOffset(), p.getLength(), StandardCharsets.UTF_8).trim();
                if (txt.isEmpty()) continue;
                JSONObject o = new JSONObject(txt);
                String type = o.optString("type");
                if ("PING".equals(type)) {
                    String fromId = o.optString("fromId");
                    if (fromId.equals(getDeviceId())) continue;
                    if (tcpPort <= 0) continue;
                    JSONObject pong = new JSONObject();
                    pong.put("type", "PONG");
                    pong.put("id", getDeviceId());
                    pong.put("name", displayName());
                    pong.put("tcpPort", tcpPort);
                    byte[] out = pong.toString().getBytes(StandardCharsets.UTF_8);
                    try {
                        ds.send(new DatagramPacket(out, out.length, p.getAddress(), p.getPort()));
                    } catch (Exception ignored) {
                    }
                } else if ("PONG".equals(type)) {
                    if (!scanRunning) continue;
                    String id = o.optString("id");
                    if (id.isEmpty() || id.equals(getDeviceId())) continue;
                    int port = o.optInt("tcpPort", 0);
                    if (port <= 0) continue;
                    Device d = new Device();
                    d.id = id;
                    d.name = o.optString("name", "神秘大厨");
                    d.ip = p.getAddress().getHostAddress();
                    d.port = port;
                    d.lastSeen = System.currentTimeMillis();
                    Device old = devices.put(id, d);
                    boolean changed = old == null || !old.name.equals(d.name)
                            || old.port != d.port || !old.ip.equals(d.ip);
                    if (changed) notifyListeners();
                }
            } catch (Exception ignored) {
                if (ds.isClosed()) break;
            }
        }
    }

    // ---------------- 扫描发现 ----------------

    public void startScan(ScanListener listener) {
        start();
        if (listener != null && !scanListeners.contains(listener)) scanListeners.add(listener);
        synchronized (this) {
            if (scanRunning) {
                List<Device> snapshot = snapshotDevices();
                main.post(() -> {
                    if (listener != null && scanListeners.contains(listener)) listener.onDevices(snapshot);
                });
                return;
            }
            devices.clear();
            scanRunning = true;
            scanThread = new Thread(this::scanLoop, "xie-scan");
            scanThread.setDaemon(true);
            scanThread.start();
        }
        if (listener != null) {
            main.post(() -> {
                if (scanListeners.contains(listener)) listener.onDevices(new ArrayList<>());
            });
        }
    }

    public void stopScan(ScanListener listener) {
        if (listener != null) scanListeners.remove(listener);
        synchronized (this) {
            if (scanListeners.isEmpty()) {
                scanRunning = false;
                if (scanThread != null) {
                    scanThread.interrupt();
                    scanThread = null;
                }
            }
        }
    }

    private void scanLoop() {
        while (scanRunning) {
            broadcastPing();
            long now = System.currentTimeMillis();
            boolean changed = false;
            for (Device d : new ArrayList<>(devices.values())) {
                if (now - d.lastSeen > 6000) {
                    devices.remove(d.id);
                    changed = true;
                }
            }
            if (changed) notifyListeners();
            try {
                Thread.sleep(1200);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private void broadcastPing() {
        DatagramSocket ds = udpSocket;
        if (ds == null || ds.isClosed()) return;
        try {
            JSONObject ping = new JSONObject();
            ping.put("type", "PING");
            ping.put("fromId", getDeviceId());
            byte[] data = ping.toString().getBytes(StandardCharsets.UTF_8);
            try {
                ds.send(new DatagramPacket(data, data.length, InetAddress.getByName("255.255.255.255"), UDP_PORT));
            } catch (Exception ignored) {
            }
            try {
                for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                    if (!ni.isUp() || ni.isLoopback()) continue;
                    for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                        InetAddress bc = ia.getBroadcast();
                        if (bc == null) continue;
                        try {
                            ds.send(new DatagramPacket(data, data.length, bc, UDP_PORT));
                        } catch (Exception ignored) {
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        } catch (Exception ignored) {
        }
    }

    private List<Device> snapshotDevices() {
        List<Device> list = new ArrayList<>(devices.values());
        list.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return list;
    }

    private void notifyListeners() {
        final List<Device> snapshot = snapshotDevices();
        main.post(() -> {
            for (ScanListener l : scanListeners) l.onDevices(new ArrayList<>(snapshot));
        });
    }

    // ---------------- 发送 / 接收 ----------------

    public Offer getOffer(String offerId) {
        return offers.get(offerId);
    }

    /** 防止同一个分享被两个接收页重复处理 */
    public boolean claimOffer(String offerId) {
        Offer o = offers.get(offerId);
        return o != null && !o.answered && claimedOffers.add(offerId);
    }

    public void releaseOffer(String offerId) {
        if (offerId != null) claimedOffers.remove(offerId);
    }

    /** 当前还有没处理完的分享（用于回到首页时补拉起接收页） */
    public String firstPendingOfferId() {
        for (Offer o : offers.values()) {
            if (!o.answered) return o.id;
        }
        return null;
    }

    public void sendOffer(List<Recipe> recipes, Device device, SendCallback callback) {
        final String offerId = UUID.randomUUID().toString();
        final String fromName = displayName();
        new Thread(() -> {
            Socket s = null;
            try {
                JSONObject msg = new JSONObject();
                msg.put("type", "OFFER");
                msg.put("offerId", offerId);
                msg.put("from", fromName);
                msg.put("fromId", getDeviceId());
                JSONArray arr = new JSONArray();
                for (Recipe r : recipes) arr.put(RecipeCodec.toJson(r));
                msg.put("recipes", arr);

                s = new Socket();
                s.connect(new InetSocketAddress(device.ip, device.port), 6000);
                s.setSoTimeout(90000);
                BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                w.write(msg.toString());
                w.newLine();
                w.flush();

                BufferedReader rd = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                String line = rd.readLine();
                if (line == null || line.trim().isEmpty()) {
                    main.post(() -> callback.onResult(-1, "对方没有回应"));
                    return;
                }
                JSONObject resp = new JSONObject(line);
                JSONArray accepted = resp.optJSONArray("accepted");
                int count = accepted == null ? 0 : accepted.length();
                main.post(() -> callback.onResult(count, null));
            } catch (SocketTimeoutException e) {
                main.post(() -> callback.onResult(-1, "等太久没回应，可能对方没打开「我的厨房」"));
            } catch (Exception e) {
                main.post(() -> callback.onResult(-1, "连接失败：" + e.getMessage()));
            } finally {
                close(s);
            }
        }, "xie-send").start();
    }

    /** 接收方回执：把同意收下的菜谱下标回传给发送方 */
    public void respond(String offerId, List<Integer> acceptedIndices) {
        Offer o = offers.remove(offerId);
        if (o == null || o.answered) return;
        o.answered = true;
        final JSONArray arr = new JSONArray();
        if (acceptedIndices != null) {
            for (int idx : acceptedIndices) arr.put(idx);
        }
        new Thread(() -> {
            try {
                if (o.writer != null) {
                    JSONObject resp = new JSONObject();
                    resp.put("type", "RESULT");
                    resp.put("offerId", offerId);
                    resp.put("accepted", arr);
                    o.writer.write(resp.toString());
                    o.writer.newLine();
                    o.writer.flush();
                }
            } catch (Exception ignored) {
            } finally {
                close(o.socket);
            }
        }, "xie-resp").start();
    }

    private static void close(Socket s) {
        if (s != null) {
            try {
                s.close();
            } catch (Exception ignored) {
            }
        }
    }
}
