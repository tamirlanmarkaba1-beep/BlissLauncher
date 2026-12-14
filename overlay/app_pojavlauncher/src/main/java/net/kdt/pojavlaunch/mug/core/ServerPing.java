package net.kdt.pojavlaunch.mug.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Server List Ping: то же, что делает сама игра в списке серверов. */
public final class ServerPing {
    public static final int DEFAULT_PORT = 25565;

    public static final class Status {
        public String motd = "", version = "", favicon;
        public int online, max;
        public long pingMs;
    }

    public static final class Address {
        public final String host;
        public final int port;
        public final boolean explicitPort;

        Address(String host, int port, boolean explicitPort) {
            this.host = host;
            this.port = port;
            this.explicitPort = explicitPort;
        }
    }

    public static Address parse(String text) {
        String s = text == null ? "" : text.trim();
        String host = s;
        String port = null;
        if (s.startsWith("[")) {
            int end = s.indexOf(']');
            if (end < 0) return null;
            host = s.substring(1, end);
            if (s.length() > end + 1) {
                if (s.charAt(end + 1) != ':') return null;
                port = s.substring(end + 2);
            }
        } else if (s.indexOf(':') >= 0 && s.indexOf(':') == s.lastIndexOf(':')) {
            host = s.substring(0, s.indexOf(':'));
            port = s.substring(s.indexOf(':') + 1);
        }
        if (host.isEmpty() || host.matches(".*[\\s/].*")) return null;
        if (port == null) return new Address(host, DEFAULT_PORT, false);
        try {
            int p = Integer.parseInt(port);
            return p > 0 && p < 65536 ? new Address(host, p, true) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** dns может быть null. Нужен только для серверов, спрятанных за SRV-записью. */
    public static Status ping(String address, Fetcher dns, int timeout) throws IOException {
        Address a = parse(address);
        if (a == null) throw new IOException("Неверный адрес");
        try {
            return query(a.host, a.port, timeout);
        } catch (IOException direct) {
            if (a.explicitPort || dns == null) throw direct;
            Address srv = lookupSrv(a.host, dns);
            if (srv == null) throw direct;
            return query(srv.host, srv.port, timeout);
        }
    }

    static Address lookupSrv(String host, Fetcher dns) {
        try {
            JsonObject answer = JsonParser.parseString(dns.get("https://dns.google/resolve?type=SRV&name=_minecraft._tcp."
                    + Modrinth.enc(host))).getAsJsonObject();
            for (JsonElement e : answer.getAsJsonArray("Answer")) {
                String[] parts = e.getAsJsonObject().get("data").getAsString().split(" ");
                if (parts.length != 4) continue;
                String target = parts[3].endsWith(".") ? parts[3].substring(0, parts[3].length() - 1) : parts[3];
                return new Address(target, Integer.parseInt(parts[2]), true);
            }
        } catch (Exception ignored) {
            // нет SRV
        }
        return null;
    }

    private static Status query(String host, int port, int timeout) throws IOException {
        Socket socket = new Socket();
        try {
            socket.setSoTimeout(timeout);
            socket.connect(new InetSocketAddress(host, port), timeout);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());

            ByteArrayOutputStream hello = new ByteArrayOutputStream();
            DataOutputStream h = new DataOutputStream(hello);
            h.writeByte(0x00);
            writeVarInt(h, 767);
            byte[] name = host.getBytes("UTF-8");
            writeVarInt(h, name.length);
            h.write(name);
            h.writeShort(port);
            writeVarInt(h, 1);

            long start = System.nanoTime();
            writeVarInt(out, hello.size());
            out.write(hello.toByteArray());
            writeVarInt(out, 1);
            out.writeByte(0x00);
            out.flush();

            int length = readVarInt(in);
            if (length <= 0 || length > 1 << 20) throw new IOException("Странный ответ сервера");
            if (readVarInt(in) != 0x00) throw new IOException("Странный ответ сервера");
            int size = readVarInt(in);
            if (size <= 0 || size > 1 << 20) throw new IOException("Странный ответ сервера");
            byte[] json = new byte[size];
            in.readFully(json);
            long elapsed = (System.nanoTime() - start) / 1000000L;

            Status status = read(new String(json, "UTF-8"));
            status.pingMs = elapsed;
            return status;
        } finally {
            socket.close();
        }
    }

    static Status read(String json) throws IOException {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            Status s = new Status();
            if (o.has("players")) {
                JsonObject p = o.getAsJsonObject("players");
                s.online = p.get("online").getAsInt();
                s.max = p.get("max").getAsInt();
            }
            if (o.has("version")) s.version = o.getAsJsonObject("version").get("name").getAsString();
            if (o.has("favicon")) s.favicon = o.get("favicon").getAsString();
            if (o.has("description")) {
                StringBuilder sb = new StringBuilder();
                flatten(o.get("description"), sb, 0);
                s.motd = sb.toString().replaceAll("§.", "").trim();
            }
            return s;
        } catch (RuntimeException e) {
            throw new IOException("Странный ответ сервера", e);
        }
    }

    private static void flatten(JsonElement e, StringBuilder into, int depth) {
        if (e == null || e.isJsonNull() || depth > 16) return;
        if (e.isJsonPrimitive()) {
            into.append(e.getAsString());
        } else if (e.isJsonArray()) {
            for (JsonElement child : e.getAsJsonArray()) flatten(child, into, depth + 1);
        } else {
            JsonObject o = e.getAsJsonObject();
            flatten(o.get("text"), into, depth + 1);
            flatten(o.get("extra"), into, depth + 1);
        }
    }

    static void writeVarInt(DataOutputStream out, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            out.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    static int readVarInt(DataInputStream in) throws IOException {
        int result = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = in.readByte();
            result |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return result;
        }
        throw new IOException("VarInt слишком длинный");
    }
}
