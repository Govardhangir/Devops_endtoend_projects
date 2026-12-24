package com.visualpathit.account.utils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.http.ExecutableHttpRequest;
import software.amazon.awssdk.http.HttpExecuteRequest;
import software.amazon.awssdk.http.HttpExecuteResponse;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.SdkHttpResponse;

class ElasticsearchUtilSigV4AndHttpTest {

    @Test
    void basicModeExecutesRequestsAndRejectsHttpErrors() throws Exception {
        var capturedAuth = new AtomicReference<String>();
        var capturedBody = new AtomicReference<String>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/users/_doc/1", exchange -> {
            capturedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"result\":\"created\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(201, response.length);
            try (var out = exchange.getResponseBody()) {
                out.write(response);
            }
        });
        server.createContext("/users/_doc/404", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();

        var client = new ElasticsearchUtil(
            "127.0.0.1",
            server.getAddress().getPort(),
            "http",
            "basic",
            "ap-south-1",
            "synthetic-pass"
        );
        try {
            String putResult = client.request("PUT", "/users/_doc/1", "{\"name\":\"alice\"}");
            assertTrue(putResult.contains("created"));
            assertTrue(capturedAuth.get().startsWith("Basic "));
            assertEquals("{\"name\":\"alice\"}", capturedBody.get());

            assertThrows(IOException.class, () -> client.request("GET", "/users/_doc/404", null));
        } finally {
            client.destroy();
            server.stop(0);
        }
    }

    @Test
    void sigv4ModeSignsHeadersPayloadServiceEsAndRegion() throws Exception {
        SdkHttpClient sdkClient = mock(SdkHttpClient.class);
        ExecutableHttpRequest executable = mock(ExecutableHttpRequest.class);
        when(sdkClient.prepareRequest(any(HttpExecuteRequest.class))).thenReturn(executable);

        var response = HttpExecuteResponse.builder()
            .response(SdkHttpResponse.builder().statusCode(200).build())
            .responseBody(AbortableInputStream.create(
                new ByteArrayInputStream("{\"acknowledged\":true}".getBytes(StandardCharsets.UTF_8))))
            .build();
        when(executable.call()).thenReturn(response);

        var credentials = StaticCredentialsProvider.create(
            AwsBasicCredentials.create("AKIAIOSFODNN7EXAMPLE", "synthetic-secret-key-for-unit-test")
        );

        var client = new ElasticsearchUtil(
            "https://search-vprofile-test.ap-south-1.es.amazonaws.com:443",
            "sigv4",
            "ap-south-1",
            null,
            null,
            sdkClient,
            credentials
        );

        String result = client.request("PUT", "/users/_doc/7", "{\"name\":\"bob\"}");
        assertTrue(result.contains("acknowledged"));

        ArgumentCaptor<HttpExecuteRequest> captor = ArgumentCaptor.forClass(HttpExecuteRequest.class);
        verify(sdkClient).prepareRequest(captor.capture());

        HttpExecuteRequest signed = captor.getValue();
        String authHeader = signed.httpRequest().firstMatchingHeader("Authorization").orElse("");
        assertTrue(authHeader.startsWith("AWS4-HMAC-SHA256 "));
        assertTrue(authHeader.contains("/ap-south-1/es/aws4_request"));
        assertTrue(signed.httpRequest().firstMatchingHeader("x-amz-date").isPresent());
        assertTrue(signed.contentStreamProvider().isPresent());
        try (var stream = signed.contentStreamProvider().get().newStream()) {
            assertEquals("{\"name\":\"bob\"}", new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }

        client.destroy();
        verify(sdkClient).close();
    }
}

