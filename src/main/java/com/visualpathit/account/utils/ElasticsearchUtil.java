package com.visualpathit.account.utils;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.http.*;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4HttpSigner;

@Service
public class ElasticsearchUtil implements DisposableBean {

    private final String endpoint;
    private final String authMode;
    private final String region;
    private final String authorization;

    private final HttpClient localClient;
    private final SdkHttpClient awsClient;
    private final AwsCredentialsProvider credentials;
    private final AwsV4HttpSigner signer;

    @Autowired
    public ElasticsearchUtil(
            @Value("${elasticsearch.host}") String host,
            @Value("${elasticsearch.port}") int port,
            @Value("${elasticsearch.scheme:http}") String scheme,
            @Value("${elasticsearch.auth.mode:basic}") String authMode,
            @Value("${elasticsearch.aws.region:ap-south-1}") String region,
            @Value("${ELASTICSEARCH_PASSWORD:}") String password) {

        this.endpoint = scheme + "://" + host + ":" + port;
        this.authMode = authMode;
        this.region = region;

        if ("sigv4".equals(authMode)) {

            if (!"https".equals(scheme)) {
                throw new IllegalArgumentException(
                    "SigV4 mode requires HTTPS"
                );
            }

            this.credentials =
                DefaultCredentialsProvider.builder().build();

            this.signer = AwsV4HttpSigner.create();

            this.awsClient = Apache5HttpClient.builder()
                .connectionTimeout(Duration.ofSeconds(5))
                .socketTimeout(Duration.ofSeconds(10))
                .connectionAcquisitionTimeout(Duration.ofSeconds(5))
                .build();

            this.authorization = null;
            this.localClient = null;

        } else if ("basic".equals(authMode)) {

            if (password.isBlank()) {
                throw new IllegalArgumentException(
                    "Elasticsearch password is required"
                );
            }

            this.authorization = "Basic " +
                Base64.getEncoder().encodeToString(
                    ("vprofile:" + password)
                    .getBytes(StandardCharsets.UTF_8)
                );

            this.localClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

            this.credentials = null;
            this.signer = null;
            this.awsClient = null;

        } else {
            throw new IllegalArgumentException(
                "Unsupported search authentication mode"
            );
        }
    }

    ElasticsearchUtil(
            String endpoint,
            String authMode,
            String region,
            String authorization,
            HttpClient localClient,
            SdkHttpClient awsClient,
            AwsCredentialsProvider credentials) {
        this.endpoint = endpoint;
        this.authMode = authMode;
        this.region = region;
        this.authorization = authorization;
        this.localClient = localClient;
        this.awsClient = awsClient;
        this.credentials = credentials;
        this.signer = "sigv4".equals(authMode) ? AwsV4HttpSigner.create() : null;
    }

    public String request(
            String method,
            String path,
            String json) throws Exception {

        if ("sigv4".equals(authMode)) {
            return awsRequest(method, path, json);
        }

        return localRequest(method, path, json);
    }

    private String localRequest(
            String method,
            String path,
            String json) throws Exception {

        var request = HttpRequest.newBuilder(
                URI.create(endpoint + path))
            .timeout(Duration.ofSeconds(10))
            .header("Authorization", authorization)
            .header("Content-Type", "application/json")
            .method(method, json == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json))
            .build();

        var response = localClient.send(
            request,
            HttpResponse.BodyHandlers.ofString()
        );

        validateStatus(response.statusCode());

        return response.body();
    }

    private String awsRequest(
            String method,
            String path,
            String json) throws IOException {

        var request = SdkHttpRequest.builder()
            .uri(URI.create(endpoint + path))
            .method(SdkHttpMethod.valueOf(method))
            .putHeader("Content-Type", "application/json")
            .build();

        var identity = credentials.resolveCredentials();

        var signedRequest = signer.sign(builder -> {

            builder.identity(identity)
                .request(request)
                .putProperty(
                    AwsV4HttpSigner.SERVICE_SIGNING_NAME,
                    "es"
                )
                .putProperty(
                    AwsV4HttpSigner.REGION_NAME,
                    region
                );

            if (json != null) {
                builder.payload(
                    ContentStreamProvider.fromUtf8String(json)
                );
            }
        });

        var executeRequest = HttpExecuteRequest.builder()
            .request(signedRequest.request())
            .contentStreamProvider(
                signedRequest.payload().orElse(null)
            )
            .build();

        var response = awsClient
            .prepareRequest(executeRequest)
            .call();

        try (var body = response.responseBody().orElse(null)) {

            validateStatus(
                response.httpResponse().statusCode()
            );

            return body == null ? "" :
                new String(
                    body.readAllBytes(),
                    StandardCharsets.UTF_8
                );
        }
    }

    private void validateStatus(int status) throws IOException {

        if (status < 200 || status >= 300) {
            throw new IOException(
                "Search service returned HTTP " + status
            );
        }
    }

    @Override
    public void destroy() {

        if (awsClient != null) {
            awsClient.close();
        }

        if (credentials instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // Ignore credential provider close errors during shutdown.
            }
        }

        if (localClient != null) {
            localClient.close();
        }
    }
}
