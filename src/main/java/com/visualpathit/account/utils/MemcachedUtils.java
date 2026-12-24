package com.visualpathit.account.utils;

import java.io.*;
import java.net.*;
import javax.net.ssl.*;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.visualpathit.account.model.User;
import tools.jackson.databind.json.JsonMapper;

@Service
public class MemcachedUtils {
    private static String host;
    private static int port;
    private static volatile boolean tls;

    @Value("${memcached.tls:false}")
    public void setTls(boolean enabled) {
        tls = enabled;
    }
    private static final JsonMapper JSON = JsonMapper.builder().build();
    public MemcachedUtils(@Value("${memcached.active.host}") String host, @Value("${memcached.active.port}") int port) {
        MemcachedUtils.host = host; MemcachedUtils.port = port;
    }
    private static Socket connect() throws IOException {
        var socket = new Socket();
        try {
            socket.connect(
                new InetSocketAddress(host, port), 500
            );
            socket.setSoTimeout(1000);

            if (!tls) {
                return socket;
            }

            var factory = (SSLSocketFactory)
                SSLSocketFactory.getDefault();

            var secure = (SSLSocket)
                factory.createSocket(socket, host, port, true);

            secure.setSoTimeout(1000);

            var parameters = secure.getSSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            secure.setSSLParameters(parameters);
            secure.startHandshake();

            return secure;

        } catch (IOException | RuntimeException ex) {
            try {
                socket.close();
            } catch (IOException closeError) {
                ex.addSuppressed(closeError);
            }
            throw ex;
        }
    }
    private static String key(String id) {
        if (!id.matches("[0-9]+")) throw new IllegalArgumentException("Invalid cache key");
        return "user:" + id;
    }
    private static String line(InputStream input) throws IOException {
        var bytes = new ByteArrayOutputStream();
        int value;
        while ((value = input.read()) != -1 && value != '\n') {
            if (bytes.size() > 1024) throw new IOException("Invalid cache response");
            if (value != '\r') bytes.write(value);
        }
        return bytes.toString(StandardCharsets.US_ASCII);
    }
    public static User memcachedGetData(String id) {
        try (var socket = connect()) {
            socket.getOutputStream().write(("get " + key(id) + "\r\n").getBytes(StandardCharsets.US_ASCII));
            var input = socket.getInputStream();
            var header = line(input);
            if (!header.startsWith("VALUE ")) return null;
            int size = Integer.parseInt(header.split(" ")[3]);
            if (size < 0 || size > 262144) return null;
            var bytes = input.readNBytes(size);
            if (bytes.length != size) return null;
            return JSON.readValue(bytes, User.class);
        } catch (Exception ex) { return null; } // Cache failure falls back to the database.
    }
    public static String memcachedSetData(User user, String id) {
        if (user == null) return "User not found";
        try (var socket = connect()) {
            var bytes = JSON.writeValueAsBytes(user);
            var output = socket.getOutputStream();
            output.write(("set " + key(id) + " 0 900 " + bytes.length + "\r\n").getBytes(StandardCharsets.US_ASCII));
            output.write(bytes); output.write("\r\n".getBytes(StandardCharsets.US_ASCII)); output.flush();
            return line(socket.getInputStream()).equals("STORED") ? "Data from database; cached" : "Data from database";
        } catch (Exception ex) { return "Data from database; cache unavailable"; }
    }
    public static void invalidate(String id) {
        try (var socket = connect()) {
            socket.getOutputStream().write(("delete " + key(id) + "\r\n").getBytes(StandardCharsets.US_ASCII));
            line(socket.getInputStream());
        } catch (Exception ignored) { }
    }
}
