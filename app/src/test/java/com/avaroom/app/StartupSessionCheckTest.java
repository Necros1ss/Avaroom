package com.avaroom.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.avaroom.app.data.remote.ApiService;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.SocketPolicy;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class StartupSessionCheckTest {

    private MockWebServer server;
    private ApiService api;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        api = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService.class);
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void whenServerConfirmsSession_opensHome() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "{\"success\":true,\"data\":{\"id\":1,\"role\":\"LANDLORD\"}}"));

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger authed = new AtomicInteger();
        AtomicInteger fallback = new AtomicInteger();

        MainActivity.verifySession(api, "Bearer valid-token", 3_000L,
                () -> { authed.incrementAndGet(); latch.countDown(); },
                () -> { fallback.incrementAndGet(); latch.countDown(); });

        assertTrue(latch.await(3, TimeUnit.SECONDS));
        assertEquals(1, authed.get());
        assertEquals(0, fallback.get());
    }

    @Test
    public void whenServerUnreachable_fallsBackToOnboarding() throws Exception {
        server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START));

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger authed = new AtomicInteger();
        AtomicInteger fallback = new AtomicInteger();

        MainActivity.verifySession(api, "Bearer saved-token", 3_000L,
                () -> { authed.incrementAndGet(); latch.countDown(); },
                () -> { fallback.incrementAndGet(); latch.countDown(); });

        assertTrue(latch.await(3, TimeUnit.SECONDS));
        assertEquals(0, authed.get());
        assertEquals(1, fallback.get());
    }

    @Test
    public void whenServerTimesOut_fallsBackToOnboarding() throws Exception {
        server.enqueue(new MockResponse()
                .setHeadersDelay(2, TimeUnit.SECONDS)
                .setResponseCode(200)
                .setBody("{\"success\":true,\"data\":{\"id\":1}}"));

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger authed = new AtomicInteger();
        AtomicInteger fallback = new AtomicInteger();

        MainActivity.verifySession(api, "Bearer saved-token", 250L,
                () -> { authed.incrementAndGet(); latch.countDown(); },
                () -> { fallback.incrementAndGet(); latch.countDown(); });

        assertTrue(latch.await(3, TimeUnit.SECONDS));
        assertEquals(0, authed.get());
        assertEquals(1, fallback.get());
    }

    @Test
    public void whenServerReturnsError_fallsBackToOnboarding() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(500).setBody("{\"success\":false}"));

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger authed = new AtomicInteger();
        AtomicInteger fallback = new AtomicInteger();

        MainActivity.verifySession(api, "Bearer saved-token", 3_000L,
                () -> { authed.incrementAndGet(); latch.countDown(); },
                () -> { fallback.incrementAndGet(); latch.countDown(); });

        assertTrue(latch.await(3, TimeUnit.SECONDS));
        assertEquals(0, authed.get());
        assertEquals(1, fallback.get());
    }
}
