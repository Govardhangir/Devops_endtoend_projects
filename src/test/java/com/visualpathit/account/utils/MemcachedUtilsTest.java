package com.visualpathit.account.utils;

import static org.junit.jupiter.api.Assertions.*;

import com.visualpathit.account.model.Role;
import com.visualpathit.account.model.User;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class MemcachedUtilsTest {

    @Test
    void rejectsNonNumericCacheKeysBeforeSendingOverSocket() throws Exception {
        var receivedBytes = new AtomicReference<Integer>(0);
        try (var server = new ServerSocket(0, 2, InetAddress.getLoopbackAddress())) {
            var worker = new Thread(() -> {
                try (var client = server.accept()) {
                    receivedBytes.set(client.getInputStream().readAllBytes().length);
                } catch (IOException ignored) {
                }
            });
            worker.setDaemon(true);
            worker.start();

            var utils = new MemcachedUtils("127.0.0.1", server.getLocalPort());
            utils.setTls(false);
            assertNull(MemcachedUtils.memcachedGetData("1 OR 1=1"));
            assertNull(MemcachedUtils.memcachedGetData("abc"));
            worker.join(1000);
            assertEquals(0, receivedBytes.get());
        }
    }

    @Test
    void fallsBackGracefullyWhenCacheIsUnreachable() {
        var utils = new MemcachedUtils("127.0.0.1", 1);
        utils.setTls(false);

        var user = new User();
        user.setId(10L);
        user.setUsername("fallbackuser");

        assertNull(MemcachedUtils.memcachedGetData("10"));
        assertEquals("Data from database; cache unavailable", MemcachedUtils.memcachedSetData(user, "10"));
        assertDoesNotThrow(() -> MemcachedUtils.invalidate("10"));
    }

    @Test
    void cachesSafeJsonAndDeserializesRoundTrip() throws Exception {
        var storedPayload = new AtomicReference<byte[]>();

        try (var server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            var worker = new Thread(() -> {
                for (int i = 0; i < 2; i++) {
                    try (var client = server.accept()) {
                        var in = new BufferedInputStream(client.getInputStream());
                        String cmd = readLine(in);
                        var out = client.getOutputStream();
                        if (cmd.startsWith("set ")) {
                            int len = Integer.parseInt(cmd.split(" ")[4]);
                            byte[] body = in.readNBytes(len);
                            in.readNBytes(2); // \r\n
                            storedPayload.set(body);
                            out.write("STORED\r\n".getBytes(StandardCharsets.US_ASCII));
                            out.flush();
                        } else if (cmd.startsWith("get ")) {
                            byte[] body = storedPayload.get();
                            String header = "VALUE user:42 0 " + body.length + "\r\n";
                            out.write(header.getBytes(StandardCharsets.US_ASCII));
                            out.write(body);
                            out.write("\r\nEND\r\n".getBytes(StandardCharsets.US_ASCII));
                            out.flush();
                        }
                    } catch (IOException ignored) {
                    }
                }
            });
            worker.setDaemon(true);
            worker.start();

            var utils = new MemcachedUtils("127.0.0.1", server.getLocalPort());
            utils.setTls(false);

            var user = new User();
            user.setId(42L);
            user.setUsername("cacheuser");
            user.setPassword("secret-hash");
            var role = new Role();
            role.setName("ROLE_ADMIN");
            user.setRoles(Set.of(role));

            assertEquals("Data from database; cached", MemcachedUtils.memcachedSetData(user, "42"));
            String cachedJson = new String(storedPayload.get(), StandardCharsets.UTF_8);
            assertFalse(cachedJson.contains("secret-hash"));
            assertFalse(cachedJson.contains("ROLE_ADMIN"));

            User loaded = MemcachedUtils.memcachedGetData("42");
            assertNotNull(loaded);
            assertEquals("cacheuser", loaded.getUsername());
            assertNull(loaded.getPassword());
        }
    }

    @Test
    void tlsHandshakeFailureFallsBackToDatabase() throws Exception {
        try (var server = new ServerSocket(0, 2, InetAddress.getLoopbackAddress())) {
            var worker = new Thread(() -> {
                try (var client = server.accept()) {
                    client.getOutputStream().write("NOT-TLS\r\n".getBytes(StandardCharsets.US_ASCII));
                } catch (IOException ignored) {
                }
            });
            worker.setDaemon(true);
            worker.start();

            var utils = new MemcachedUtils("127.0.0.1", server.getLocalPort());
            utils.setTls(true);
            try {
                assertNull(MemcachedUtils.memcachedGetData("42"));
            } finally {
                utils.setTls(false);
            }
        }
    }

    private static String readLine(BufferedInputStream in) throws IOException {
        var out = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1 && b != '\n') {
            if (b != '\r') {
                out.write(b);
            }
        }
        return out.toString(StandardCharsets.US_ASCII);
    }
}

