package com.visualpathit.account.serviceTest;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import com.visualpathit.account.utils.ElasticsearchUtil;

class ElasticsearchUtilTest {

    @Test
    void basicAuthenticationRequiresPassword() {
        assertThrows(IllegalArgumentException.class, () ->
            new ElasticsearchUtil(
                "localhost", 9200, "http",
                "basic", "ap-south-1", ""
            )
        );
    }

    @Test
    void sigv4RequiresHttps() {
        assertThrows(IllegalArgumentException.class, () ->
            new ElasticsearchUtil(
                "localhost", 9200, "http",
                "sigv4", "ap-south-1", ""
            )
        );
    }

    @Test
    void rejectsUnsupportedAuthenticationMode() {
        assertThrows(IllegalArgumentException.class, () ->
            new ElasticsearchUtil(
                "localhost", 9200, "https",
                "invalid", "ap-south-1", ""
            )
        );
    }

    @Test
    void sigv4CanInitializeWithoutElasticsearchPassword() {
        var client = new ElasticsearchUtil(
            "localhost", 443, "https",
            "sigv4", "ap-south-1", ""
        );

        try {
            assertNotNull(client);
        } finally {
            client.destroy();
        }
    }
}

