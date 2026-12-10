package com.visualpathit.account.utils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ElasticsearchUtil {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String endpoint;
    private final String authorization;
    public ElasticsearchUtil(@Value("${elasticsearch.host}") String host,
            @Value("${elasticsearch.port}") int port,
            @Value("${ELASTICSEARCH_PASSWORD}") String password) {
        endpoint = "http://" + host + ":" + port;
        authorization = "Basic " + Base64.getEncoder().encodeToString(("vprofile:" + password).getBytes(StandardCharsets.UTF_8));
    }
    public String request(String method, String path, String json) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(endpoint + path)).timeout(Duration.ofSeconds(10))
            .header("Authorization", authorization).header("Content-Type", "application/json")
            .method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json)).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) throw new java.io.IOException("Elasticsearch returned status " + response.statusCode());
        return response.body();
    }
}
