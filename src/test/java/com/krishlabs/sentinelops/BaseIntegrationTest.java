package com.krishlabs.sentinelops;

import com.redis.testcontainers.RedisContainer;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.lifecycle.Startables;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureRestTestClient
public abstract class BaseIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")
            .withDatabaseName("test_ai_playground")
            .withUsername("test")
            .withPassword("test");

    @ServiceConnection
    static final RedisContainer redis = new RedisContainer("redis:7-alpine");

    static {
        Startables.deepStart(postgres, redis).join();
    }

    @MockitoBean
    protected ChatModel chatModel;

    @Autowired
    protected RestTestClient restTestClient;

    protected RestTestClient withBasicAuth(String username, String password) {
        return restTestClient.mutate()
                .defaultHeaders(headers -> headers.setBasicAuth(username, password))
                .build();
    }

}
